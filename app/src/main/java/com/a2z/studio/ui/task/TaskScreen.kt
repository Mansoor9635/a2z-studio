package com.a2z.studio.ui.task

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveMotion
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.designsystem.categoryPalette
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.SizeEstimator
import com.a2z.studio.engine.ToolCatalog
import com.a2z.studio.model.AdvancedOptions
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.AdaptiveSwitch
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.FrostedBottomActionSheet
import com.a2z.studio.ui.components.MorphCtaState
import com.a2z.studio.ui.components.MorphingActionButton
import com.a2z.studio.ui.components.SkeletonBlock
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.TopScreenBar
import com.a2z.studio.ui.components.rememberSkeletonAlpha
import com.a2z.studio.ui.components.toolIcon

@Composable
fun TaskScreen(
    files: List<InputFileInfo>,
    isInspecting: Boolean,
    initialTool: ToolId?,
    initialPreset: SmartPreset?,
    initialFormat: OutputFormat?,
    initialAdvanced: AdvancedOptions?,
    activeJob: JobRecord?,
    stripExifDefault: Boolean,
    onAddMoreFiles: () -> Unit,
    onRemoveFile: (String) -> Unit,
    onStartTask: (TaskConfig, String?) -> Unit,
    onSavePreset: (String, TaskConfig) -> Unit,
    onClearCache: () -> Unit,
    onOpenResult: (String) -> Unit,
    onOpenQueue: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val showTech = AdaptiveTheme.showTechnicalDetails

    val lead = files.firstOrNull()
    val applicable = remember(lead?.category, files.size, initialTool) {
        if (lead != null) {
            val base = ToolCatalog.applicableTools(lead.category, files.size)
            if (initialTool != null && initialTool !in base) listOf(initialTool) + base else base
        } else if (initialTool != null) listOf(initialTool) else ToolCatalog.all.take(4)
    }

    var selectedTool by remember(initialTool, lead?.uriString, files.size) {
        mutableStateOf(
            initialTool ?: lead?.let { ToolCatalog.defaultToolFor(it.category, it.detectedExt, files.size) } ?: ToolId.IMAGE_COMPRESS
        )
    }
    var selectedPreset by remember(selectedTool, initialPreset) {
        mutableStateOf(initialPreset ?: SmartPreset.BALANCED)
    }
    val formats = remember(selectedTool) { ToolCatalog.formatsFor(selectedTool) }
    var selectedFormat by remember(selectedTool, initialFormat) {
        mutableStateOf(initialFormat?.takeIf { it in formats } ?: formats.first())
    }
    var advanced by remember(initialAdvanced, stripExifDefault) {
        mutableStateOf((initialAdvanced ?: AdvancedOptions()).copy(stripMetadata = stripExifDefault))
    }
    var advancedExpanded by remember { mutableStateOf(false) }
    val passwordState = rememberTextFieldState()
    var showPassword by remember { mutableStateOf(false) }

    // Target Size strictly in KB: initialize once per file list / saved preset, never overwrite user edits.
    val inputTotalKb = remember(files) {
        (files.sumOf { it.sizeBytes } / 1024L).coerceAtLeast(10L)
    }
    var userEditedTarget by remember(inputTotalKb) { mutableStateOf(false) }
    var targetSizeInput by remember(inputTotalKb, initialAdvanced?.targetSizeKb) {
        val defaultKb = if (initialAdvanced != null && initialPreset == SmartPreset.TARGET_SIZE) {
            initialAdvanced.targetSizeKb.coerceIn(5L, 500_000L)
        } else {
            (inputTotalKb / 2L).coerceIn(10L, 50_000L)
        }
        mutableStateOf(defaultKb.toString())
    }
    LaunchedEffect(inputTotalKb) {
        if (!userEditedTarget && (initialPreset != SmartPreset.TARGET_SIZE || initialAdvanced == null)) {
            val defaultKb = (inputTotalKb / 2L).coerceIn(10L, 50_000L)
            advanced = advanced.copy(targetSizeKb = defaultKb)
        }
    }
    val realThumb by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, lead?.uriString, lead?.category) {
        value = if (lead != null && lead.category == com.a2z.studio.model.FileCategory.IMAGE) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val uri = android.net.Uri.parse(lead.uriString)
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                    while (maxSide / sample > 240) sample *= 2
                    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
                }.getOrNull()
            }
        } else null
    }

    var applyToAllBatch by remember { mutableStateOf(true) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    LaunchedEffect(activeJob?.status) {
        if (activeJob?.status == JobStatus.COMPLETED ||
            activeJob?.status == JobStatus.OUTPUT_LARGER ||
            activeJob?.status == JobStatus.PARTIAL_FAILURE
        ) {
            onOpenResult(activeJob.id)
        }
    }

    val config = remember(selectedTool, selectedPreset, selectedFormat, advanced) {
        TaskConfig(selectedTool, selectedPreset, selectedFormat, advanced)
    }
    val estimate = remember(files, config) {
        SizeEstimator.estimate(context, files, config)
    }
    val needsPassword = files.any { it.isPasswordProtected } || selectedTool == ToolId.PDF_SECURITY
    val hasCorrupt = files.any { it.isCorrupt }

    val ctaState = when (activeJob?.status) {
        JobStatus.QUEUED, JobStatus.RUNNING -> MorphCtaState.RUNNING
        JobStatus.COMPLETED, JobStatus.PARTIAL_FAILURE, JobStatus.OUTPUT_LARGER -> MorphCtaState.DONE
        JobStatus.FAILED -> MorphCtaState.ERROR
        else -> MorphCtaState.IDLE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val badgePal = lead?.let { c.categoryPalette(it.category) }
            TopScreenBar(
                title = if (files.size > 1) "Batch task" else "New task",
                badge = lead?.let { "${it.category.label.uppercase()} · ${it.detectedExt.uppercase().ifBlank { "FILE" }}" },
                badgeColor = badgePal?.ink ?: c.accent,
                badgeBg = badgePal?.container ?: c.accentSoft,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = AdaptiveSpace.lg,
                    end = AdaptiveSpace.lg,
                    top = AdaptiveSpace.sm,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
            ) {
                // Loading / Inspecting Skeleton Handoff (mirrors exact layout so content glides in cleanly)
                if (isInspecting) {
                    item {
                        val skelAlpha = rememberSkeletonAlpha()
                        Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)) {
                            AdaptiveTile(modifier = Modifier.fillMaxWidth(), cornerRadius = AdaptiveRadius.tileLg) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SkeletonBlock(modifier = Modifier.size(52.dp), height = 52.dp, cornerRadius = 14.dp, alpha = skelAlpha)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.65f), height = 15.dp, alpha = skelAlpha)
                                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.42f), height = 12.dp, alpha = skelAlpha)
                                    }
                                    SkeletonBlock(modifier = Modifier.width(62.dp), height = 34.dp, cornerRadius = AdaptiveRadius.pill, alpha = skelAlpha)
                                }
                            }
                            SkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 46.dp, cornerRadius = AdaptiveRadius.control, alpha = skelAlpha)
                            AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(AdaptiveSpace.lg),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SkeletonBlock(modifier = Modifier.width(96.dp), height = 16.dp, cornerRadius = 6.dp, alpha = skelAlpha)
                                        SkeletonBlock(modifier = Modifier.width(140.dp), height = 26.dp, alpha = skelAlpha)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SkeletonBlock(modifier = Modifier.width(68.dp), height = 12.dp, alpha = skelAlpha)
                                        SkeletonBlock(modifier = Modifier.width(48.dp), height = 12.dp, alpha = skelAlpha)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.md), modifier = Modifier.fillMaxWidth()) {
                                SkeletonBlock(modifier = Modifier.weight(1f), height = 76.dp, cornerRadius = AdaptiveRadius.tile, alpha = skelAlpha)
                                SkeletonBlock(modifier = Modifier.weight(1f), height = 76.dp, cornerRadius = AdaptiveRadius.tile, alpha = skelAlpha)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.md), modifier = Modifier.fillMaxWidth()) {
                                SkeletonBlock(modifier = Modifier.weight(1f), height = 76.dp, cornerRadius = AdaptiveRadius.tile, alpha = skelAlpha)
                                SkeletonBlock(modifier = Modifier.weight(1f), height = 76.dp, cornerRadius = AdaptiveRadius.tile, alpha = skelAlpha)
                            }
                        }
                    }
                } else if (files.isEmpty()) {
                    item {
                        StateCallout(
                            tone = CalloutTone.NEUTRAL,
                            icon = AdaptiveIcons.Folder,
                            title = "Pick files for ${selectedTool.title}",
                            message = selectedTool.description,
                            primaryLabel = "Add files",
                            onPrimary = onAddMoreFiles
                        )
                    }
                } else {
                    // File Preview & Batch Strip
                    item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth(), cornerRadius = AdaptiveRadius.tileLg) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val first = files.first()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (realThumb != null) {
                                        Image(
                                            bitmap = realThumb!!.asImageBitmap(),
                                            contentDescription = first.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(1.dp, c.hairline, RoundedCornerShape(14.dp))
                                        )
                                    } else {
                                        CategoryIconBadge(first.category, toolIcon(selectedTool), size = 52.dp, iconSize = 24.dp, cornerRadius = 14.dp)
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (files.size == 1) first.displayName else "${files.size} files selected",
                                            style = AdaptiveType.title,
                                            color = c.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val detail = buildString {
                                            append(Formatters.bytes(files.sumOf { it.sizeBytes }))
                                            if (files.size == 1) {
                                                if (first.width > 0 && first.height > 0) append(" \u00B7 ${first.width}\u00D7${first.height}")
                                                if (first.durationMs > 0L) append(" \u00B7 ${Formatters.duration(first.durationMs)}")
                                                if (first.pageCount > 0) append(" \u00B7 ${first.pageCount} pages")
                                                if (first.archiveEntries > 0) append(" \u00B7 ${first.archiveEntries} entries")
                                            } else {
                                                append(" total")
                                            }
                                        }
                                        Text(detail, style = AdaptiveType.tabular, color = c.ink3, maxLines = 1)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minHeight = 36.dp)
                                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                            .background(c.surface2)
                                            .clickable(onClick = onAddMoreFiles)
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("+ Add", style = AdaptiveType.labelStrong, color = c.ink)
                                    }
                                }
                                if (files.size > 1) {
                                    HorizontalDivider(color = c.hairline)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Apply settings to all ${files.size} files", style = AdaptiveType.labelStrong, color = c.ink2)
                                        AdaptiveSwitch(checked = applyToAllBatch, onCheckedChange = { applyToAllBatch = it }, contentDesc = "Apply settings to all files")
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        files.forEach { f ->
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                    .background(c.surface2)
                                                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(f.displayName, style = AdaptiveType.label, color = c.ink, maxLines = 1)
                                                Icon(
                                                    AdaptiveIcons.Close,
                                                    "Remove ${f.displayName}",
                                                    tint = c.ink3,
                                                    modifier = Modifier
                                                        .size(15.dp)
                                                        .clickable { onRemoveFile(f.uriString) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Warning / Error Pre-checks
                    if (hasCorrupt) {
                        item {
                            StateCallout(
                                tone = CalloutTone.ERROR,
                                icon = AdaptiveIcons.Alert,
                                title = "File looks unreadable or corrupt",
                                message = "One or more selected files could not be opened or parsed.",
                                nextStep = "Remove the damaged file or verify it opens in another app."
                            )
                        }
                    }
                    if (estimate.isLowStorage) {
                        item {
                            StateCallout(
                                tone = CalloutTone.WARN,
                                icon = AdaptiveIcons.Alert,
                                title = "Low storage space",
                                message = "Estimated output + buffer needs ~${Formatters.bytes(estimate.estimatedBytes + 64L * 1024 * 1024)}, only ${Formatters.bytes(estimate.availableBytes)} free.",
                                nextStep = "Clear temp cache or choose Smallest preset.",
                                primaryLabel = "Clear cache",
                                onPrimary = onClearCache,
                                secondaryLabel = "Use Smallest",
                                onSecondary = { selectedPreset = SmartPreset.SMALLEST }
                            )
                        }
                    }

                    // Applicable Actions Segmented Strip
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(AdaptiveRadius.control))
                                .background(c.surface2)
                                .padding(4.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            applicable.forEach { t ->
                                val active = t == selectedTool
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minHeight = 40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                                        .clickable { selectedTool = t }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = t.shortTitle,
                                        style = AdaptiveType.labelStrong,
                                        color = if (active) c.ink else c.ink2,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Live Estimated Output Size Hero Card (hidden when selected file is corrupt/unreadable)
                    if (!hasCorrupt) item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(AdaptiveSpace.lg),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(c.accentSoft)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text("ESTIMATED", style = AdaptiveType.section.copy(fontWeight = FontWeight.Bold), color = c.accent)
                                        }
                                        Text(Formatters.eta(estimate.estimatedSeconds), style = AdaptiveType.tabular, color = c.ink3)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(Formatters.bytes(estimate.estimatedBytes), style = AdaptiveType.metric, color = c.ink)
                                        val isSmaller = estimate.deltaPercent <= 0
                                        Box(
                                            modifier = Modifier
                                                .padding(bottom = 2.dp)
                                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                .background(if (isSmaller) c.okBg else c.warnBg)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = if (estimate.deltaPercent < 0) "\u2212${kotlin.math.abs(estimate.deltaPercent)}%" else "+${estimate.deltaPercent}%",
                                                style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isSmaller) c.ok else c.warn
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (showTech) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(AdaptiveIcons.Bolt, null, tint = c.ink2, modifier = Modifier.size(14.dp))
                                            Text(estimate.engineBadge, style = AdaptiveType.labelStrong, color = c.ink2)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(estimate.summary, style = AdaptiveType.tabular, color = c.ink3)
                                    } else {
                                        Text("On-device", style = AdaptiveType.labelStrong, color = c.ink2)
                                        Spacer(Modifier.height(4.dp))
                                        Text(selectedFormat.simpleLabel, style = AdaptiveType.tabular, color = c.ink3)
                                    }
                                }
                            }
                        }
                    }

                    // Password Prompt (in-memory only, never persisted)
                    if (needsPassword) {
                        item {
                            AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(AdaptiveIcons.Lock, null, tint = c.document.ink, modifier = Modifier.size(18.dp))
                                        Text(
                                            if (selectedTool == ToolId.PDF_SECURITY && advanced.protectPdf) "Set encryption password" else "Password required",
                                            style = AdaptiveType.title,
                                            color = c.ink
                                        )
                                    }
                                    OutlinedSecureTextField(
                                        state = passwordState,
                                        placeholder = { Text("Enter password (memory only)") },
                                        textObfuscationMode = if (showPassword) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                                        trailingIcon = {
                                            TextButton(onClick = { showPassword = !showPassword }) {
                                                Text(if (showPassword) "Hide" else "Show", color = c.accent)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Used strictly in memory and never saved to disk.", style = AdaptiveType.label, color = c.ink3)
                                }
                            }
                        }
                    }

                    // Smart Presets 2x2 Grid + KB Target Size Slider Studio
                    item {
                        Column(
                            modifier = Modifier.animateContentSize(AdaptiveMotion.adaptiveSpring(reduced)),
                            verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("SMART PRESET", style = AdaptiveType.section, color = c.ink3)
                                Text(
                                    text = "Save preset",
                                    style = AdaptiveType.labelStrong,
                                    color = c.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showSavePresetDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.md), modifier = Modifier.fillMaxWidth()) {
                                PresetTile(SmartPreset.SMALLEST, selectedPreset == SmartPreset.SMALLEST, Modifier.weight(1f)) {
                                    selectedPreset = SmartPreset.SMALLEST
                                }
                                PresetTile(SmartPreset.BALANCED, selectedPreset == SmartPreset.BALANCED, Modifier.weight(1f)) {
                                    selectedPreset = SmartPreset.BALANCED
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.md), modifier = Modifier.fillMaxWidth()) {
                                PresetTile(SmartPreset.BEST_QUALITY, selectedPreset == SmartPreset.BEST_QUALITY, Modifier.weight(1f)) {
                                    selectedPreset = SmartPreset.BEST_QUALITY
                                }
                                PresetTile(SmartPreset.TARGET_SIZE, selectedPreset == SmartPreset.TARGET_SIZE, Modifier.weight(1f)) {
                                    selectedPreset = SmartPreset.TARGET_SIZE
                                }
                            }
                            AnimatedVisibility(
                                visible = selectedPreset == SmartPreset.TARGET_SIZE,
                                enter = expandVertically(AdaptiveMotion.adaptiveSpring(reduced)),
                                exit = shrinkVertically(AdaptiveMotion.adaptiveSpring(reduced))
                            ) {
                                val haptics = LocalHapticFeedback.current
                                val hapticsOn = AdaptiveTheme.hapticsEnabled
                                val minKb = if (inputTotalKb <= 2000L) 5f else maxOf(10L, (inputTotalKb * 0.02).toLong()).toFloat()
                                val maxKb = maxOf(minKb + 50f, inputTotalKb.toFloat())
                                val sliderVal = advanced.targetSizeKb.toFloat().coerceIn(minKb, maxKb)

                                AdaptiveTile(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    cornerRadius = AdaptiveRadius.tile
                                ) {
                                    Column(
                                        modifier = Modifier.padding(AdaptiveSpace.lg),
                                        verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Target size", style = AdaptiveType.title, color = c.ink)
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                    .background(c.accentSoft)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    Formatters.kbWithHint(advanced.targetSizeKb),
                                                    style = AdaptiveType.labelStrong.copy(fontFeatureSettings = "tnum"),
                                                    color = c.accent
                                                )
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                            Slider(
                                                value = sliderVal,
                                                onValueChange = { raw ->
                                                    val step = when {
                                                        raw <= 200f -> 1L
                                                        raw <= 1000f -> 5L
                                                        else -> 10L
                                                    }
                                                    val kb = ((raw / step).toLong() * step).coerceIn(minKb.toLong(), maxKb.toLong())
                                                    if (hapticsOn && kotlin.math.abs(kb - advanced.targetSizeKb) >= maxOf(5L, (maxKb / 20f).toLong())) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    userEditedTarget = true
                                                    advanced = advanced.copy(targetSizeKb = kb)
                                                    targetSizeInput = kb.toString()
                                                },
                                                valueRange = minKb..maxKb,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = c.accent,
                                                    activeTrackColor = c.accent,
                                                    inactiveTrackColor = c.surface3
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .semantics { contentDescription = "Target size slider in kilobytes" }
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(String.format(java.util.Locale.US, "%,d KB", minKb.toLong()), style = AdaptiveType.tabular, color = c.ink3)
                                                Text("${String.format(java.util.Locale.US, "%,d KB", maxKb.toLong())} (original)", style = AdaptiveType.tabular, color = c.ink3)
                                            }
                                        }

                                        // Quick % and KB preset chips
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val pctChips = listOf(25, 50, 75).map { pct ->
                                                val kb = ((inputTotalKb * pct) / 100L).coerceAtLeast(5L)
                                                "$pct%" to kb
                                            }
                                            val kbChips = listOf(50L, 100L, 250L, 500L, 1024L, 2048L)
                                                .filter { it < inputTotalKb }
                                                .map { "$it KB" to it }
                                            (pctChips + kbChips).distinctBy { it.second }.forEach { (lbl, kb) ->
                                                OptionChip(lbl, advanced.targetSizeKb == kb) {
                                                    userEditedTarget = true
                                                    advanced = advanced.copy(targetSizeKb = kb)
                                                    targetSizeInput = kb.toString()
                                                }
                                            }
                                        }

                                        // Synchronized custom KB input + optional resolution override
                                        OutlinedTextField(
                                            value = targetSizeInput,
                                            onValueChange = { txt ->
                                                val digits = txt.filter { it.isDigit() }.take(7)
                                                userEditedTarget = true
                                                targetSizeInput = digits
                                                digits.toLongOrNull()?.takeIf { it >= 5L }?.let { kb ->
                                                    advanced = advanced.copy(targetSizeKb = kb)
                                                }
                                            },
                                            label = { Text("Custom size (KB)") },
                                            suffix = { Text("KB", style = AdaptiveType.labelStrong, color = c.ink3) },
                                            supportingText = if (advanced.targetSizeKb >= 1024L) {
                                                { Text(Formatters.kbWithHint(advanced.targetSizeKb), style = AdaptiveType.tabular, color = c.ink3) }
                                            } else null,
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (selectedTool.category in setOf(com.a2z.studio.model.FileCategory.IMAGE, com.a2z.studio.model.FileCategory.VIDEO)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Max size:", style = AdaptiveType.label, color = c.ink3)
                                                val sizeOptions = if (selectedTool.category == com.a2z.studio.model.FileCategory.IMAGE) {
                                                    listOf(null to "Auto", 720 to "720 px", 1080 to "1080 px", 2160 to "Original")
                                                } else {
                                                    listOf(null to "Auto", 720 to "720p", 1080 to "1080p", 2160 to "Original")
                                                }
                                                sizeOptions.forEach { (px, lbl) ->
                                                    OptionChip(lbl, advanced.maxWidthOrEdge == px) {
                                                        advanced = advanced.copy(maxWidthOrEdge = px)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Output Format Picker
                    if (formats.size > 1) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("OUTPUT FORMAT", style = AdaptiveType.section, color = c.ink3)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    formats.forEach { fmt ->
                                        val on = fmt == selectedFormat
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minHeight = 44.dp)
                                                .clip(RoundedCornerShape(AdaptiveRadius.chip))
                                                .background(if (on) c.accentSoft else c.surface)
                                                .border(if (on) 1.5.dp else 1.dp, if (on) c.accent else c.hairline, RoundedCornerShape(AdaptiveRadius.chip))
                                                .clickable { selectedFormat = fmt }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                if (showTech) fmt.label else fmt.simpleLabel,
                                                style = AdaptiveType.labelStrong,
                                                color = if (on) c.accent else c.ink
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Collapsed Advanced Controls Accordion
                    item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = AdaptiveSpace.minTouch)
                                    .clickable { advancedExpanded = !advancedExpanded }
                                    .padding(horizontal = AdaptiveSpace.lg, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(AdaptiveIcons.Sliders, null, tint = c.ink2, modifier = Modifier.size(17.dp))
                                    Text("Advanced controls", style = AdaptiveType.bodyStrong, color = c.ink2)
                                }
                                val chevronAngle by animateFloatAsState(
                                    targetValue = if (advancedExpanded) 180f else 0f,
                                    animationSpec = AdaptiveMotion.adaptiveSpring(reduced),
                                    label = "advChevron"
                                )
                                Icon(
                                    AdaptiveIcons.ChevronDown,
                                    if (advancedExpanded) "Collapse advanced controls" else "Expand advanced controls",
                                    tint = c.ink3,
                                    modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronAngle }
                                )
                            }
                            AnimatedVisibility(
                                visible = advancedExpanded,
                                enter = expandVertically(AdaptiveMotion.adaptiveSpring(reduced)),
                                exit = shrinkVertically(AdaptiveMotion.adaptiveSpring(reduced))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = AdaptiveSpace.lg, end = AdaptiveSpace.lg, bottom = AdaptiveSpace.lg),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    HorizontalDivider(color = c.hairline)
                                    AdvancedControlsPanel(
                                        tool = selectedTool,
                                        advanced = advanced,
                                        onChange = { advanced = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Frosted Glass Bottom Sheet hosting the Signature Shape-Morphing CTA
        FrostedBottomActionSheet(modifier = Modifier.align(Alignment.BottomCenter)) {
            MorphingActionButton(
                state = ctaState,
                idleText = if (files.isEmpty()) "Add files to start" else "Start · Est. ${Formatters.bytes(estimate.estimatedBytes)}",
                runningText = "${activeJob?.statusMessage ?: "Working"} · ${((activeJob?.progress ?: 0f) * 100).toInt()}%",
                doneText = "Done · View result",
                progress = activeJob?.progress ?: 0f,
                enabled = !isInspecting && !hasCorrupt,
                onClick = {
                    when {
                        files.isEmpty() -> onAddMoreFiles()
                        ctaState == MorphCtaState.RUNNING -> onOpenQueue()
                        ctaState == MorphCtaState.DONE && activeJob != null -> onOpenResult(activeJob.id)
                        else -> onStartTask(config, passwordState.text.toString().ifBlank { null })
                    }
                }
            )
        }
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save reusable preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    singleLine = true,
                    placeholder = { Text("e.g. WhatsApp 720p MP4") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSavePreset(presetName, config)
                    presetName = ""
                    showSavePresetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PresetTile(preset: SmartPreset, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    AdaptiveTile(
        modifier = modifier.height(76.dp),
        cornerRadius = AdaptiveRadius.tile,
        backgroundColor = if (selected) c.accentSoft else c.surface,
        borderColor = if (selected) c.accent else c.hairline,
        onClick = onClick,
        contentDesc = "${preset.label}, ${preset.subtitle}"
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(preset.label, style = AdaptiveType.title, color = c.ink, maxLines = 1, modifier = Modifier.weight(1f))
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(c.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AdaptiveIcons.Check, null, tint = c.accentInk, modifier = Modifier.size(11.dp))
                    }
                }
            }
            Text(preset.subtitle, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AdvancedControlsPanel(
    tool: ToolId,
    advanced: AdvancedOptions,
    onChange: (AdvancedOptions) -> Unit
) {
    val c = AdaptiveTheme.colors
    // Strip metadata / EXIF toggle applies across images, video, audio & PDFs
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Remove location & photo details", style = AdaptiveType.bodyStrong, color = c.ink)
            Text("Keep private info out of saved copies", style = AdaptiveType.label, color = c.ink3)
        }
        AdaptiveSwitch(checked = advanced.stripMetadata, onCheckedChange = { onChange(advanced.copy(stripMetadata = it)) }, contentDesc = "Remove location and photo details")
    }

    OutlinedTextField(
        value = advanced.renamePrefix,
        onValueChange = { onChange(advanced.copy(renamePrefix = it)) },
        label = { Text("Output name prefix (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    when (tool) {
        ToolId.IMAGE_COMPRESS, ToolId.IMAGE_CONVERT, ToolId.IMAGE_RESIZE, ToolId.IMAGE_TRANSFORM -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("Original", "1:1", "4:5", "16:9").forEach { ratio ->
                    OptionChip("Crop $ratio", advanced.cropRatio == ratio) { onChange(advanced.copy(cropRatio = ratio)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(0, 90, 180, 270).forEach { deg ->
                    OptionChip("Rotate $deg\u00B0", advanced.rotateDegrees == deg) { onChange(advanced.copy(rotateDegrees = deg)) }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Flip horizontally", style = AdaptiveType.body, color = c.ink)
                AdaptiveSwitch(checked = advanced.flipHorizontal, onCheckedChange = { onChange(advanced.copy(flipHorizontal = it)) }, contentDesc = "Flip horizontally")
            }
        }
        ToolId.VIDEO_COMPRESS, ToolId.VIDEO_CONVERT, ToolId.VIDEO_TRIM -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Mute audio track", style = AdaptiveType.body, color = c.ink)
                AdaptiveSwitch(checked = advanced.muteAudio, onCheckedChange = { onChange(advanced.copy(muteAudio = it)) }, contentDesc = "Mute audio track")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(null to "Auto Res", 720 to "720p", 1080 to "1080p", 2160 to "4K").forEach { (valPx, lbl) ->
                    OptionChip(lbl, advanced.maxWidthOrEdge == valPx) { onChange(advanced.copy(maxWidthOrEdge = valPx)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(null to "Auto FPS", 24 to "24 fps", 30 to "30 fps", 60 to "60 fps").forEach { (fps, lbl) ->
                    OptionChip(lbl, advanced.videoFps == fps) { onChange(advanced.copy(videoFps = fps)) }
                }
            }
        }
        ToolId.VIDEO_TO_GIF -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(320, 480, 640).forEach { w ->
                    OptionChip("${w}px wide", advanced.gifWidth == w) { onChange(advanced.copy(gifWidth = w)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(10, 12, 15, 20).forEach { fps ->
                    OptionChip("$fps fps", advanced.gifFps == fps) { onChange(advanced.copy(gifFps = fps)) }
                }
            }
        }
        ToolId.PDF_COMPRESS -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Downsample embedded images", style = AdaptiveType.body, color = c.ink)
                    Text("Smaller file, slight photo compression", style = AdaptiveType.label, color = c.ink3)
                }
                AdaptiveSwitch(checked = advanced.pdfDownsample, onCheckedChange = { onChange(advanced.copy(pdfDownsample = it)) }, contentDesc = "Downsample embedded images")
            }
        }
        ToolId.PDF_SPLIT -> {
            OutlinedTextField(
                value = advanced.pageRange,
                onValueChange = { onChange(advanced.copy(pageRange = it)) },
                label = { Text("Pages (e.g. 1-3,5)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Split every page into its own PDF", style = AdaptiveType.body, color = c.ink)
                AdaptiveSwitch(checked = advanced.splitEveryPage, onCheckedChange = { onChange(advanced.copy(splitEveryPage = it)) }, contentDesc = "Split every page")
            }
        }
        ToolId.PDF_ROTATE -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(90, 180, 270).forEach { deg ->
                    OptionChip("+$deg\u00B0", advanced.rotateDegrees == deg || (advanced.rotateDegrees == 0 && deg == 90)) {
                        onChange(advanced.copy(rotateDegrees = deg))
                    }
                }
            }
        }
        ToolId.PDF_TO_IMAGES -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(96, 150, 220, 300).forEach { dpi ->
                    OptionChip("$dpi DPI", advanced.pdfDpi == dpi) { onChange(advanced.copy(pdfDpi = dpi)) }
                }
            }
        }
        ToolId.PDF_SECURITY -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionChip("Unlock PDF", !advanced.protectPdf) { onChange(advanced.copy(protectPdf = false)) }
                OptionChip("Lock (AES-128)", advanced.protectPdf) { onChange(advanced.copy(protectPdf = true)) }
            }
        }
        ToolId.TEXT_UTILITY -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("Format", "Minify", "Clean UTF-8", "To PDF").forEach { act ->
                    OptionChip(act, advanced.textAction == act) { onChange(advanced.copy(textAction = act)) }
                }
            }
        }
        ToolId.CHECKSUM_HASH -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("SHA-256", "SHA-1", "MD5").forEach { algo ->
                    OptionChip(algo, advanced.hashAlgorithm == algo) { onChange(advanced.copy(hashAlgorithm = algo)) }
                }
            }
        }
        else -> Unit
    }

    Text(
        "Original files are never overwritten or deleted without asking.",
        style = AdaptiveType.label,
        color = c.ok,
        modifier = Modifier.semantics { contentDescription = "Safety note: original files are preserved" }
    )
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    Box(
        modifier = Modifier
            .sizeIn(minHeight = 38.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.pill))
            .background(if (selected) c.accentSoft else c.surface2)
            .border(1.dp, if (selected) c.accent else c.hairline, RoundedCornerShape(AdaptiveRadius.pill))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = AdaptiveType.labelStrong, color = if (selected) c.accent else c.ink2, maxLines = 1)
    }
}
