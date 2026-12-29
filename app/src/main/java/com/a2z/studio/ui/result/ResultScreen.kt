package com.a2z.studio.ui.result

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.SafeFileStore
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.ToolId
import com.a2z.studio.model.UiErrorKind
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.BeforeAfterSlider
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.FrostedBottomActionSheet
import com.a2z.studio.ui.components.LocalToastController
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.ToastTone
import com.a2z.studio.ui.components.TopScreenBar
import java.io.File

@Composable
fun ResultScreen(
    job: JobRecord?,
    onBack: () -> Unit,
    onRetry: (String, String?) -> Unit,
    onRetryFailed: (String) -> Unit,
    onDiscardOutput: (String) -> Unit,
    onChainOutput: (OutputItem) -> Unit,
    onUpdateOutputs: (String, List<OutputItem>) -> Unit,
    onProcessAnother: () -> Unit = onBack
) {
    val context = LocalContext.current
    val toast = LocalToastController.current
    val c = AdaptiveTheme.colors
    val showTech = AdaptiveTheme.showTechnicalDetails
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var pwdInput by remember { mutableStateOf("") }
    var showDeleteOriginalConfirm by remember { mutableStateOf(false) }

    if (job == null) {
        Box(modifier = Modifier.fillMaxSize().background(c.canvas).statusBarsPadding()) {
            TopScreenBar(title = "Result", onBack = onBack)
            StateCallout(
                tone = CalloutTone.NEUTRAL,
                icon = AdaptiveIcons.Info,
                title = "Result not found",
                message = "This job may have been cleared from History.",
                modifier = Modifier.align(Alignment.Center).padding(AdaptiveSpace.lg)
            )
        }
        return
    }

    val leadOut = job.outputs.firstOrNull()
    val saveAsLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument(leadOut?.mimeType ?: "*/*")
    ) { destUri ->
        if (destUri != null && leadOut != null) {
            runCatching {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    File(leadOut.filePath).inputStream().use { inp -> inp.copyTo(out) }
                }
                toast.show("Saved copy", ToastTone.SUCCESS)
            }.onFailure {
                toast.show("Could not save copy to that folder", ToastTone.ERROR)
            }
        }
    }
    val isLarger = job.status == JobStatus.OUTPUT_LARGER
    val isPartial = job.status == JobStatus.PARTIAL_FAILURE
    val isFailed = job.status == JobStatus.FAILED
    val isCancelled = job.status == JobStatus.CANCELLED

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val (badge, badgeInk, badgeBg) = when {
                isLarger -> Triple("Larger", c.warn, c.warnBg)
                isPartial -> Triple("${job.outputs.size} saved", c.warn, c.warnBg)
                isFailed -> Triple("Couldn't finish", c.err, c.errBg)
                isCancelled -> Triple("Cancelled", c.ink2, c.surface2)
                else -> Triple("Saved copy", c.ok, c.okBg)
            }
            TopScreenBar(
                title = when {
                    isLarger -> "Check size"
                    isPartial -> "Partial success"
                    isFailed -> "Couldn't finish"
                    isCancelled -> "Cancelled"
                    else -> "Result"
                },
                badge = badge,
                badgeColor = badgeInk,
                badgeBg = badgeBg,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = AdaptiveSpace.screenH,
                    end = AdaptiveSpace.screenH,
                    top = AdaptiveSpace.topPad,
                    bottom = AdaptiveSpace.sheetBottomClearance
                ),
                verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap)
            ) {
                // Edge states (honest explanation + next step!)
                when {
                    isFailed -> {
                        item {
                            val tone = if (job.errorKind == UiErrorKind.PASSWORD_REQUIRED) CalloutTone.WARN else CalloutTone.ERROR
                            StateCallout(
                                tone = tone,
                                icon = if (job.errorKind == UiErrorKind.PASSWORD_REQUIRED) AdaptiveIcons.Lock else AdaptiveIcons.Alert,
                                title = when (job.errorKind) {
                                    UiErrorKind.PASSWORD_REQUIRED -> "Password required"
                                    UiErrorKind.LOW_STORAGE -> "Low storage space"
                                    UiErrorKind.CORRUPT -> "Unreadable or corrupt file"
                                    UiErrorKind.UNSUPPORTED -> "Format not supported"
                                    else -> "Processing failed"
                                },
                                message = job.statusMessage.ifBlank { "The file could not be processed." },
                                nextStep = job.errorNextStep.ifBlank { "Your original file is untouched." },
                                primaryLabel = if (job.errorKind == UiErrorKind.PASSWORD_REQUIRED) "Enter password" else "Retry",
                                onPrimary = {
                                    if (job.errorKind == UiErrorKind.PASSWORD_REQUIRED) showPasswordDialog = true
                                    else onRetry(job.id, null)
                                },
                                secondaryLabel = "Back to Home",
                                onSecondary = onProcessAnother
                            )
                        }
                    }

                    isCancelled -> {
                        item {
                            StateCallout(
                                tone = CalloutTone.NEUTRAL,
                                icon = AdaptiveIcons.Refresh,
                                title = "Job cancelled safely",
                                message = "No partial file was kept, and your original file is untouched.",
                                nextStep = "Restart whenever you are ready.",
                                primaryLabel = "Retry job",
                                onPrimary = { onRetry(job.id, null) }
                            )
                        }
                    }

                    isLarger -> {
                        item {
                            StateCallout(
                                tone = CalloutTone.WARN,
                                icon = AdaptiveIcons.Alert,
                                title = "Output is larger than original",
                                message = "${Formatters.bytes(job.totalInputBytes)} \u2192 ${Formatters.bytes(job.totalOutputBytes)} (${Formatters.deltaBadge(job.totalInputBytes, job.totalOutputBytes)})",
                                nextStep = "This file is already tightly compressed. Keeping the original saves storage.",
                                primaryLabel = "Keep original",
                                onPrimary = { onDiscardOutput(job.id); onBack() },
                                secondaryLabel = "Retry Smallest",
                                onSecondary = { onRetry(job.id, null) }
                            )
                        }
                    }

                    isPartial -> {
                        item {
                            StateCallout(
                                tone = CalloutTone.WARN,
                                icon = AdaptiveIcons.Alert,
                                title = "Partial batch complete",
                                message = "${job.outputs.size} succeeded, ${job.failedItems.size} failed safely.",
                                nextStep = "Share the completed outputs now or retry only the failed items.",
                                primaryLabel = "Retry failed (${job.failedItems.size})",
                                onPrimary = { onRetryFailed(job.id) }
                            )
                        }
                    }
                }

                // Hero Savings Card for Completed / Larger / Partial (skip delta ratio for extraction / checksum / PDF->images)
                val showSavingsCard = job.outputs.isNotEmpty() && job.totalInputBytes > 0L &&
                    job.toolId !in setOf(ToolId.ARCHIVE_EXTRACT, ToolId.CHECKSUM_HASH, ToolId.PDF_TO_IMAGES)
                if (showSavingsCard) {
                    item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth(), cornerRadius = AdaptiveRadius.hero) {
                            Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Text(
                                            if (isLarger) "Size change" else "Storage saved",
                                            style = AdaptiveType.label,
                                            color = c.ink3
                                        )
                                        Text(
                                            text = Formatters.deltaBadge(job.totalInputBytes, job.totalOutputBytes),
                                            style = AdaptiveType.heroMetric,
                                            color = if (isLarger) c.warn else c.ok
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                            .background(c.surface2)
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            Formatters.savingsLine(job.totalInputBytes, job.totalOutputBytes),
                                            style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.ink
                                        )
                                    }
                                }
                                // Animated proportional bars
                                val maxSize = maxOf(job.totalInputBytes, job.totalOutputBytes).coerceAtLeast(1L).toFloat()
                                var barsReady by remember(job.id) { mutableStateOf(false) }
                                androidx.compose.runtime.LaunchedEffect(job.id) { barsReady = true }
                                val origFrac by animateFloatAsState(
                                    targetValue = if (barsReady) job.totalInputBytes / maxSize else 0f,
                                    animationSpec = com.a2z.studio.designsystem.AdaptiveMotion.adaptiveTween(AdaptiveTheme.reducedMotion, 360),
                                    label = "origBar"
                                )
                                val outFrac by animateFloatAsState(
                                    targetValue = if (barsReady) (job.totalOutputBytes / maxSize).coerceIn(0.03f, 1f) else 0f,
                                    animationSpec = com.a2z.studio.designsystem.AdaptiveMotion.adaptiveTween(AdaptiveTheme.reducedMotion, 420),
                                    label = "outBar"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Original", style = AdaptiveType.label, color = c.ink3)
                                        Text(Formatters.bytes(job.totalInputBytes), style = AdaptiveType.tabular, color = c.ink3)
                                    }
                                    Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(AdaptiveRadius.pill)).background(c.surface3)) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(origFrac).clip(RoundedCornerShape(AdaptiveRadius.pill)).background(c.ink3.copy(alpha = 0.45f)))
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Output (${if (showTech) job.outputFormat.label else job.outputFormat.simpleLabel})", style = AdaptiveType.labelStrong, color = c.ink)
                                        Text(Formatters.bytes(job.totalOutputBytes), style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold), color = if (isLarger) c.warn else c.ok)
                                    }
                                    Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(AdaptiveRadius.pill)).background(c.surface3)) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(outFrac).clip(RoundedCornerShape(AdaptiveRadius.pill)).background(if (isLarger) c.warn else c.ok))
                                    }
                                }
                            }
                        }
                    }
                }

                // Real Before / After Preview Slider (for image & video frames)
                if (leadOut != null && (leadOut.previewBeforePath.isNotBlank() || leadOut.previewAfterPath.isNotBlank())) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("DRAG TO COMPARE", style = AdaptiveType.section, color = c.ink3)
                            BeforeAfterSlider(leadOut.previewBeforePath, leadOut.previewAfterPath)
                        }
                    }
                }

                // Quick Secondary Action Row
                if (leadOut != null) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryActionTile(
                                icon = AdaptiveIcons.Folder,
                                label = "Save copy",
                                modifier = Modifier.weight(1f)
                            ) {
                                val saved = SafeFileStore.saveCopyToSharedStorage(
                                    context,
                                    File(leadOut.filePath),
                                    leadOut.displayName,
                                    leadOut.mimeType,
                                    job.category
                                )
                                if (saved != null) {
                                    toast.show("Saved to ${SafeFileStore.OUTPUT_FOLDER} folder", ToastTone.SUCCESS)
                                } else {
                                    // Universal fallback for Android 8-9 (API 26-28) without storage permissions
                                    saveAsLauncher.launch(leadOut.displayName)
                                }
                            }
                            SecondaryActionTile(
                                icon = AdaptiveIcons.Edit,
                                label = "Rename",
                                modifier = Modifier.weight(1f)
                            ) {
                                renameText = Formatters.baseNameWithoutExt(leadOut.displayName)
                                showRenameDialog = true
                            }
                            SecondaryActionTile(
                                icon = AdaptiveIcons.Bolt,
                                label = "Chain tool",
                                modifier = Modifier.weight(1f)
                            ) {
                                onChainOutput(leadOut)
                            }
                            SecondaryActionTile(
                                icon = AdaptiveIcons.Plus,
                                label = "Another",
                                modifier = Modifier.weight(1f),
                                onClick = onProcessAnother
                            )
                        }
                    }
                }

                // Checksum 1-tap copy card
                if (job.toolId == ToolId.CHECKSUM_HASH && leadOut != null && leadOut.extraSummary.contains(':')) {
                    item {
                        val digest = leadOut.extraSummary.substringAfter(':').trim()
                        AdaptiveTile(modifier = Modifier.fillMaxWidth(), onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Checksum", digest))
                            toast.show("Checksum copied", ToastTone.SUCCESS)
                        }) {
                            Row(modifier = Modifier.padding(AdaptiveSpace.lg), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(AdaptiveIcons.Copy, null, tint = c.accent, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(leadOut.extraSummary.substringBefore(':'), style = AdaptiveType.labelStrong, color = c.accent)
                                    Text(digest, style = AdaptiveType.tabular, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // Metadata Ledger
                if (leadOut != null) {
                    item {
                        val savedFolderHint = when (job.category) {
                            com.a2z.studio.model.FileCategory.IMAGE -> "Pictures/${SafeFileStore.OUTPUT_FOLDER}"
                            com.a2z.studio.model.FileCategory.VIDEO -> "Movies/${SafeFileStore.OUTPUT_FOLDER}"
                            com.a2z.studio.model.FileCategory.AUDIO -> "Music/${SafeFileStore.OUTPUT_FOLDER}"
                            else -> "Downloads/${SafeFileStore.OUTPUT_FOLDER}"
                        }
                        AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LedgerRow("File", leadOut.displayName)
                                LedgerRow("Format", if (showTech) leadOut.extraSummary.ifBlank { job.outputFormat.label } else job.outputFormat.simpleLabel)
                                if (showTech) {
                                    LedgerRow("Engine", if (job.isHardwareAccelerated) "Hardware accelerated" else job.engineLabel.ifBlank { "On-device" })
                                }
                                LedgerRow("Outputs", if (job.outputs.size == 1) "1 file" else "${job.outputs.size} files")
                                LedgerRow("Save copy to", savedFolderHint)
                                LedgerRow("Original", "Kept untouched", valueColor = c.ok)
                            }
                        }
                    }
                }

                // Failed batch items breakdown
                if (job.failedItems.isNotEmpty() && isPartial) {
                    item {
                        Text("FAILED ITEMS", style = AdaptiveType.section, color = c.ink3)
                    }
                    item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                            job.failedItems.forEachIndexed { idx, fail ->
                                if (idx > 0) HorizontalDivider(color = c.hairline)
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(fail.displayName, style = AdaptiveType.bodyStrong, color = c.err)
                                    Text(fail.reason, style = AdaptiveType.label, color = c.ink2)
                                    Text(fail.nextStep, style = AdaptiveType.label, color = c.ink3)
                                }
                            }
                        }
                    }
                }

                // Optional safe delete-original prompt (never automatic!)
                if (leadOut != null && leadOut.originalUri.isNotBlank() && !isLarger) {
                    item {
                        Text(
                            text = "Want to remove the original? Tap to review.",
                            style = AdaptiveType.label,
                            color = c.ink3,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showDeleteOriginalConfirm = true }
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Frosted bottom bar for primary Share / Open
        if (leadOut != null) {
            FrostedBottomActionSheet(modifier = Modifier.align(Alignment.BottomCenter)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                            .background(if (isLarger) c.surface2 else c.accent)
                            .clickable {
                                if (isLarger) {
                                    onDiscardOutput(job.id); onBack()
                                } else {
                                    shareOutputs(context, job.outputs)
                                }
                            }
                            .semantics {
                                contentDescription = if (isLarger) "Keep original and discard larger output" else "Share processed file"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (isLarger) AdaptiveIcons.Trash else AdaptiveIcons.Share,
                                null,
                                tint = if (isLarger) c.ink else c.accentInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isLarger) "Keep original" else if (job.outputs.size > 1) "Share ${job.outputs.size} files" else "Share file",
                                style = AdaptiveType.bodyStrong,
                                color = if (isLarger) c.ink else c.accentInk
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(c.surface2)
                            .clickable { openOutput(context, leadOut) }
                            .semantics { contentDescription = "Open file in viewer app" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AdaptiveIcons.Open, null, tint = c.ink, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }

    if (showRenameDialog && leadOut != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename output") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("New file name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val renamed = SafeFileStore.renameOutput(context, leadOut.filePath, renameText)
                    if (renamed != null) {
                        val updated = job.outputs.map {
                            if (it.filePath == leadOut.filePath) it.copy(
                                filePath = renamed.first.absolutePath,
                                contentUri = renamed.second.toString(),
                                displayName = renamed.first.name
                            ) else it
                        }
                        onUpdateOutputs(job.id, updated)
                    } else {
                        toast.show("Name already exists or invalid", ToastTone.WARN)
                    }
                    showRenameDialog = false
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Enter password") },
            text = {
                OutlinedTextField(
                    value = pwdInput,
                    onValueChange = { pwdInput = it },
                    singleLine = true,
                    label = { Text("Password (memory only)") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = pwdInput
                    pwdInput = ""
                    showPasswordDialog = false
                    onRetry(job.id, p)
                    onBack()
                }) { Text("Unlock & Retry") }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteOriginalConfirm && leadOut != null) {
        AlertDialog(
            onDismissRequest = { showDeleteOriginalConfirm = false },
            title = { Text("Delete original file?") },
            text = { Text("A2Z Studio never deletes originals automatically. Most gallery/document URIs are read-only; if permitted, this removes the source file permanently.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteOriginalConfirm = false
                    val deleted = runCatching {
                        context.contentResolver.delete(Uri.parse(leadOut.originalUri), null, null) > 0
                    }.getOrDefault(false)
                    toast.show(
                        if (deleted) "Original removed" else "Android protected the original — remove it from Files or Gallery.",
                        if (deleted) ToastTone.SUCCESS else ToastTone.INFO
                    )
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteOriginalConfirm = false }) { Text("Keep original") }
            }
        )
    }
}

@Composable
private fun SecondaryActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    AdaptiveTile(modifier = modifier.sizeIn(minHeight = 64.dp), cornerRadius = 16.dp, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, null, tint = c.ink, modifier = Modifier.size(18.dp))
            Text(label, style = AdaptiveType.labelStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LedgerRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color? = null) {
    val c = AdaptiveTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = AdaptiveType.label, color = c.ink3)
        Spacer(Modifier.size(12.dp))
        Text(value, style = AdaptiveType.tabular.copy(fontWeight = FontWeight.Medium), color = valueColor ?: c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun shareOutputs(context: Context, items: List<OutputItem>) {
    if (items.isEmpty()) return
    val uris = items.map { Uri.parse(it.contentUri) }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = items.first().mimeType
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share output")) }
}

private fun openOutput(context: Context, item: OutputItem) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(item.contentUri), item.mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Open with")) }
}
