package com.a2z.studio.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.CapabilityRegistry
import com.a2z.studio.engine.Formatters
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.pressScale
import com.a2z.studio.ui.components.toolIcon

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    pinnedTools: List<ToolId>,
    recentJobs: List<JobRecord>,
    onPickFiles: () -> Unit,
    onPickGallery: () -> Unit,
    onOpenSearchTools: () -> Unit,
    onOpenTool: (ToolId) -> Unit,
    onOpenResult: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSetPinnedSlot: (Int, ToolId) -> Unit,
    onSwapPinnedSlots: (Int, Int) -> Unit,
    onResetPinnedTools: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val showTech = AdaptiveTheme.showTechnicalDetails
    var showPinEditor by remember { mutableStateOf(false) }
    var pickingSlotIndex by remember { mutableIntStateOf(-1) }
    // Avoid loading FFmpeg native libs on Home startup unless user enables technical details.
    val caps by androidx.compose.runtime.produceState<com.a2z.studio.model.CodecCapabilities?>(null, showTech) {
        if (showTech) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                CapabilityRegistry.inspect()
            }
        }
    }
    val finished = androidx.compose.runtime.remember(recentJobs) {
        recentJobs.filter {
            it.status == JobStatus.COMPLETED || it.status == JobStatus.PARTIAL_FAILURE || it.status == JobStatus.OUTPUT_LARGER
        }
    }
    val totalSaved = androidx.compose.runtime.remember(finished) {
        finished
            .filter { it.toolId != ToolId.ARCHIVE_EXTRACT && it.toolId != ToolId.CHECKSUM_HASH && it.toolId != ToolId.ARCHIVE_CREATE }
            .sumOf { (it.totalInputBytes - it.totalOutputBytes).coerceAtLeast(0L) }
    }
    val pins = pinnedTools.ifEmpty {
        listOf(ToolId.VIDEO_COMPRESS, ToolId.IMAGE_CONVERT, ToolId.PDF_MERGE, ToolId.VIDEO_EXTRACT_AUDIO, ToolId.ARCHIVE_CREATE)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = AdaptiveSpace.screenH,
            end = AdaptiveSpace.screenH,
            top = AdaptiveSpace.topPad,
            bottom = AdaptiveSpace.dockBottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.sectionGap)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AdaptiveIcons.BrandMark, null, tint = c.accentInk, modifier = Modifier.size(16.dp))
                        }
                        Text("A2Z Studio", style = AdaptiveType.display, color = c.ink, maxLines = 1)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (showTech && caps?.ffmpegAvailable == true) "HW Media3 + FFmpeg LGPL · On-device" else "Private, on-device file tools",
                        style = AdaptiveType.label,
                        color = c.ink3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(AdaptiveSpace.minTouch)
                        .clip(CircleShape)
                        .background(c.surface)
                        .clickable(onClick = onOpenSettings)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open Settings"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(AdaptiveIcons.Settings, null, tint = c.ink2, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Search Bar trigger (opens searchable All Tools)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = AdaptiveSpace.minTouch)
                    .clip(RoundedCornerShape(AdaptiveRadius.control))
                    .background(c.surface2)
                    .clickable(onClick = onOpenSearchTools)
                    .padding(horizontal = AdaptiveSpace.lg)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Search tools or formats"
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(AdaptiveIcons.Search, null, tint = c.ink3, modifier = Modifier.size(18.dp))
                Text("Search tools or formats\u2026", style = AdaptiveType.body, color = c.ink3)
            }
        }

        // Hero Primary File-First CTA Tile
        item {
            val heroInteraction = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(heroInteraction, 0.98f)
                    .clip(RoundedCornerShape(AdaptiveRadius.hero))
                    .background(c.accent)
                    .clickable(
                        interactionSource = heroInteraction,
                        indication = androidx.compose.material3.ripple(bounded = true),
                        onClick = onPickFiles
                    )
                    .padding(AdaptiveSpace.lg)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Add files to auto-detect type and convert or compress"
                    },
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "Auto-detect any file",
                            style = AdaptiveType.label,
                            color = c.accentInk.copy(alpha = 0.85f)
                        )
                        Text(
                            "Add files",
                            style = AdaptiveType.display,
                            color = c.accentInk
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (c.isDark) c.accentInk.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AdaptiveIcons.Plus, null, tint = c.accentInk, modifier = Modifier.size(22.dp))
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.sm)
                ) {
                    HeroQuickPill("Gallery", AdaptiveIcons.Image, c.accentInk, onPickGallery)
                    HeroQuickPill("Files", AdaptiveIcons.Folder, c.accentInk, onPickFiles)
                    HeroQuickPill("Batch", AdaptiveIcons.Grid, c.accentInk, onPickFiles)
                }
            }
        }

        // Exact 8dp-Grid Modular Pinned Tools (12dp gutter everywhere: 76 + 12 + 76 = 164dp exact!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PINNED TOOLS", style = AdaptiveType.section, color = c.ink3)
                    Text(
                        text = "Edit",
                        style = AdaptiveType.labelStrong,
                        color = c.accent,
                        modifier = Modifier
                            .sizeIn(minWidth = AdaptiveSpace.minTouch, minHeight = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { pickingSlotIndex = -1; showPinEditor = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                val lead = pins.getOrNull(0) ?: ToolId.VIDEO_COMPRESS
                val sideTop = pins.getOrNull(1) ?: ToolId.IMAGE_CONVERT
                val sideBottom = pins.getOrNull(2) ?: ToolId.PDF_MERGE
                val bottomLeft = pins.getOrNull(3) ?: ToolId.VIDEO_EXTRACT_AUDIO
                val bottomRight = pins.getOrNull(4) ?: ToolId.ARCHIVE_CREATE

                val largeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.25f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
                ) {
                    // Featured 2-row Hero Tile (exact height 164dp = 76 + 12 + 76 at default scale; expands at large font scale)
                    AdaptiveTile(
                        modifier = Modifier
                            .weight(1.1f)
                            .then(if (largeFont) Modifier.sizeIn(minHeight = 164.dp) else Modifier.height(164.dp))
                            .combinedClickable(
                                onClick = { onOpenTool(lead) },
                                onLongClick = { pickingSlotIndex = 0; showPinEditor = true }
                            ),
                        cornerRadius = AdaptiveRadius.tile,
                        contentDesc = "${lead.title}, ${lead.description}"
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(AdaptiveSpace.lg),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIconBadge(lead.category, toolIcon(lead), size = 40.dp, iconSize = 20.dp, cornerRadius = 12.dp)
                                if (showTech && lead.category.name == "VIDEO" && caps?.hasHwH264 == true) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                            .background(c.surface2)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text("HW", style = AdaptiveType.labelStrong, color = c.ink2)
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    lead.title,
                                    style = AdaptiveType.titleLg,
                                    color = c.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val leadSub = when (lead) {
                                    ToolId.VIDEO_COMPRESS, ToolId.IMAGE_COMPRESS, ToolId.AUDIO_COMPRESS, ToolId.PDF_COMPRESS -> "Balanced · Auto"
                                    ToolId.IMAGE_CONVERT -> "${com.a2z.studio.engine.ToolCatalog.formatsFor(ToolId.IMAGE_CONVERT).size} photo formats"
                                    ToolId.VIDEO_TO_GIF -> "Smooth GIF"
                                    ToolId.VIDEO_EXTRACT_AUDIO -> "MP3 · M4A · More"
                                    ToolId.ARCHIVE_CREATE -> "Zip · TAR · More"
                                    else -> lead.category.label
                                }
                                Text(
                                    leadSub,
                                    style = AdaptiveType.label,
                                    color = c.ink3,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Two stacked tiles (exact 76dp each + 12dp gap = 164dp at default scale)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
                    ) {
                        val sideMod = if (largeFont) Modifier.sizeIn(minHeight = 76.dp) else Modifier.height(76.dp)
                        CompactPinnedTile(sideTop, sideMod, onEditSlot = { pickingSlotIndex = 1; showPinEditor = true }) { onOpenTool(sideTop) }
                        CompactPinnedTile(sideBottom, sideMod, onEditSlot = { pickingSlotIndex = 2; showPinEditor = true }) { onOpenTool(sideBottom) }
                    }
                }

                // Bottom paired tiles (exact 76dp each, 12dp gap at default scale)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
                ) {
                    val botMod = if (largeFont) Modifier.weight(1f).sizeIn(minHeight = 76.dp) else Modifier.weight(1f).height(76.dp)
                    InlinePinnedTile(bottomLeft, botMod, onEditSlot = { pickingSlotIndex = 3; showPinEditor = true }) { onOpenTool(bottomLeft) }
                    InlinePinnedTile(bottomRight, botMod, onEditSlot = { pickingSlotIndex = 4; showPinEditor = true }) { onOpenTool(bottomRight) }
                }
            }
        }

        // Recent Results Ledger
        item {
            Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.headerToBody)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("RECENT RESULTS", style = AdaptiveType.section, color = c.ink3)
                    if (totalSaved > 0L) {
                        Text(
                            text = "${Formatters.bytes(totalSaved)} saved",
                            style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ok
                        )
                    }
                }

                if (finished.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(c.surface2),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AdaptiveIcons.Folder, null, tint = c.ink3, modifier = Modifier.size(22.dp))
                        }
                        Text("Your converted files appear here", style = AdaptiveType.title, color = c.ink)
                        Text(
                            "Tap Add files or share directly from any app to start.",
                            style = AdaptiveType.label,
                            color = c.ink3
                        )
                    }
                } else {
                    AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                        finished.take(4).forEachIndexed { idx, job ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = c.hairline,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 68.dp)
                                    .clickable { onOpenResult(job.id) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .semantics {
                                        contentDescription = "Open result for ${job.title}"
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(job.category, toolIcon(job.toolId), size = 40.dp, iconSize = 18.dp, cornerRadius = 12.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(job.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val meta = if (job.totalInputBytes > 0L && job.totalOutputBytes > 0L) {
                                        "${Formatters.bytes(job.totalInputBytes)} \u2192 ${Formatters.bytes(job.totalOutputBytes)}"
                                    } else job.statusMessage
                                    Text(meta, style = AdaptiveType.tabular, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                val isLarger = job.status == JobStatus.OUTPUT_LARGER
                                val badgeBg = when {
                                    job.status == JobStatus.PARTIAL_FAILURE -> c.warnBg
                                    isLarger -> c.warnBg
                                    else -> c.okBg
                                }
                                val badgeInk = when {
                                    job.status == JobStatus.PARTIAL_FAILURE -> c.warn
                                    isLarger -> c.warn
                                    else -> c.ok
                                }
                                val badgeLabel = when {
                                    job.status == JobStatus.PARTIAL_FAILURE -> "${job.outputs.size} ok"
                                    job.toolId == ToolId.ARCHIVE_EXTRACT -> "Extracted"
                                    job.toolId == ToolId.CHECKSUM_HASH -> "Hashed"
                                    job.toolId == ToolId.PDF_TO_IMAGES -> "${job.outputs.size} img"
                                    job.totalInputBytes > 0L && job.totalOutputBytes > 0L -> Formatters.deltaBadge(job.totalInputBytes, job.totalOutputBytes)
                                    else -> "Done"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                        .background(badgeBg)
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(badgeLabel, style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold), color = badgeInk)
                                }
                                Icon(AdaptiveIcons.ChevronRight, null, tint = c.ink3, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinEditor) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val slotLabels = listOf("Featured tile (slot 1)", "Side top (slot 2)", "Side bottom (slot 3)", "Bottom left (slot 4)", "Bottom right (slot 5)")
        ModalBottomSheet(
            onDismissRequest = { showPinEditor = false; pickingSlotIndex = -1 },
            sheetState = sheetState,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (pickingSlotIndex in 0..4) "Choose tool for slot ${pickingSlotIndex + 1}" else "Edit quick tiles",
                            style = AdaptiveType.titleLg,
                            color = c.ink
                        )
                        Text(
                            if (pickingSlotIndex in 0..4) slotLabels[pickingSlotIndex] else "Tap any tile to replace it, or reorder",
                            style = AdaptiveType.label,
                            color = c.ink3
                        )
                    }
                    Text(
                        if (pickingSlotIndex in 0..4) "Back" else "Reset",
                        style = AdaptiveType.labelStrong,
                        color = c.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (pickingSlotIndex in 0..4) pickingSlotIndex = -1
                                else onResetPinnedTools()
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                if (pickingSlotIndex !in 0..4) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AdaptiveRadius.tile))
                            .background(c.surface2)
                    ) {
                        slotLabels.forEachIndexed { idx, slotLabel ->
                            val tool = pins.getOrElse(idx) { ToolId.entries[idx] }
                            if (idx > 0) HorizontalDivider(color = c.hairline, modifier = Modifier.padding(start = 64.dp, end = 14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pickingSlotIndex = idx }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(tool.category, toolIcon(tool), size = 38.dp, iconSize = 18.dp, cornerRadius = 11.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tool.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(slotLabel, style = AdaptiveType.label, color = c.ink3)
                                }
                                if (idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(c.surface)
                                            .clickable { onSwapPinnedSlots(idx, idx - 1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            AdaptiveIcons.ChevronDown,
                                            "Move up",
                                            tint = c.ink2,
                                            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = 180f }
                                        )
                                    }
                                }
                                if (idx < 4) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(c.surface)
                                            .clickable { onSwapPinnedSlots(idx, idx + 1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(AdaptiveIcons.ChevronDown, "Move down", tint = c.ink2, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val grouped = ToolId.entries.groupBy { it.category }
                        grouped.forEach { (cat, list) ->
                            item(key = "pick_${cat.name}") {
                                Text(cat.plural.uppercase(), style = AdaptiveType.section, color = c.ink3, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                            }
                            item(key = "pick_grp_${cat.name}") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(AdaptiveRadius.tile))
                                        .background(c.surface2)
                                ) {
                                    list.forEachIndexed { idx, t ->
                                        val isCurrent = pins.getOrNull(pickingSlotIndex) == t
                                        if (idx > 0) HorizontalDivider(color = c.hairline, modifier = Modifier.padding(start = 60.dp, end = 14.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onSetPinnedSlot(pickingSlotIndex, t)
                                                    pickingSlotIndex = -1
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CategoryIconBadge(t.category, toolIcon(t), size = 34.dp, iconSize = 17.dp, cornerRadius = 10.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(t.title, style = AdaptiveType.bodyStrong, color = c.ink, maxLines = 1)
                                                Text(t.description, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (isCurrent) {
                                                Icon(AdaptiveIcons.Check, "Selected", tint = c.accent, modifier = Modifier.size(18.dp))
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
    }
}

@Composable
private fun HeroQuickPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val bg = if (AdaptiveTheme.colors.isDark) tint.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.18f)
    val interaction = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier = Modifier
            .sizeIn(minHeight = 40.dp)
            .pressScale(interaction, 0.95f)
            .clip(RoundedCornerShape(AdaptiveRadius.pill))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
        Text(label, style = AdaptiveType.labelStrong, color = tint, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactPinnedTile(
    tool: ToolId,
    modifier: Modifier = Modifier,
    onEditSlot: () -> Unit,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    AdaptiveTile(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onEditSlot),
        cornerRadius = AdaptiveRadius.tile,
        contentDesc = tool.title
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryIconBadge(tool.category, toolIcon(tool), size = 36.dp, iconSize = 18.dp, cornerRadius = 11.dp)
            Text(
                tool.title,
                style = AdaptiveType.title,
                color = c.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InlinePinnedTile(
    tool: ToolId,
    modifier: Modifier = Modifier,
    onEditSlot: () -> Unit,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val subtitle = when (tool) {
        ToolId.VIDEO_EXTRACT_AUDIO -> "MP3 · M4A · More"
        ToolId.ARCHIVE_CREATE -> "Zip · Unzip"
        ToolId.IMAGE_COMPRESS -> "WebP · JPG · AVIF"
        ToolId.IMAGE_CONVERT -> "${com.a2z.studio.engine.ToolCatalog.formatsFor(ToolId.IMAGE_CONVERT).size} formats"
        ToolId.VIDEO_TO_GIF -> "Smooth GIF"
        ToolId.PDF_COMPRESS -> "Smaller PDF"
        ToolId.CHECKSUM_HASH -> "File check"
        else -> tool.category.label
    }
    val label = when (tool) {
        ToolId.VIDEO_EXTRACT_AUDIO -> "Extract Audio"
        ToolId.ARCHIVE_CREATE -> "ZIP Archive"
        else -> tool.shortTitle
    }
    AdaptiveTile(
        modifier = modifier.combinedClickable(onClick = onClick, onLongClick = onEditSlot),
        cornerRadius = AdaptiveRadius.tile,
        contentDesc = tool.title
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryIconBadge(tool.category, toolIcon(tool), size = 36.dp, iconSize = 18.dp, cornerRadius = 11.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = AdaptiveType.title, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

}
