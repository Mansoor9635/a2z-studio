package com.a2z.studio.data

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.a2z.studio.engine.ConcurrencyController
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.ToolEngineDispatcher
import com.a2z.studio.model.AdvancedOptions
import com.a2z.studio.model.BatchFailureItem
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.SavedPreset
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import com.a2z.studio.model.UiErrorKind
import com.a2z.studio.service.ProcessingService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class JobRepository(
    private val context: Context,
    private val db: A2ZDatabase,
    val concurrency: ConcurrencyController,
    private val prefs: PreferencesRepository
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    /** Passwords live ONLY in volatile memory for the duration of a job; never written to disk. */
    private val volatilePasswords = ConcurrentHashMap<String, String>()

    val jobs: Flow<List<JobRecord>> = db.jobDao().observeAll().map { list -> list.map { it.toModel() } }
    val savedPresets: Flow<List<SavedPreset>> = db.presetDao().observeAll().map { list -> list.map { it.toModel() } }

    fun observeJob(id: String): Flow<JobRecord?> = db.jobDao().observeById(id).map { it?.toModel() }

    init {
        // Recovery after process death / OS kill: mark orphaned RUNNING entries as retryable
        scope.launch {
            val orphans = db.jobDao().getOrphanedRunning()
            for (o in orphans) {
                db.jobDao().upsert(
                    o.copy(
                        status = JobStatus.CANCELLED.name,
                        errorKind = UiErrorKind.CANCELLED.name,
                        statusMessage = "Interrupted when app stopped",
                        errorNextStep = "Tap Retry to resume safely without duplicating originals."
                    )
                )
            }
        }
    }

    suspend fun enqueue(
        uris: List<String>,
        names: List<String>,
        totalInputBytes: Long,
        config: TaskConfig,
        password: String?,
        engineLabel: String,
        etaSeconds: Int
    ): String {
        val id = UUID.randomUUID().toString()
        val title = when {
            names.size == 1 -> names.first()
            names.isNotEmpty() -> "${names.size} files · ${config.toolId.shortTitle}"
            else -> config.toolId.title
        }
        val entity = JobEntity(
            id = id,
            createdAtMs = System.currentTimeMillis(),
            finishedAtMs = 0L,
            title = title,
            toolId = config.toolId.name,
            category = config.toolId.category.name,
            preset = config.preset.name,
            outputFormat = config.outputFormat.name,
            configJson = json.encodeToString(TaskConfig.serializer(), config),
            inputUrisJson = json.encodeToString(ListSerializer(String.serializer()), uris),
            inputNamesJson = json.encodeToString(ListSerializer(String.serializer()), names),
            totalInputBytes = totalInputBytes,
            totalOutputBytes = 0L,
            status = JobStatus.QUEUED.name,
            progress = 0f,
            etaSeconds = etaSeconds,
            engineLabel = engineLabel,
            statusMessage = "Queued",
            errorKind = UiErrorKind.NONE.name,
            errorNextStep = "",
            outputsJson = "[]",
            failuresJson = "[]",
            isHardwareAccelerated = engineLabel.contains("HW")
        )
        db.jobDao().upsert(entity)
        if (!password.isNullOrEmpty()) volatilePasswords[id] = password
        prefs.rememberChoice(config.toolId, config.preset, config.outputFormat)
        launchJob(id)
        return id
    }

    fun launchJob(id: String) {
        if (activeJobs.containsKey(id)) return
        // Ensure foreground service starts cleanly for active jobs
        runCatching {
            val intent = Intent(context, ProcessingService::class.java).apply {
                action = ProcessingService.ACTION_ENSURE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        val job = scope.launch {
            val entity = db.jobDao().getById(id) ?: return@launch
            val config = json.decodeFromString(TaskConfig.serializer(), entity.configJson)
            val uris = json.decodeFromString(ListSerializer(String.serializer()), entity.inputUrisJson)
            val pwd = volatilePasswords.remove(id)

            val isHeavy = config.toolId.category in setOf(FileCategory.VIDEO, FileCategory.IMAGE)
            suspend fun runWork() {
                val startMs = System.currentTimeMillis()
                db.jobDao().upsert(
                    entity.copy(status = JobStatus.RUNNING.name, statusMessage = "Starting...", progress = 0.02f)
                )
                val writeMutex = Mutex()
                var terminalWritten = false
                try {
                    var lastWriteMs = 0L
                    val outcome = ToolEngineDispatcher.execute(
                        context = context,
                        uris = uris,
                        config = config,
                        password = pwd
                    ) { progress, msg, hw ->
                        val now = System.currentTimeMillis()
                        if (now - lastWriteMs > 250L || progress >= 0.99f) {
                            lastWriteMs = now
                            val elapsedSec = ((now - startMs) / 1000.0).coerceAtLeast(0.5)
                            val eta = if (progress > 0.05f) {
                                ((elapsedSec / progress) * (1f - progress)).toInt().coerceAtLeast(0)
                            } else entity.etaSeconds
                            scope.launch {
                                writeMutex.withLock {
                                    if (terminalWritten) return@withLock
                                    db.jobDao().getById(id)?.let { current ->
                                        if (current.status == JobStatus.RUNNING.name) {
                                            db.jobDao().upsert(
                                                current.copy(
                                                    progress = progress.coerceIn(0f, 0.99f),
                                                    statusMessage = msg,
                                                    etaSeconds = eta,
                                                    isHardwareAccelerated = current.isHardwareAccelerated || hw
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    writeMutex.withLock {
                        terminalWritten = true
                        val latest = db.jobDao().getById(id) ?: entity
                        val count = outcome.outputs.size
                        db.jobDao().upsert(
                            latest.copy(
                                finishedAtMs = System.currentTimeMillis(),
                                status = outcome.status.name,
                                progress = if (outcome.outputs.isNotEmpty() || outcome.status == JobStatus.COMPLETED) 1f else latest.progress,
                                etaSeconds = 0,
                                totalOutputBytes = outcome.totalOutputBytes,
                                statusMessage = outcome.errorMessage.ifBlank {
                                    if (config.toolId == ToolId.ARCHIVE_EXTRACT) {
                                        if (count == 1) "1 file extracted" else "$count files extracted"
                                    } else if (config.toolId == ToolId.CHECKSUM_HASH) "Verification ready"
                                    else "${Formatters.bytes(outcome.totalOutputBytes)} (${Formatters.deltaBadge(entity.totalInputBytes, outcome.totalOutputBytes)})"
                                },
                                errorKind = outcome.errorKind.name,
                                errorNextStep = outcome.errorNextStep,
                                outputsJson = json.encodeToString(ListSerializer(OutputItem.serializer()), outcome.outputs),
                                failuresJson = json.encodeToString(ListSerializer(BatchFailureItem.serializer()), outcome.failures),
                                isHardwareAccelerated = outcome.isHardwareAccelerated
                            )
                        )
                    }
                } catch (_: CancellationException) {
                    writeMutex.withLock {
                        terminalWritten = true
                        val latest = db.jobDao().getById(id) ?: entity
                        db.jobDao().upsert(
                            latest.copy(
                                finishedAtMs = System.currentTimeMillis(),
                                status = JobStatus.CANCELLED.name,
                                statusMessage = "Cancelled · original untouched",
                                errorKind = UiErrorKind.CANCELLED.name,
                                errorNextStep = "Tap Retry to run again."
                            )
                        )
                    }
                } finally {
                    activeJobs.remove(id)
                    volatilePasswords.remove(id)
                }
            }
            if (isHeavy) concurrency.withHeavyPermit { runWork() }
            else concurrency.ioSemaphore.withPermit { runWork() }
        }
        activeJobs[id] = job
    }

    fun cancel(id: String) {
        activeJobs.remove(id)?.cancel()
        volatilePasswords.remove(id)
        scope.launch {
            db.jobDao().getById(id)?.let { e ->
                if (e.status == JobStatus.QUEUED.name || e.status == JobStatus.RUNNING.name) {
                    db.jobDao().upsert(
                        e.copy(
                            finishedAtMs = System.currentTimeMillis(),
                            status = JobStatus.CANCELLED.name,
                            statusMessage = "Cancelled · original untouched",
                            errorKind = UiErrorKind.CANCELLED.name,
                            errorNextStep = "Tap Retry to run again."
                        )
                    )
                }
            }
        }
    }

    fun cancelAllActive() {
        val ids = activeJobs.keys.toList()
        ids.forEach { cancel(it) }
    }

    fun retry(id: String, password: String? = null) {
        if (!password.isNullOrEmpty()) volatilePasswords[id] = password
        scope.launch {
            db.jobDao().getById(id)?.let { e ->
                db.jobDao().upsert(
                    e.copy(
                        status = JobStatus.QUEUED.name,
                        progress = 0f,
                        statusMessage = "Retrying...",
                        errorKind = UiErrorKind.NONE.name,
                        errorNextStep = "",
                        failuresJson = "[]"
                    )
                )
            }
            launchJob(id)
        }
    }

    suspend fun retryFailedItems(id: String): String? {
        val e = db.jobDao().getById(id) ?: return null
        val failed = json.decodeFromString(ListSerializer(BatchFailureItem.serializer()), e.failuresJson)
        if (failed.isEmpty()) return null
        val cfg = json.decodeFromString(TaskConfig.serializer(), e.configJson)
        return enqueue(
            uris = failed.map { it.uriString },
            names = failed.map { it.displayName },
            totalInputBytes = 0L,
            config = cfg,
            password = null,
            engineLabel = e.engineLabel,
            etaSeconds = 5 * failed.size
        )
    }

    suspend fun updateOutputs(jobId: String, updated: List<OutputItem>) {
        db.jobDao().getById(jobId)?.let { e ->
            db.jobDao().upsert(
                e.copy(
                    outputsJson = json.encodeToString(ListSerializer(OutputItem.serializer()), updated),
                    totalOutputBytes = updated.sumOf { it.sizeBytes }
                )
            )
        }
    }

    suspend fun discardOutput(jobId: String) {
        val e = db.jobDao().getById(jobId) ?: return
        val outputs = json.decodeFromString(ListSerializer(OutputItem.serializer()), e.outputsJson)
        outputs.forEach { out -> runCatching { File(out.filePath).delete() } }
        db.jobDao().deleteById(jobId)
    }

    suspend fun deleteHistory(jobId: String) {
        db.jobDao().deleteById(jobId)
    }

    suspend fun clearFinished() {
        db.jobDao().clearFinished()
    }

    suspend fun savePreset(name: String, config: TaskConfig) {
        val clean = name.trim().ifBlank { "${config.toolId.shortTitle} preset" }
        db.presetDao().upsert(
            SavedPresetEntity(
                id = UUID.randomUUID().toString(),
                name = clean,
                toolId = config.toolId.name,
                preset = config.preset.name,
                outputFormat = config.outputFormat.name,
                advancedJson = json.encodeToString(AdvancedOptions.serializer(), config.advanced),
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePreset(id: String) {
        db.presetDao().deleteById(id)
    }

    private fun JobEntity.toModel(): JobRecord = JobRecord(
        id = id,
        createdAtMs = createdAtMs,
        finishedAtMs = finishedAtMs,
        title = title,
        toolId = runCatching { ToolId.valueOf(toolId) }.getOrDefault(ToolId.IMAGE_COMPRESS),
        category = runCatching { FileCategory.valueOf(category) }.getOrDefault(FileCategory.IMAGE),
        preset = runCatching { SmartPreset.valueOf(preset) }.getOrDefault(SmartPreset.BALANCED),
        outputFormat = runCatching { OutputFormat.valueOf(outputFormat) }.getOrDefault(OutputFormat.WEBP),
        configJson = configJson,
        inputUris = runCatching { json.decodeFromString(ListSerializer(String.serializer()), inputUrisJson) }.getOrDefault(emptyList()),
        inputNames = runCatching { json.decodeFromString(ListSerializer(String.serializer()), inputNamesJson) }.getOrDefault(emptyList()),
        totalInputBytes = totalInputBytes,
        totalOutputBytes = totalOutputBytes,
        status = runCatching { JobStatus.valueOf(status) }.getOrDefault(JobStatus.QUEUED),
        progress = progress,
        etaSeconds = etaSeconds,
        engineLabel = engineLabel,
        statusMessage = statusMessage,
        errorKind = runCatching { UiErrorKind.valueOf(errorKind) }.getOrDefault(UiErrorKind.NONE),
        errorNextStep = errorNextStep,
        outputs = runCatching { json.decodeFromString(ListSerializer(OutputItem.serializer()), outputsJson) }.getOrDefault(emptyList()),
        failedItems = runCatching { json.decodeFromString(ListSerializer(BatchFailureItem.serializer()), failuresJson) }.getOrDefault(emptyList()),
        isHardwareAccelerated = isHardwareAccelerated
    )

    private fun SavedPresetEntity.toModel(): SavedPreset = SavedPreset(
        id = id,
        name = name,
        toolId = runCatching { ToolId.valueOf(toolId) }.getOrDefault(ToolId.IMAGE_COMPRESS),
        preset = runCatching { SmartPreset.valueOf(preset) }.getOrDefault(SmartPreset.BALANCED),
        outputFormat = runCatching { OutputFormat.valueOf(outputFormat) }.getOrDefault(OutputFormat.WEBP),
        advanced = runCatching { json.decodeFromString(AdvancedOptions.serializer(), advancedJson) }.getOrDefault(AdvancedOptions())
    )
}
