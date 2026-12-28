package com.a2z.studio.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.toolIcon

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
    onEditPins: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val showTech = AdaptiveTheme.showTechnicalDetails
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
            start = AdaptiveSpace.lg,
            end = AdaptiveSpace.lg,
            top = AdaptiveSpace.md,
            bottom = AdaptiveSpace.dockBottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.lg)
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
                        .background(c.surface2)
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AdaptiveRadius.hero))
                    .background(c.accent)
                    .clickable(onClick = onPickFiles)
                    .padding(AdaptiveSpace.lg)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Add files to auto-detect type and convert or compress"
                    },
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "File-first · Auto-detect",
                            style = AdaptiveType.label,
                            color = c.accentInk.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Add files",
                            style = AdaptiveType.titleLg,
                            color = c.accentInk
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AdaptiveIcons.Plus, null, tint = c.accentInk, modifier = Modifier.size(22.dp))
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroQuickPill("Gallery", c.accentInk, onPickGallery)
                    HeroQuickPill("Documents", c.accentInk, onPickFiles)
                    HeroQuickPill("Batch", c.accentInk, onPickFiles)
                }
            }
        }

        // Asymmetric Modular Pinned Tools Bento (NOT a wall of identical cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onEditPins)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                val lead = pins.getOrNull(0) ?: ToolId.VIDEO_COMPRESS
                val sideTop = pins.getOrNull(1) ?: ToolId.IMAGE_CONVERT
                val sideBottom = pins.getOrNull(2) ?: ToolId.PDF_MERGE
                val bottomLeft = pins.getOrNull(3) ?: ToolId.VIDEO_EXTRACT_AUDIO
                val bottomRight = pins.getOrNull(4) ?: ToolId.ARCHIVE_CREATE

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Featured 2-row Hero Tile (7/12 weight)
                    AdaptiveTile(
                        modifier = Modifier
                            .weight(1.35f)
                            .height(164.dp),
                        cornerRadius = AdaptiveRadius.tileLg,
                        onClick = { onOpenTool(lead) },
                        contentDesc = "${lead.title}, ${lead.description}"
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIconBadge(lead.category, toolIcon(lead))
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
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    lead.title,
                                    style = AdaptiveType.title,
                                    color = c.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "Balanced · Auto",
                                    style = AdaptiveType.tabular,
                                    color = c.ink3,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Two stacked compact tiles (5/12 weight)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompactPinnedTile(sideTop, Modifier.height(77.dp)) { onOpenTool(sideTop) }
                        CompactPinnedTile(sideBottom, Modifier.height(77.dp)) { onOpenTool(sideBottom) }
                    }
                }

                // Bottom paired compact tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InlinePinnedTile(bottomLeft, Modifier.weight(1f)) { onOpenTool(bottomLeft) }
                    InlinePinnedTile(bottomRight, Modifier.weight(1f)) { onOpenTool(bottomRight) }
                }
            }
        }

        // Recent Results Ledger
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    StateCallout(
                        tone = CalloutTone.NEUTRAL,
                        icon = AdaptiveIcons.Folder,
                        title = "No recent outputs yet",
                        message = "Pick or share any photo, video, audio file, PDF, or archive to see applicable tools in one tap.",
                        primaryLabel = "Add files",
                        onPrimary = onPickFiles
                    )
                } else {
                    AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                        finished.take(4).forEachIndexed { idx, job ->
                            if (idx > 0) {
                                HorizontalDivider(color = c.hairline, thickness = 1.dp)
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
}

@Composable
private fun HeroQuickPill(label: String, tint: Color, onClick: () -> Unit) {
    val bg = if (AdaptiveTheme.colors.isDark) tint.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.18f)
    Box(
        modifier = Modifier
            .sizeIn(minHeight = 38.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.pill))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = AdaptiveType.labelStrong, color = tint, maxLines = 1)
    }
}

@Composable
private fun CompactPinnedTile(tool: ToolId, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    AdaptiveTile(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentDesc = tool.title
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            CategoryIconBadge(tool.category, toolIcon(tool), size = 30.dp, iconSize = 15.dp, cornerRadius = 9.dp)
            Text(tool.title, style = AdaptiveType.labelStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun InlinePinnedTile(tool: ToolId, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    val subtitle = when (tool) {
        ToolId.VIDEO_EXTRACT_AUDIO -> "MP3 · M4A · More"
        ToolId.ARCHIVE_CREATE -> "Zip · Unzip"
        ToolId.IMAGE_COMPRESS -> "JPG · WebP · PNG"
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
        modifier = modifier.sizeIn(minHeight = 64.dp),
        onClick = onClick,
        contentDesc = tool.title
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryIconBadge(tool.category, toolIcon(tool), size = 34.dp, iconSize = 16.dp, cornerRadius = 10.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = AdaptiveType.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
