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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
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
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.engine.SizeEstimator
import com.a2z.studio.engine.ToolCatalog
import com.a2z.studio.model.AdvancedOptions
import com.a2z.studio.model.FileCategory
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    onMoveFile: (Int, Int) -> Unit = { _, _ -> },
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
    var moreOptionsExpanded by remember { mutableStateOf(false) }
    var showSwitchToolSheet by remember { mutableStateOf(false) }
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

    val realThumb by produceState<android.graphics.Bitmap?>(null, lead?.uriString, lead?.category) {
        value = if (lead != null && lead.category == FileCategory.IMAGE) {
            withContext(Dispatchers.IO) {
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
        } else if (lead != null && lead.category == FileCategory.VIDEO) {
            withContext(Dispatchers.IO) {
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, android.net.Uri.parse(lead.uriString))
                    mmr.getFrameAtTime(0L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { frame ->
                        val maxSide = maxOf(frame.width, frame.height).coerceAtLeast(1)
                        if (maxSide > 240) {
                            val scale = 240f / maxSide
                            android.graphics.Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt().coerceAtLeast(1), (frame.height * scale).toInt().coerceAtLeast(1), true)
                        } else frame
                    }
                } catch (_: Exception) {
                    null
                } finally {
                    runCatching { mmr.release() }
                }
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

    val isLosslessFmt = selectedFormat in setOf(
        OutputFormat.PNG, OutputFormat.WEBP_LOSSLESS, OutputFormat.BMP,
        OutputFormat.TIFF, OutputFormat.ICO, OutputFormat.TGA, OutputFormat.PPM,
        OutputFormat.PGM, OutputFormat.PBM, OutputFormat.QOI, OutputFormat.SGI, OutputFormat.PCX,
        OutputFormat.FLAC, OutputFormat.ALAC, OutputFormat.WAV, OutputFormat.AIFF,
        OutputFormat.WV, OutputFormat.TTA, OutputFormat.AU, OutputFormat.W64, OutputFormat.GIF
    )
    // Show ONLY presets/controls that genuinely apply to this specific operation!
    val showPresets = when (selectedTool) {
        ToolId.IMAGE_COMPRESS, ToolId.VIDEO_COMPRESS, ToolId.AUDIO_COMPRESS,
        ToolId.PDF_COMPRESS, ToolId.IMAGES_TO_PDF -> true
        ToolId.IMAGE_CONVERT, ToolId.AUDIO_CONVERT, ToolId.VIDEO_EXTRACT_AUDIO -> !isLosslessFmt
        ToolId.VIDEO_CONVERT -> true
        else -> false
    }
    val supportsTargetSize = selectedTool in setOf(ToolId.IMAGE_COMPRESS, ToolId.VIDEO_COMPRESS, ToolId.AUDIO_COMPRESS) && !isLosslessFmt
    val showEstimateCard = selectedTool !in setOf(ToolId.CHECKSUM_HASH, ToolId.ARCHIVE_EXTRACT, ToolId.PDF_SECURITY, ToolId.PDF_ROTATE)
    val needsPassword = files.any { it.isPasswordProtected } || selectedTool == ToolId.PDF_SECURITY
    val hasCorrupt = files.any { it.isCorrupt }
    val showMoreOptions = selectedTool !in setOf(ToolId.CHECKSUM_HASH, ToolId.ARCHIVE_EXTRACT, ToolId.PDF_SECURITY)
    val showMetadataToggle = selectedTool.category in setOf(FileCategory.IMAGE, FileCategory.VIDEO, FileCategory.AUDIO, FileCategory.DOCUMENT) &&
        selectedTool !in setOf(ToolId.IMAGE_TRANSFORM, ToolId.TEXT_UTILITY, ToolId.PDF_SECURITY, ToolId.PDF_SPLIT, ToolId.PDF_ROTATE)

    // Safety fallback if user switches from Compress (TARGET_SIZE) to Convert where target size isn't used
    LaunchedEffect(supportsTargetSize) {
        if (!supportsTargetSize && selectedPreset == SmartPreset.TARGET_SIZE) {
            selectedPreset = SmartPreset.BALANCED
        }
    }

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
            // Focused Top Bar: plain-English operation name + clean Switch pill when multiple tools apply
            TopScreenBar(
                title = HumanLabels.forTool(selectedTool).title,
                onBack = onBack,
                trailing = if (files.isNotEmpty() && applicable.size > 1) {
                    {
                        Row(
                            modifier = Modifier
                                .sizeIn(minHeight = 38.dp)
                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                .background(c.accentSoft)
                                .clickable { showSwitchToolSheet = true }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Change", style = AdaptiveType.labelStrong, color = c.accent)
                            Icon(AdaptiveIcons.ChevronDown, "Switch operation", tint = c.accent, modifier = Modifier.size(14.dp))
                        }
                    }
                } else null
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
                if (isInspecting) {
                    item {
                        val skelAlpha = rememberSkeletonAlpha()
                        Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap)) {
                            AdaptiveTile(modifier = Modifier.fillMaxWidth(), cornerRadius = AdaptiveRadius.tileLg) {
                                Row(
                                    modifier = Modifier.padding(AdaptiveSpace.cardPad),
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
                            AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(AdaptiveSpace.cardPad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SkeletonBlock(modifier = Modifier.width(120.dp), height = 14.dp, alpha = skelAlpha)
                                    SkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 44.dp, alpha = skelAlpha)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap), modifier = Modifier.fillMaxWidth()) {
                                SkeletonBlock(modifier = Modifier.weight(1f), height = 76.dp, cornerRadius = AdaptiveRadius.tile, alpha = skelAlpha)
                                SkeletonBlock(modifier = Modifier.weight(1f), height = 76.dp, cornerRadius = AdaptiveRadius.tile, alpha = skelAlpha)
                            }
                        }
                    }
                } else if (files.isEmpty()) {
                    item {
                        val copy = HumanLabels.forTool(selectedTool)
                        StateCallout(
                            tone = CalloutTone.NEUTRAL,
                            icon = toolIcon(selectedTool),
                            title = "Choose files for ${copy.title}",
                            message = copy.subtitle,
                            primaryLabel = "Browse files",
                            onPrimary = onAddMoreFiles
                        )
                    }
                } else {
                    // 1. Selected File Card
                    item {
                        AdaptiveTile(modifier = Modifier.fillMaxWidth(), cornerRadius = AdaptiveRadius.tileLg) {
                            Column(modifier = Modifier.padding(AdaptiveSpace.cardPad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                                if (first.detectedExt.isNotBlank()) append(" \u00B7 ${first.detectedExt.uppercase(Locale.US)}")
                                                if (first.width > 0 && first.height > 0) append(" \u00B7 ${first.width}\u00D7${first.height}")
                                                if (first.durationMs > 0L) append(" \u00B7 ${Formatters.duration(first.durationMs)}")
                                                if (first.pageCount > 0) append(" \u00B7 ${first.pageCount} pages")
                                                if (first.archiveEntries > 0) append(" \u00B7 ${first.archiveEntries} entries")
                                            } else {
                                                append(" total")
                                            }
                                        }
                                        Text(detail, style = AdaptiveType.tabular, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                    if (selectedTool == ToolId.PDF_MERGE) {
                                        Text(
                                            "MERGE ORDER (${files.size} PDFS)",
                                            style = AdaptiveType.section,
                                            color = c.ink3
                                        )
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(AdaptiveRadius.control))
                                                .background(c.surface2)
                                                .border(1.dp, c.hairline, RoundedCornerShape(AdaptiveRadius.control))
                                        ) {
                                            files.forEachIndexed { idx, f ->
                                                if (idx > 0) HorizontalDivider(color = c.hairline)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        "${idx + 1}.",
                                                        style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                                                        color = c.accent
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(f.displayName, style = AdaptiveType.labelStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(HumanLabels.fileMetadataLine(f), style = AdaptiveType.tabular, color = c.ink3, maxLines = 1)
                                                    }
                                                    if (idx > 0) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .background(c.surface)
                                                                .clickable { onMoveFile(idx, idx - 1) }
                                                                .semantics { contentDescription = "Move ${f.displayName} up" },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(AdaptiveIcons.ChevronDown, null, tint = c.ink2, modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = 180f })
                                                        }
                                                    }
                                                    if (idx < files.lastIndex) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .background(c.surface)
                                                                .clickable { onMoveFile(idx, idx + 1) }
                                                                .semantics { contentDescription = "Move ${f.displayName} down" },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(AdaptiveIcons.ChevronDown, null, tint = c.ink2, modifier = Modifier.size(15.dp))
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .clickable { onRemoveFile(f.uriString) }
                                                            .semantics { contentDescription = "Remove ${f.displayName}" },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(AdaptiveIcons.Close, null, tint = c.ink3, modifier = Modifier.size(15.dp))
                                                    }
                                                }
                                            }
                                        }
                                    } else {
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
                    }

                    // Warnings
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

                    // 2. Live Estimate Card (only for operations where output size changes meaningfully)
                    if (!hasCorrupt && showEstimateCard) {
                        item {
                            AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(AdaptiveSpace.cardPad),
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
                    }

                    // 3. Dedicated Operation-Specific Settings (shown directly — zero hunting!)
                    val hasDedicatedPanel = selectedTool in setOf(
                        ToolId.IMAGE_RESIZE, ToolId.IMAGE_TRANSFORM,
                        ToolId.VIDEO_TRIM, ToolId.VIDEO_TO_GIF, ToolId.VIDEO_FRAME_GRAB,
                        ToolId.AUDIO_TRIM,
                        ToolId.PDF_COMPRESS, ToolId.PDF_SPLIT, ToolId.PDF_ROTATE, ToolId.PDF_TO_IMAGES,
                        ToolId.PDF_SECURITY, ToolId.TEXT_UTILITY, ToolId.ARCHIVE_EXTRACT, ToolId.CHECKSUM_HASH
                    )
                    if (hasDedicatedPanel) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.headerToBody)) {
                                Text("OPERATION SETTINGS", style = AdaptiveType.section, color = c.ink3)
                                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(AdaptiveSpace.cardPad),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        DedicatedOperationControls(
                                            tool = selectedTool,
                                            leadFile = lead,
                                            advanced = advanced,
                                            onChange = { advanced = it }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Password Prompt (in-memory only, never persisted)
                    if (needsPassword) {
                        item {
                            AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(AdaptiveSpace.cardPad), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

                    // 5. Output Format Picker (clean FlowRow grid + quick filter when > 6 formats!)
                    if (formats.size > 1) {
                        item {
                            val fmtQueryState = rememberTextFieldState()
                            val fmtQuery = fmtQueryState.text.toString().trim().lowercase(Locale.US)
                            val visibleFormats = remember(formats, fmtQuery) {
                                if (fmtQuery.isEmpty()) formats
                                else formats.filter {
                                    it.simpleLabel.lowercase(Locale.US).contains(fmtQuery) ||
                                        it.label.lowercase(Locale.US).contains(fmtQuery) ||
                                        it.ext.lowercase(Locale.US).contains(fmtQuery)
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.headerToBody)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        when (selectedTool) {
                                            ToolId.IMAGE_CONVERT -> "PHOTO FORMAT (${formats.size})"
                                            ToolId.VIDEO_CONVERT -> "VIDEO FORMAT (${formats.size})"
                                            ToolId.AUDIO_CONVERT, ToolId.VIDEO_EXTRACT_AUDIO -> "AUDIO FORMAT (${formats.size})"
                                            ToolId.ARCHIVE_CREATE -> "ARCHIVE FORMAT (${formats.size})"
                                            ToolId.TEXT_UTILITY -> "OUTPUT FORMAT (${formats.size})"
                                            else -> "OUTPUT FORMAT"
                                        },
                                        style = AdaptiveType.section,
                                        color = c.ink3
                                    )
                                    if (lead != null && lead.detectedExt.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                .background(c.surface2)
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                "${lead.detectedExt.uppercase(Locale.US)} \u2192 ${selectedFormat.simpleLabel}",
                                                style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.ink2,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                if (formats.size > 8) {
                                    val filterHint = when (selectedTool) {
                                        ToolId.IMAGE_CONVERT -> "Filter ${formats.size} photo formats (e.g. avif, qoi, tiff)\u2026"
                                        ToolId.VIDEO_CONVERT -> "Filter ${formats.size} video formats (e.g. mov, mkv, webm)\u2026"
                                        ToolId.AUDIO_CONVERT, ToolId.VIDEO_EXTRACT_AUDIO -> "Filter ${formats.size} audio formats (e.g. alac, opus, flac)\u2026"
                                        ToolId.ARCHIVE_CREATE -> "Filter ${formats.size} archive formats (e.g. 7z, tar.bz2, zip)\u2026"
                                        else -> "Filter ${formats.size} formats\u2026"
                                    }
                                    com.a2z.studio.ui.components.ExpandingSearchBar(
                                        state = fmtQueryState,
                                        placeholder = filterHint
                                    )
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    visibleFormats.forEach { fmt ->
                                        val on = fmt == selectedFormat
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minHeight = 40.dp)
                                                .clip(RoundedCornerShape(AdaptiveRadius.chip))
                                                .background(if (on) c.accentSoft else c.surface)
                                                .border(if (on) 1.5.dp else 1.dp, if (on) c.accent else c.hairline, RoundedCornerShape(AdaptiveRadius.chip))
                                                .clickable { selectedFormat = fmt }
                                                .padding(horizontal = 13.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                if (showTech) fmt.label else fmt.simpleLabel,
                                                style = AdaptiveType.labelStrong,
                                                color = if (on) c.accent else c.ink,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Smart Presets (+ KB Target Size Slider only for compression tools!)
                    if (showPresets) {
                        item {
                            Column(
                                modifier = Modifier.animateContentSize(AdaptiveMotion.adaptiveSpring(reduced)),
                                verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.headerToBody)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (supportsTargetSize) "QUALITY & SIZE" else "QUALITY PRESET", style = AdaptiveType.section, color = c.ink3)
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
                                if (supportsTargetSize) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap), modifier = Modifier.fillMaxWidth()) {
                                        PresetTile(SmartPreset.SMALLEST, selectedPreset == SmartPreset.SMALLEST, Modifier.weight(1f)) {
                                            selectedPreset = SmartPreset.SMALLEST
                                        }
                                        PresetTile(SmartPreset.BALANCED, selectedPreset == SmartPreset.BALANCED, Modifier.weight(1f)) {
                                            selectedPreset = SmartPreset.BALANCED
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap), modifier = Modifier.fillMaxWidth()) {
                                        PresetTile(SmartPreset.BEST_QUALITY, selectedPreset == SmartPreset.BEST_QUALITY, Modifier.weight(1f)) {
                                            selectedPreset = SmartPreset.BEST_QUALITY
                                        }
                                        PresetTile(SmartPreset.TARGET_SIZE, selectedPreset == SmartPreset.TARGET_SIZE, Modifier.weight(1f)) {
                                            selectedPreset = SmartPreset.TARGET_SIZE
                                        }
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        listOf(SmartPreset.SMALLEST, SmartPreset.BALANCED, SmartPreset.BEST_QUALITY).forEach { pr ->
                                            val on = selectedPreset == pr
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .sizeIn(minHeight = 46.dp)
                                                    .clip(RoundedCornerShape(AdaptiveRadius.control))
                                                    .background(if (on) c.accentSoft else c.surface)
                                                    .border(if (on) 1.5.dp else 1.dp, if (on) c.accent else c.hairline, RoundedCornerShape(AdaptiveRadius.control))
                                                    .clickable { selectedPreset = pr }
                                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(HumanLabels.presetLabel(pr), style = AdaptiveType.labelStrong, color = if (on) c.accent else c.ink, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                AnimatedVisibility(
                                    visible = supportsTargetSize && selectedPreset == SmartPreset.TARGET_SIZE,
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
                                            modifier = Modifier.padding(AdaptiveSpace.cardPad),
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
                                                    Text(String.format(Locale.US, "%,d KB", minKb.toLong()), style = AdaptiveType.tabular, color = c.ink3)
                                                    Text("${String.format(Locale.US, "%,d KB", maxKb.toLong())} (original)", style = AdaptiveType.tabular, color = c.ink3)
                                                }
                                            }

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

                                            if (selectedTool.category in setOf(FileCategory.IMAGE, FileCategory.VIDEO)) {
                                                FlowRow(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    val sizeOptions = if (selectedTool.category == FileCategory.IMAGE) {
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
                    }

                    // 7. Compact "More options" (strictly naming & privacy only — zero unrelated controls!)
                    if (showMoreOptions) {
                        item {
                            AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = AdaptiveSpace.minTouch)
                                        .clickable { moreOptionsExpanded = !moreOptionsExpanded }
                                        .padding(horizontal = AdaptiveSpace.cardPad, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(AdaptiveIcons.Sliders, null, tint = c.ink2, modifier = Modifier.size(17.dp))
                                        Text("More options", style = AdaptiveType.bodyStrong, color = c.ink2)
                                    }
                                    val chevronAngle by animateFloatAsState(
                                        targetValue = if (moreOptionsExpanded) 180f else 0f,
                                        animationSpec = AdaptiveMotion.adaptiveSpring(reduced),
                                        label = "moreChevron"
                                    )
                                    Icon(
                                        AdaptiveIcons.ChevronDown,
                                        if (moreOptionsExpanded) "Collapse more options" else "Expand more options",
                                        tint = c.ink3,
                                        modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronAngle }
                                    )
                                }
                                AnimatedVisibility(
                                    visible = moreOptionsExpanded,
                                    enter = expandVertically(AdaptiveMotion.adaptiveSpring(reduced)),
                                    exit = shrinkVertically(AdaptiveMotion.adaptiveSpring(reduced))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = AdaptiveSpace.cardPad, end = AdaptiveSpace.cardPad, bottom = AdaptiveSpace.cardPad),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        HorizontalDivider(color = c.hairline)
                                        if (selectedTool in setOf(ToolId.AUDIO_COMPRESS, ToolId.AUDIO_CONVERT, ToolId.VIDEO_EXTRACT_AUDIO) && !isLosslessFmt) {
                                            Text("Audio bitrate", style = AdaptiveType.bodyStrong, color = c.ink)
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                listOf(null to "Auto", 64 to "64 kbps", 96 to "96 kbps", 128 to "128 kbps", 192 to "192 kbps", 320 to "320 kbps").forEach { (kbps, lbl) ->
                                                    OptionChip(lbl, advanced.audioBitrateKbps == kbps) {
                                                        advanced = advanced.copy(audioBitrateKbps = kbps)
                                                    }
                                                }
                                            }
                                        }
                                        if (showMetadataToggle) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                    Text("Remove location & details", style = AdaptiveType.bodyStrong, color = c.ink)
                                                    Text("Keep private info out of saved copies", style = AdaptiveType.label, color = c.ink3)
                                                }
                                                AdaptiveSwitch(
                                                    checked = advanced.stripMetadata,
                                                    onCheckedChange = { advanced = advanced.copy(stripMetadata = it) },
                                                    contentDesc = "Remove location and details"
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = advanced.renamePrefix,
                                            onValueChange = { advanced = advanced.copy(renamePrefix = it) },
                                            label = { Text("Output name prefix (optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "Original files are never overwritten or deleted without asking.",
                                            style = AdaptiveType.label,
                                            color = c.ok
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FrostedBottomActionSheet(modifier = Modifier.align(Alignment.BottomCenter)) {
            MorphingActionButton(
                state = ctaState,
                idleText = when {
                    files.isEmpty() -> "Choose files to start"
                    showEstimateCard -> "Start \u00B7 Est. ${Formatters.bytes(estimate.estimatedBytes)}"
                    else -> "Start ${HumanLabels.forTool(selectedTool).title}"
                },
                runningText = if ((activeJob?.progress ?: 0f) <= 0.03f) {
                    activeJob?.statusMessage ?: "Working\u2026"
                } else {
                    "${activeJob?.statusMessage ?: "Working"} \u00B7 ${((activeJob?.progress ?: 0f) * 100).toInt()}%"
                },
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

    if (showSwitchToolSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSwitchToolSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = c.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = AdaptiveSpace.screenH)
                    .padding(bottom = AdaptiveSpace.lg),
                verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap)
            ) {
                Text("Switch operation", style = AdaptiveType.titleLg, color = c.ink)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AdaptiveRadius.tile))
                        .background(c.surface2)
                ) {
                    applicable.forEachIndexed { idx, t ->
                        val active = t == selectedTool
                        if (idx > 0) HorizontalDivider(color = c.hairline, modifier = Modifier.padding(start = 60.dp, end = 14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedTool = t
                                    showSwitchToolSheet = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryIconBadge(t.category, toolIcon(t), size = 34.dp, iconSize = 17.dp, cornerRadius = 10.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                val tCopy = HumanLabels.forTool(t)
                                Text(tCopy.title, style = AdaptiveType.bodyStrong, color = c.ink)
                                Text(tCopy.subtitle, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (active) Icon(AdaptiveIcons.Check, "Active", tint = c.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DedicatedOperationControls(
    tool: ToolId,
    leadFile: InputFileInfo?,
    advanced: AdvancedOptions,
    onChange: (AdvancedOptions) -> Unit
) {
    val c = AdaptiveTheme.colors
    val durationMs = leadFile?.durationMs ?: 0L
    when (tool) {
        ToolId.IMAGE_RESIZE -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Max dimension", style = AdaptiveType.bodyStrong, color = c.ink)
                if (advanced.maxWidthOrEdge != null || advanced.cropRatio != "Original") {
                    Text(
                        "Reset",
                        style = AdaptiveType.labelStrong,
                        color = c.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onChange(advanced.copy(maxWidthOrEdge = null, cropRatio = "Original")) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Auto (1920 px)", 640 to "640 px", 1080 to "1080 px", 1440 to "1440 px", 1920 to "1920 px", 2560 to "2560 px").forEach { (px, lbl) ->
                    OptionChip(lbl, advanced.maxWidthOrEdge == px) { onChange(advanced.copy(maxWidthOrEdge = px)) }
                }
            }
            Text("Aspect crop", style = AdaptiveType.bodyStrong, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Original", "1:1", "4:5", "16:9").forEach { ratio ->
                    OptionChip(ratio, advanced.cropRatio == ratio) { onChange(advanced.copy(cropRatio = ratio)) }
                }
            }
        }
        ToolId.IMAGE_TRANSFORM -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Rotate", style = AdaptiveType.bodyStrong, color = c.ink)
                if (advanced.rotateDegrees != 0 || advanced.flipHorizontal) {
                    Text(
                        "Reset",
                        style = AdaptiveType.labelStrong,
                        color = c.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onChange(advanced.copy(rotateDegrees = 0, flipHorizontal = false)) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 90, 180, 270).forEach { deg ->
                    OptionChip("$deg\u00B0", advanced.rotateDegrees == deg) { onChange(advanced.copy(rotateDegrees = deg)) }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Flip horizontally", style = AdaptiveType.bodyStrong, color = c.ink)
                AdaptiveSwitch(checked = advanced.flipHorizontal, onCheckedChange = { onChange(advanced.copy(flipHorizontal = it)) }, contentDesc = "Flip horizontally")
            }
            HorizontalDivider(color = c.hairline)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Remove location & photo info", style = AdaptiveType.bodyStrong, color = c.ink)
                    Text("Strips GPS & camera metadata", style = AdaptiveType.label, color = c.ink3)
                }
                AdaptiveSwitch(checked = advanced.stripMetadata, onCheckedChange = { onChange(advanced.copy(stripMetadata = it)) }, contentDesc = "Remove location and photo info")
            }
        }
        ToolId.VIDEO_TRIM -> {
            if (durationMs > 1000L) {
                TrimRangeControls(durationMs = durationMs, advanced = advanced, onChange = onChange)
                HorizontalDivider(color = c.hairline)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Remove sound (mute)", style = AdaptiveType.bodyStrong, color = c.ink)
                AdaptiveSwitch(checked = advanced.muteAudio, onCheckedChange = { onChange(advanced.copy(muteAudio = it)) }, contentDesc = "Remove sound from video")
            }
            Text("Resolution & frame rate", style = AdaptiveType.bodyStrong, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Auto Res", 720 to "720p", 1080 to "1080p", 2160 to "4K").forEach { (px, lbl) ->
                    OptionChip(lbl, advanced.maxWidthOrEdge == px) { onChange(advanced.copy(maxWidthOrEdge = px)) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Auto FPS", 24 to "24 fps", 30 to "30 fps", 60 to "60 fps").forEach { (fps, lbl) ->
                    OptionChip(lbl, advanced.videoFps == fps) { onChange(advanced.copy(videoFps = fps)) }
                }
            }
        }
        ToolId.AUDIO_TRIM -> {
            if (durationMs > 1000L) {
                TrimRangeControls(durationMs = durationMs, advanced = advanced, onChange = onChange)
            } else {
                Text("Choose a longer audio clip to trim start and end points.", style = AdaptiveType.label, color = c.ink3)
            }
        }
        ToolId.VIDEO_FRAME_GRAB -> {
            if (durationMs > 1000L) {
                val maxSec = (durationMs / 1000f).coerceAtLeast(1f)
                val curSec = (advanced.frameGrabMs / 1000f).coerceIn(0f, maxSec)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Frame position", style = AdaptiveType.bodyStrong, color = c.ink)
                    Text(Formatters.duration(advanced.frameGrabMs.coerceIn(0L, durationMs)), style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
                }
                Slider(
                    value = curSec,
                    onValueChange = { s -> onChange(advanced.copy(frameGrabMs = (s * 1000f).toLong().coerceIn(0L, durationMs))) },
                    valueRange = 0f..maxSec,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface3),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Select video timestamp to capture" }
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("00:00", style = AdaptiveType.tabular, color = c.ink3)
                    Text(Formatters.duration(durationMs), style = AdaptiveType.tabular, color = c.ink3)
                }
            } else {
                Text("Captures the opening frame of this clip.", style = AdaptiveType.label, color = c.ink3)
            }
        }
        ToolId.VIDEO_TO_GIF -> {
            if (durationMs > 1000L) {
                TrimRangeControls(durationMs = durationMs, advanced = advanced, onChange = onChange)
                HorizontalDivider(color = c.hairline)
            }
            Text("GIF width", style = AdaptiveType.bodyStrong, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(320, 480, 640).forEach { w ->
                    OptionChip("${w}px", advanced.gifWidth == w) { onChange(advanced.copy(gifWidth = w)) }
                }
            }
            Text("Frame rate", style = AdaptiveType.bodyStrong, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 12, 15, 20).forEach { fps ->
                    OptionChip("$fps fps", advanced.gifFps == fps) { onChange(advanced.copy(gifFps = fps)) }
                }
            }
        }
        ToolId.PDF_COMPRESS -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Shrink photos inside PDF", style = AdaptiveType.bodyStrong, color = c.ink)
                    Text("Smaller file while keeping text sharp", style = AdaptiveType.label, color = c.ink3)
                }
                AdaptiveSwitch(checked = advanced.pdfDownsample, onCheckedChange = { onChange(advanced.copy(pdfDownsample = it)) }, contentDesc = "Shrink photos inside PDF")
            }
        }
        ToolId.PDF_SPLIT -> {
            val totalPages = leadFile?.pageCount ?: 0
            OutlinedTextField(
                value = advanced.pageRange,
                onValueChange = { onChange(advanced.copy(pageRange = it)) },
                label = { Text("Pages (e.g. 1-3,5)") },
                supportingText = if (totalPages > 0) {
                    { Text("1\u2013$totalPages pages available", style = AdaptiveType.tabular, color = c.ink3) }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (totalPages > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptionChip("All pages", advanced.pageRange == "1-$totalPages") {
                        onChange(advanced.copy(pageRange = "1-$totalPages", splitEveryPage = false))
                    }
                    OptionChip("Clear", advanced.pageRange.isEmpty()) {
                        onChange(advanced.copy(pageRange = ""))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Save every page as its own PDF", style = AdaptiveType.bodyStrong, color = c.ink)
                AdaptiveSwitch(checked = advanced.splitEveryPage, onCheckedChange = { onChange(advanced.copy(splitEveryPage = it)) }, contentDesc = "Split every page")
            }
        }
        ToolId.PDF_ROTATE -> {
            Text("Rotation angle", style = AdaptiveType.bodyStrong, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(90, 180, 270).forEach { deg ->
                    OptionChip("+$deg\u00B0", advanced.rotateDegrees == deg || (advanced.rotateDegrees == 0 && deg == 90)) {
                        onChange(advanced.copy(rotateDegrees = deg))
                    }
                }
            }
        }
        ToolId.PDF_TO_IMAGES -> {
            Text("Image sharpness", style = AdaptiveType.bodyStrong, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(96 to "Standard (96 DPI)", 150 to "Balanced (150 DPI)", 220 to "Sharp (220 DPI)", 300 to "Print (300 DPI)").forEach { (dpi, lbl) ->
                    OptionChip(lbl, advanced.pdfDpi == dpi) { onChange(advanced.copy(pdfDpi = dpi)) }
                }
            }
        }
        ToolId.PDF_SECURITY -> {
            Text("Action", style = AdaptiveType.bodyStrong, color = c.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionChip("Unlock PDF", !advanced.protectPdf) { onChange(advanced.copy(protectPdf = false)) }
                OptionChip("Lock with password", advanced.protectPdf) { onChange(advanced.copy(protectPdf = true)) }
            }
        }
        ToolId.TEXT_UTILITY -> {
            Text("What to do with text", style = AdaptiveType.bodyStrong, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Format", "Minify", "Clean UTF-8", "To PDF").forEach { act ->
                    OptionChip(act, advanced.textAction == act) { onChange(advanced.copy(textAction = act)) }
                }
            }
        }
        ToolId.CHECKSUM_HASH -> {
            Text("Verification type", style = AdaptiveType.bodyStrong, color = c.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("SHA-256", "SHA-1", "MD5").forEach { algo ->
                    OptionChip(algo, advanced.hashAlgorithm == algo) { onChange(advanced.copy(hashAlgorithm = algo)) }
                }
            }
        }
        ToolId.ARCHIVE_EXTRACT -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(AdaptiveIcons.Shield, null, tint = c.ok, modifier = Modifier.size(18.dp))
                Text(
                    "Safely unpacks archives while blocking unsafe paths and oversized zip bombs.",
                    style = AdaptiveType.body,
                    color = c.ink2
                )
            }
        }
        else -> Unit
    }
}

@Composable
private fun TrimRangeControls(
    durationMs: Long,
    advanced: AdvancedOptions,
    onChange: (AdvancedOptions) -> Unit
) {
    val c = AdaptiveTheme.colors
    val maxSec = (durationMs / 1000f).coerceAtLeast(1f)
    val startMs = advanced.trimStartMs.coerceIn(0L, durationMs - 500L)
    val endMs = if (advanced.trimEndMs > startMs) advanced.trimEndMs.coerceIn(startMs + 500L, durationMs) else durationMs
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Keep clip range", style = AdaptiveType.bodyStrong, color = c.ink)
        if (startMs > 0L || endMs < durationMs) {
            Text(
                "Reset",
                style = AdaptiveType.labelStrong,
                color = c.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onChange(advanced.copy(trimStartMs = 0L, trimEndMs = 0L)) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
    RangeSlider(
        value = (startMs / 1000f)..(endMs / 1000f),
        onValueChange = { range ->
            val s = (range.start * 1000f).toLong().coerceIn(0L, durationMs - 500L)
            val e = (range.endInclusive * 1000f).toLong().coerceIn(s + 500L, durationMs)
            onChange(advanced.copy(trimStartMs = s, trimEndMs = e))
        },
        valueRange = 0f..maxSec,
        colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface3),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Trim start and end range" }
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Start: ${Formatters.duration(startMs)}", style = AdaptiveType.tabular, color = c.ink2)
        Text("Length: ${Formatters.duration(endMs - startMs)}", style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
        Text("End: ${Formatters.duration(endMs)}", style = AdaptiveType.tabular, color = c.ink2)
    }
}

@Composable
private fun PresetTile(preset: SmartPreset, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    val label = HumanLabels.presetLabel(preset)
    val sub = HumanLabels.presetSubtitle(preset)
    AdaptiveTile(
        modifier = modifier.sizeIn(minHeight = 76.dp),
        cornerRadius = AdaptiveRadius.tile,
        backgroundColor = if (selected) c.accentSoft else c.surface,
        borderColor = if (selected) c.accent else c.hairline,
        onClick = onClick,
        contentDesc = "$label, $sub"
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
                Text(label, style = AdaptiveType.title, color = c.ink, maxLines = 1, modifier = Modifier.weight(1f))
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
            Text(sub, style = AdaptiveType.label, color = c.ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    Box(
        modifier = Modifier
            .sizeIn(minHeight = 40.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.pill))
            .background(if (selected) c.accentSoft else c.surface2)
            .border(1.dp, if (selected) c.accent else c.hairline, RoundedCornerShape(AdaptiveRadius.pill))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = AdaptiveType.labelStrong, color = if (selected) c.accent else c.ink2, maxLines = 1)
    }
}
