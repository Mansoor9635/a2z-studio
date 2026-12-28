package com.a2z.studio.engine

import android.content.Context
import android.net.Uri
import com.a2z.studio.model.BatchFailureItem
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.JobStatus
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import com.a2z.studio.model.UiErrorKind
import kotlinx.coroutines.CancellationException

class PasswordRequiredException(message: String) : Exception(message)
class CorruptFileException(message: String) : Exception(message)
class UnsupportedFileException(message: String) : Exception(message)
class LowStorageException(message: String) : Exception(message)

data class ExecutionOutcome(
    val status: JobStatus,
    val outputs: List<OutputItem>,
    val failures: List<BatchFailureItem>,
    val totalOutputBytes: Long,
    val errorKind: UiErrorKind,
    val errorMessage: String,
    val errorNextStep: String,
    val isHardwareAccelerated: Boolean
)

/**
 * Unified job runner mapping every ToolId to its real on-device streaming engine.
 */
object ToolEngineDispatcher {

    suspend fun execute(
        context: Context,
        uris: List<String>,
        config: TaskConfig,
        password: String?,
        onProgress: (Float, String, Boolean) -> Unit
    ): ExecutionOutcome {
        val inputs = uris.map { FileInspector.inspect(context, Uri.parse(it)) }
        val totalInBytes = inputs.sumOf { it.sizeBytes }

        // Preflight storage check (64 MB headroom)
        val est = SizeEstimator.estimate(context, inputs, config)
        if (est.isLowStorage && config.toolId != ToolId.CHECKSUM_HASH) {
            return ExecutionOutcome(
                status = JobStatus.FAILED,
                outputs = emptyList(),
                failures = emptyList(),
                totalOutputBytes = 0L,
                errorKind = UiErrorKind.LOW_STORAGE,
                errorMessage = "Need ~${Formatters.bytes(est.estimatedBytes + 64L * 1024 * 1024)} free, only ${Formatters.bytes(est.availableBytes)} available.",
                errorNextStep = "Clear temp cache in Settings, choose Smallest preset, or free device storage.",
                isHardwareAccelerated = false
            )
        }

        val outputs = mutableListOf<OutputItem>()
        val failures = mutableListOf<BatchFailureItem>()
        var usedHw = false

        try {
            when (config.toolId) {
                ToolId.IMAGES_TO_PDF -> {
                    outputs += ImageProcessor.imagesToPdf(context, inputs, config) { p, m -> onProgress(p, m, false) }
                }
                ToolId.PDF_MERGE -> {
                    outputs += DocumentProcessor.mergePdfs(context, inputs, config) { p, m -> onProgress(p, m, false) }
                }
                ToolId.ARCHIVE_CREATE -> {
                    outputs += ArchiveProcessor.createArchive(context, inputs, config) { p, m -> onProgress(p, m, false) }
                }
                else -> {
                    inputs.forEachIndexed { idx, file ->
                        val base = idx.toFloat() / inputs.size.coerceAtLeast(1)
                        val span = 1f / inputs.size.coerceAtLeast(1)
                        try {
                            val items = executeSingle(context, file, config, password, idx) { p, m, hw ->
                                if (hw) usedHw = true
                                onProgress((base + p * span).coerceIn(0f, 0.99f), m, hw)
                            }
                            outputs += items
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            val (kind, next) = mapError(e)
                            if (inputs.size == 1) {
                                return ExecutionOutcome(
                                    status = JobStatus.FAILED,
                                    outputs = emptyList(),
                                    failures = listOf(BatchFailureItem(file.uriString, file.displayName, e.message ?: "Processing failed", next)),
                                    totalOutputBytes = 0L,
                                    errorKind = kind,
                                    errorMessage = e.message ?: "Could not process ${file.displayName}.",
                                    errorNextStep = next,
                                    isHardwareAccelerated = usedHw
                                )
                            } else {
                                failures += BatchFailureItem(file.uriString, file.displayName, e.message ?: "Failed", next)
                            }
                        }
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val (kind, next) = mapError(e)
            return ExecutionOutcome(
                status = JobStatus.FAILED,
                outputs = emptyList(),
                failures = failures,
                totalOutputBytes = 0L,
                errorKind = kind,
                errorMessage = e.message ?: "Processing failed.",
                errorNextStep = next,
                isHardwareAccelerated = usedHw
            )
        }

        val totalOutBytes = outputs.sumOf { it.sizeBytes }
        val compressionTool = config.toolId in setOf(ToolId.IMAGE_COMPRESS, ToolId.VIDEO_COMPRESS, ToolId.AUDIO_COMPRESS, ToolId.PDF_COMPRESS)

        return when {
            outputs.isEmpty() && failures.isNotEmpty() -> ExecutionOutcome(
                status = JobStatus.FAILED,
                outputs = emptyList(),
                failures = failures,
                totalOutputBytes = 0L,
                errorKind = UiErrorKind.CORRUPT,
                errorMessage = failures.first().reason,
                errorNextStep = failures.first().nextStep,
                isHardwareAccelerated = usedHw
            )
            failures.isNotEmpty() -> ExecutionOutcome(
                status = JobStatus.PARTIAL_FAILURE,
                outputs = outputs,
                failures = failures,
                totalOutputBytes = totalOutBytes,
                errorKind = UiErrorKind.PARTIAL_BATCH,
                errorMessage = "${outputs.size} succeeded, ${failures.size} failed safely.",
                errorNextStep = "Share the completed files now or retry the failed items.",
                isHardwareAccelerated = usedHw
            )
            compressionTool && totalInBytes > 0L && totalOutBytes > totalInBytes -> ExecutionOutcome(
                status = JobStatus.OUTPUT_LARGER,
                outputs = outputs,
                failures = emptyList(),
                totalOutputBytes = totalOutBytes,
                errorKind = UiErrorKind.OUTPUT_LARGER,
                errorMessage = "Output (${Formatters.bytes(totalOutBytes)}) is larger than original (${Formatters.bytes(totalInBytes)}).",
                errorNextStep = "Keep original and discard this copy, or retry with the Smallest preset.",
                isHardwareAccelerated = usedHw
            )
            else -> ExecutionOutcome(
                status = JobStatus.COMPLETED,
                outputs = outputs,
                failures = emptyList(),
                totalOutputBytes = totalOutBytes,
                errorKind = UiErrorKind.NONE,
                errorMessage = "",
                errorNextStep = "",
                isHardwareAccelerated = usedHw
            )
        }
    }

    private suspend fun executeSingle(
        context: Context,
        file: InputFileInfo,
        config: TaskConfig,
        password: String?,
        index: Int,
        onProgress: (Float, String, Boolean) -> Unit
    ): List<OutputItem> = when (config.toolId) {
        ToolId.IMAGE_COMPRESS, ToolId.IMAGE_CONVERT, ToolId.IMAGE_RESIZE, ToolId.IMAGE_TRANSFORM ->
            listOf(ImageProcessor.processSingle(context, file, config, index) { p, m -> onProgress(p, m, false) })
        ToolId.VIDEO_COMPRESS, ToolId.VIDEO_CONVERT, ToolId.VIDEO_TRIM,
        ToolId.VIDEO_EXTRACT_AUDIO, ToolId.VIDEO_TO_GIF, ToolId.VIDEO_FRAME_GRAB,
        ToolId.AUDIO_COMPRESS, ToolId.AUDIO_CONVERT, ToolId.AUDIO_TRIM ->
            listOf(MediaProcessor.process(context, file, config, index, onProgress))
        ToolId.PDF_COMPRESS ->
            listOf(DocumentProcessor.compressPdf(context, file, config, password) { p, m -> onProgress(p, m, false) })
        ToolId.PDF_SPLIT ->
            DocumentProcessor.splitPdf(context, file, config, password) { p, m -> onProgress(p, m, false) }
        ToolId.PDF_ROTATE ->
            listOf(DocumentProcessor.rotatePdf(context, file, config, password) { p, m -> onProgress(p, m, false) })
        ToolId.PDF_SECURITY ->
            listOf(DocumentProcessor.securityPdf(context, file, config, password) { p, m -> onProgress(p, m, false) })
        ToolId.PDF_TO_IMAGES ->
            DocumentProcessor.pdfToImages(context, file, config) { p, m -> onProgress(p, m, false) }
        ToolId.TEXT_UTILITY ->
            listOf(DocumentProcessor.textUtility(context, file, config) { p, m -> onProgress(p, m, false) })
        ToolId.ARCHIVE_EXTRACT ->
            ArchiveProcessor.extractArchive(context, file, password) { p, m -> onProgress(p, m, false) }
        ToolId.CHECKSUM_HASH ->
            listOf(ArchiveProcessor.computeChecksum(context, file, config) { p, m -> onProgress(p, m, false) })
        else -> emptyList()
    }

    private fun mapError(e: Exception): Pair<UiErrorKind, String> = when (e) {
        is PasswordRequiredException -> UiErrorKind.PASSWORD_REQUIRED to "Enter the file password to unlock and continue in memory."
        is CorruptFileException -> UiErrorKind.CORRUPT to "Verify the file opens in another app, or remove it from the batch."
        is UnsupportedFileException -> UiErrorKind.UNSUPPORTED to "Try converting to a standard container like MP4, WebP, or ZIP."
        is LowStorageException -> UiErrorKind.LOW_STORAGE to "Free storage or clear temp cache in Settings."
        else -> UiErrorKind.GENERIC to "Retry the task or switch to the Balanced preset / a different output format."
    }
}
