package com.a2z.studio.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.CapabilityRegistry
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.SavedPreset
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.toolIcon

@Composable
fun AllToolsScreen(
    pinnedTools: List<ToolId>,
    savedPresets: List<SavedPreset>,
    onSelectTool: (ToolId) -> Unit,
    onApplySavedPreset: (SavedPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onTogglePin: (ToolId) -> Unit
) {
    val c = AdaptiveTheme.colors
    val showTech = AdaptiveTheme.showTechnicalDetails
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    val caps by androidx.compose.runtime.produceState<com.a2z.studio.model.CodecCapabilities?>(null, showTech) {
        if (showTech) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                CapabilityRegistry.inspect()
            }
        }
    }

    val filtered = remember(query, selectedCategory) {
        val q = query.trim().lowercase()
        ToolId.entries.filter { t ->
            (selectedCategory == null || t.category == selectedCategory) &&
                (q.isEmpty() || t.title.lowercase().contains(q) || t.description.lowercase().contains(q) || t.category.label.lowercase().contains(q))
        }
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
        verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("All tools", style = AdaptiveType.display, color = c.ink)
                Text(
                    "${ToolId.entries.size} tools",
                    style = AdaptiveType.label,
                    color = c.ink3
                )
            }
        }

        // Search input
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = AdaptiveSpace.minTouch)
                    .clip(RoundedCornerShape(AdaptiveRadius.control))
                    .background(c.surface2)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(AdaptiveIcons.Search, null, tint = c.ink3, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search compress, GIF, MKV, PDF, 7z\u2026", style = AdaptiveType.body, color = c.ink3)
                    }
                    BasicTextField(
                        state = queryState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = AdaptiveType.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(AdaptiveSpace.minTouch)
                            .clip(CircleShape)
                            .clickable { queryState.clearText() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AdaptiveIcons.Close, "Clear search", tint = c.ink2, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipPill("All", selectedCategory == null) { selectedCategory = null }
                FileCategory.entries.forEach { cat ->
                    FilterChipPill(cat.plural, selectedCategory == cat) {
                        selectedCategory = if (selectedCategory == cat) null else cat
                    }
                }
            }
        }

        // Reusable Saved Presets strip
        if (savedPresets.isNotEmpty() && query.isBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SAVED PRESETS", style = AdaptiveType.section, color = c.ink3)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedPresets.forEach { sp ->
                            AdaptiveTile(
                                onClick = { onApplySavedPreset(sp) },
                                cornerRadius = AdaptiveRadius.control
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryIconBadge(sp.toolId.category, toolIcon(sp.toolId), size = 28.dp, iconSize = 14.dp, cornerRadius = 8.dp)
                                    Column {
                                        Text(sp.name, style = AdaptiveType.labelStrong, color = c.ink, maxLines = 1)
                                        Text("${sp.outputFormat.label} · ${sp.preset.label}", style = AdaptiveType.label, color = c.ink3)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { onDeletePreset(sp.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(AdaptiveIcons.Close, "Delete preset", tint = c.ink3, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                StateCallout(
                    tone = CalloutTone.NEUTRAL,
                    icon = AdaptiveIcons.Search,
                    title = "No matching tools",
                    message = "Nothing matched \"$query\". Clear your search or switch category filter.",
                    primaryLabel = "Clear search",
                    onPrimary = { queryState.clearText(); selectedCategory = null }
                )
            }
        } else {
            val grouped = filtered.groupBy { it.category }
            grouped.forEach { (category, tools) ->
                item(key = "hdr_${category.name}") {
                    Text(
                        text = category.plural.uppercase(),
                        style = AdaptiveType.section,
                        color = c.ink3,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                item(key = "grp_${category.name}") {
                    AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                        tools.forEachIndexed { idx, tool ->
                            if (idx > 0) {
                                androidx.compose.material3.HorizontalDivider(
                                    color = c.hairline,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                                )
                            }
                            val pinned = tool in pinnedTools
                            val badgeText = if (!showTech) null else when {
                                tool == ToolId.VIDEO_COMPRESS && caps?.hasHwH264 == true -> "HW Media3"
                                tool in setOf(ToolId.VIDEO_TO_GIF, ToolId.AUDIO_CONVERT, ToolId.AUDIO_COMPRESS, ToolId.AUDIO_TRIM) -> "FFmpeg LGPL"
                                tool in setOf(ToolId.PDF_COMPRESS, ToolId.PDF_MERGE, ToolId.PDF_SPLIT, ToolId.PDF_ROTATE, ToolId.PDF_SECURITY) -> "PDFBox"
                                else -> null
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 72.dp)
                                    .clickable { onSelectTool(tool) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .semantics {
                                        contentDescription = "${tool.title}. ${tool.description}"
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(tool.category, toolIcon(tool))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(tool.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (badgeText != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                    .background(c.surface2)
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(badgeText, style = AdaptiveType.label, color = c.ink2, maxLines = 1)
                                            }
                                        }
                                    }
                                    Text(tool.description, style = AdaptiveType.body, color = c.ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(AdaptiveSpace.minTouch)
                                        .clip(CircleShape)
                                        .background(if (pinned) c.accentSoft else c.surface2)
                                        .clickable { onTogglePin(tool) }
                                        .semantics {
                                            role = Role.Switch
                                            contentDescription = if (pinned) "Unpin ${tool.title}" else "Pin ${tool.title} to Home"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AdaptiveIcons.Pin,
                                        contentDescription = null,
                                        tint = if (pinned) c.accent else c.ink3,
                                        modifier = Modifier.size(18.dp)
                                    )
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
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    Box(
        modifier = Modifier
            .sizeIn(minHeight = 40.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.pill))
            .background(if (selected) c.accent else c.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = AdaptiveType.labelStrong, color = if (selected) c.accentInk else c.ink2, maxLines = 1)
    }
}
