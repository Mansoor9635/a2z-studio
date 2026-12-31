package com.a2z.studio.ui.result

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.a2z.studio.designsystem.AdaptiveMotion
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val scope = rememberCoroutineScope()
    val c = AdaptiveTheme.colors
    val showTech = AdaptiveTheme.showTechnicalDetails
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var pwdInput by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var savedFolder by remember(job?.id) { mutableStateOf<String?>(null) }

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
    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(leadOut?.mimeType ?: "*/*")
    ) { destUri ->
        if (destUri != null && leadOut != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = context.contentResolver.openOutputStream(destUri) ?: error("No stream")
                        out.use { dst -> File(leadOut.filePath).inputStream().use { inp -> inp.copyTo(dst) } }
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    savedFolder = "Selected folder"
                    toast.show("Saved file", ToastTone.SUCCESS)
                } else {
                    toast.show("Couldn't save to that folder", ToastTone.ERROR)
                }
            }
        }
    }

    val saveOutputsToDevice: () -> Unit = {
        if (!isSaving && job.outputs.isNotEmpty()) {
            isSaving = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    var count = 0
                    var folder = ""
                    var firstUri: Uri? = null
                    job.outputs.forEach { item ->
                        val loc = SafeFileStore.saveCopyWithLocation(
                            context = context,
                            sourceFile = File(item.filePath),
                            displayName = item.displayName,
                            mimeType = item.mimeType
                        )
                        if (loc != null) {
                            count++
                            if (folder.isEmpty()) folder = loc.folderLabel
                            if (firstUri == null) firstUri = loc.uri
                        }
                    }
                    Triple(count, folder, firstUri)
                }
                isSaving = false
                val (savedCount, folder, firstUri) = result
                if (savedCount > 0) {
                    savedFolder = folder
                    val msg = if (savedCount == 1) "Saved to $folder" else "Saved $savedCount files to $folder"
                    toast.show(
                        text = msg,
                        tone = ToastTone.SUCCESS,
                        actionLabel = if (firstUri != null && leadOut != null) "Open" else null,
                        onAction = {
                            if (firstUri != null && leadOut != null) {
                                openUri(context, firstUri, leadOut.mimeType, toast)
                            }
                        }
                    )
                } else if (leadOut != null && !File(leadOut.filePath).exists() && job.outputs.size == 1) {
                    toast.show("Output file is missing", ToastTone.ERROR)
                } else if (job.outputs.size == 1 && leadOut != null) {
                    saveAsLauncher.launch(leadOut.displayName)
                } else {
                    toast.show("Couldn't save files — try Share instead", ToastTone.ERROR)
                }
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
                isPartial -> Triple("${job.outputs.size} done", c.warn, c.warnBg)
                isFailed -> Triple("Couldn't finish", c.err, c.errBg)
                isCancelled -> Triple("Cancelled", c.ink2, c.surface2)
                savedFolder != null -> Triple("Saved", c.ok, c.okBg)
                else -> Triple("Ready", c.accent, c.accentSoft)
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
                                    else -> "Couldn't finish"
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
                                title = "Cancelled",
                                message = "Your original file was not changed.",
                                primaryLabel = "Retry",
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
                                nextStep = "This file is already tightly compressed.",
                                primaryLabel = "Keep original",
                                onPrimary = {
                                    onDiscardOutput(job.id)
                                    toast.show("Kept original file", ToastTone.INFO)
                                    onBack()
                                },
                                secondaryLabel = "Retry",
                                onSecondary = { onRetry(job.id, null) }
                            )
                        }
                    }

                    isPartial -> {
                        item {
                            StateCallout(
                                tone = CalloutTone.WARN,
                                icon = AdaptiveIcons.Alert,
                                title = "${job.outputs.size} succeeded, ${job.failedItems.size} failed",
                                message = "Save the completed files or retry only the failed ones.",
                                primaryLabel = "Retry failed (${job.failedItems.size})",
                                onPrimary = { onRetryFailed(job.id) }
                            )
                        }
                    }
                }

                // Savings Card
                val showSavingsCard = job.outputs.isNotEmpty() && job.totalInputBytes > 0L &&
                    job.toolId !in setOf(ToolId.ARCHIVE_EXTRACT, ToolId.CHECKSUM_HASH, ToolId.PDF_TO_IMAGES)
                if (showSavingsCard) {
                    item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth(), cornerRadius = AdaptiveRadius.hero) {
                            Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                val grew = job.totalOutputBytes > job.totalInputBytes
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Text(
                                            if (isLarger || grew) "Size change" else "Storage saved",
                                            style = AdaptiveType.label,
                                            color = c.ink3
                                        )
                                        Text(
                                            text = Formatters.deltaBadge(job.totalInputBytes, job.totalOutputBytes),
                                            style = AdaptiveType.heroMetric,
                                            color = if (isLarger || grew) c.warn else c.ok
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
                                val maxSize = maxOf(job.totalInputBytes, job.totalOutputBytes).coerceAtLeast(1L).toFloat()
                                var barsReady by remember(job.id) { mutableStateOf(false) }
                                androidx.compose.runtime.LaunchedEffect(job.id) { barsReady = true }
                                val origFrac by animateFloatAsState(
                                    targetValue = if (barsReady) job.totalInputBytes / maxSize else 0f,
                                    animationSpec = AdaptiveMotion.adaptiveTween(AdaptiveTheme.reducedMotion, 360),
                                    label = "origBar"
                                )
                                val outFrac by animateFloatAsState(
                                    targetValue = if (barsReady) (job.totalOutputBytes / maxSize).coerceIn(0.03f, 1f) else 0f,
                                    animationSpec = AdaptiveMotion.adaptiveTween(AdaptiveTheme.reducedMotion, 420),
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
                                        Text(Formatters.bytes(job.totalOutputBytes), style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold), color = if (isLarger || grew) c.warn else c.ok)
                                    }
                                    Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(AdaptiveRadius.pill)).background(c.surface3)) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(outFrac).clip(RoundedCornerShape(AdaptiveRadius.pill)).background(if (isLarger || grew) c.warn else c.ok))
                                    }
                                }
                            }
                        }
                    }
                }

                // Real Before / After Preview Slider (image & video frame comparisons)
                if (leadOut != null && (leadOut.previewBeforePath.isNotBlank() || leadOut.previewAfterPath.isNotBlank())) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("DRAG TO COMPARE", style = AdaptiveType.section, color = c.ink3)
                            BeforeAfterSlider(leadOut.previewBeforePath, leadOut.previewAfterPath)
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
                            toast.show("Copied fingerprint", ToastTone.SUCCESS)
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

                // Compact output summary card
                if (leadOut != null) {
                    item {
                        val targetFolder = SafeFileStore.folderLabelForMime(leadOut.mimeType)
                        AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LedgerRow("File", leadOut.displayName)
                                LedgerRow("Format", if (showTech) leadOut.extraSummary.ifBlank { job.outputFormat.label } else job.outputFormat.simpleLabel)
                                if (job.outputs.size > 1) {
                                    LedgerRow("Files", "${job.outputs.size} created")
                                }
                                LedgerRow(
                                    label = if (savedFolder != null) "Saved in" else "Save to",
                                    value = savedFolder ?: targetFolder,
                                    valueColor = if (savedFolder != null) c.ok else c.ink2
                                )
                                if (showTech) {
                                    LedgerRow("Engine", if (job.isHardwareAccelerated) "Hardware accelerated" else job.engineLabel.ifBlank { "On-device" })
                                }
                            }
                        }
                    }
                }

                // Clean secondary actions
                if (leadOut != null) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryActionTile(
                                icon = AdaptiveIcons.Edit,
                                label = "Rename",
                                modifier = Modifier.weight(1f)
                            ) {
                                renameText = Formatters.baseNameWithoutExt(leadOut.displayName)
                                showRenameDialog = true
                            }
                            SecondaryActionTile(
                                icon = AdaptiveIcons.Share,
                                label = if (job.outputs.size > 1) "Share all" else "Share",
                                modifier = Modifier.weight(1f)
                            ) {
                                shareOutputs(context, job.outputs, toast)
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

                // Failed batch items breakdown
                if (job.failedItems.isNotEmpty() && isPartial) {
                    item { Text("FAILED ITEMS", style = AdaptiveType.section, color = c.ink3) }
                    item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                            job.failedItems.forEachIndexed { idx, fail ->
                                if (idx > 0) HorizontalDivider(color = c.hairline)
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(fail.displayName, style = AdaptiveType.bodyStrong, color = c.err)
                                    Text(fail.reason, style = AdaptiveType.label, color = c.ink2)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom primary bar: unmistakable SAVE (or Save all) + OPEN
        if (leadOut != null) {
            FrostedBottomActionSheet(modifier = Modifier.align(Alignment.BottomCenter)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val saveBg = when {
                        isLarger -> c.surface2
                        savedFolder != null -> c.ok
                        else -> c.accent
                    }
                    val saveFg = when {
                        isLarger -> c.ink
                        savedFolder != null -> if (c.isDark) androidx.compose.ui.graphics.Color(0xFF052016) else androidx.compose.ui.graphics.Color.White
                        else -> c.accentInk
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                            .background(saveBg)
                            .clickable(enabled = !isSaving) {
                                if (isLarger) {
                                    onDiscardOutput(job.id)
                                    toast.show("Kept original file", ToastTone.INFO)
                                    onBack()
                                } else {
                                    saveOutputsToDevice()
                                }
                            }
                            .semantics {
                                contentDescription = when {
                                    isLarger -> "Keep original and discard larger output"
                                    savedFolder != null -> "Saved to $savedFolder"
                                    job.outputs.size > 1 -> "Save all ${job.outputs.size} files to device"
                                    else -> "Save file to device"
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when {
                                isSaving -> CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = saveFg,
                                    strokeWidth = 2.dp
                                )
                                isLarger -> Icon(AdaptiveIcons.Trash, null, tint = saveFg, modifier = Modifier.size(18.dp))
                                savedFolder != null -> Icon(AdaptiveIcons.Check, null, tint = saveFg, modifier = Modifier.size(18.dp))
                                else -> Icon(AdaptiveIcons.Download, null, tint = saveFg, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = when {
                                    isLarger -> "Keep original"
                                    isSaving -> "Saving\u2026"
                                    savedFolder != null -> "Saved"
                                    job.outputs.size > 1 -> "Save all (${job.outputs.size})"
                                    else -> "Save file"
                                },
                                style = AdaptiveType.bodyStrong,
                                color = saveFg,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(c.surface2)
                            .clickable { openOutput(context, leadOut, toast) }
                            .semantics { contentDescription = "Open file" },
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
            title = { Text("Rename file") },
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
                        savedFolder = null
                        toast.show("Renamed to ${renamed.first.name}", ToastTone.SUCCESS)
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
}

@Composable
private fun SecondaryActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    AdaptiveTile(modifier = modifier.sizeIn(minHeight = 62.dp), cornerRadius = 16.dp, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp, horizontal = 8.dp),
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
        Text(
            value,
            style = AdaptiveType.tabular.copy(fontWeight = FontWeight.Medium),
            color = valueColor ?: c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

private fun shareOutputs(
    context: Context,
    items: List<OutputItem>,
    toast: com.a2z.studio.ui.components.AdaptiveToastController
) {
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
    runCatching { context.startActivity(Intent.createChooser(intent, "Share")) }
        .onFailure { toast.show("Couldn't open share sheet", ToastTone.ERROR) }
}

private fun openOutput(
    context: Context,
    item: OutputItem,
    toast: com.a2z.studio.ui.components.AdaptiveToastController
) {
    if (!File(item.filePath).exists()) {
        toast.show("File is no longer available", ToastTone.WARN)
        return
    }
    openUri(context, Uri.parse(item.contentUri), item.mimeType, toast)
}

private fun openUri(
    context: Context,
    uri: Uri,
    mimeType: String,
    toast: com.a2z.studio.ui.components.AdaptiveToastController
) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Open with")) }
        .onFailure { toast.show("No app found to open this file", ToastTone.WARN) }
}
