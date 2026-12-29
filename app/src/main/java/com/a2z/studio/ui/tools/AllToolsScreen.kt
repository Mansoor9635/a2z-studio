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
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.engine.IntentSearchEngine
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.SavedPreset
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.ExpandingSearchBar
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.toolIcon

@Composable
fun AllToolsScreen(
    pinnedTools: List<ToolId>,
    savedPresets: List<SavedPreset>,
    usageCounts: Map<ToolId, Int> = emptyMap(),
    autoFocusSearch: Boolean = false,
    onAutoFocusConsumed: () -> Unit = {},
    onSelectTool: (ToolId, OutputFormat?) -> Unit,
    onApplySavedPreset: (SavedPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onTogglePin: (ToolId) -> Unit
) {
    val c = AdaptiveTheme.colors
    val showTech = AdaptiveTheme.showTechnicalDetails
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    var pinnedOnly by remember { mutableStateOf(false) }
    val caps by androidx.compose.runtime.produceState<com.a2z.studio.model.CodecCapabilities?>(null, showTech) {
        if (showTech) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                CapabilityRegistry.inspect()
            }
        }
    }

    val intentMatchByTool = remember(query, usageCounts) {
        if (query.isBlank()) emptyMap()
        else IntentSearchEngine.search(query, usageCounts = usageCounts, limit = 16).associateBy { it.toolId }
    }

    val recentTools = remember(usageCounts) {
        usageCounts.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .map { it.key }
            .take(5)
    }

    val filtered = remember(query, selectedCategory, pinnedOnly, pinnedTools, intentMatchByTool) {
        val base = if (query.isBlank()) {
            ToolId.entries
        } else {
            intentMatchByTool.values.sortedByDescending { it.score }.map { it.toolId }
        }
        base.filter { t ->
            (selectedCategory == null || t.category == selectedCategory) &&
                (!pinnedOnly || t in pinnedTools)
        }
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding()
    ) {
        val isWide = maxWidth >= 600.dp
        val horizPad = if (isWide) 24.dp else AdaptiveSpace.screenH

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizPad,
            end = horizPad,
            top = AdaptiveSpace.topPad,
            bottom = AdaptiveSpace.dockBottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("All tools", style = AdaptiveType.display, color = c.ink)
                Text(
                    "${ToolId.entries.size} tools \u00B7 Everything runs on your device",
                    style = AdaptiveType.label,
                    color = c.ink3
                )
            }
        }

        // Expanding search input with animated border ring & Cancel pill
        item {
            ExpandingSearchBar(
                state = queryState,
                placeholder = "What do you want to do?",
                autoFocus = autoFocusSearch,
                onAutoFocusConsumed = onAutoFocusConsumed
            )
        }

        // Category Filter Chips (+ Pinned filter)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipPill("All", selectedCategory == null && !pinnedOnly) {
                    selectedCategory = null; pinnedOnly = false
                }
                if (pinnedTools.isNotEmpty()) {
                    FilterChipPill("Pinned", pinnedOnly) {
                        pinnedOnly = !pinnedOnly
                        if (pinnedOnly) selectedCategory = null
                    }
                }
                FileCategory.entries.forEach { cat ->
                    FilterChipPill(cat.plural, selectedCategory == cat && !pinnedOnly) {
                        pinnedOnly = false
                        selectedCategory = if (selectedCategory == cat) null else cat
                    }
                }
            }
        }

        // Recently used tools quick strip
        if (recentTools.isNotEmpty() && query.isBlank() && selectedCategory == null && !pinnedOnly) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RECENTLY USED", style = AdaptiveType.section, color = c.ink3)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentTools.forEach { rt ->
                            val copy = HumanLabels.forTool(rt)
                            AdaptiveTile(
                                onClick = { onSelectTool(rt, null) },
                                cornerRadius = AdaptiveRadius.control
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryIconBadge(rt.category, toolIcon(rt), size = 28.dp, iconSize = 14.dp, cornerRadius = 8.dp)
                                    Text(copy.title, style = AdaptiveType.labelStrong, color = c.ink, maxLines = 1)
                                }
                            }
                        }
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
                    message = if (pinnedOnly && query.isBlank()) "No pinned tools match this filter." else "Nothing matched \"$query\". Try everyday words like \"make photo smaller\" or \"MP4 to MP3\".",
                    primaryLabel = "Show all tools",
                    onPrimary = { queryState.clearText(); selectedCategory = null; pinnedOnly = false }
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
                            val human = HumanLabels.forTool(tool)
                            val matchedFmt = intentMatchByTool[tool]?.suggestedFormat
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
                                    .clickable { onSelectTool(tool, matchedFmt) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .semantics {
                                        contentDescription = "${human.title}. ${human.subtitle}"
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(tool.category, toolIcon(tool))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(human.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (matchedFmt != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                    .background(c.accentSoft)
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("\u2192 ${matchedFmt.simpleLabel}", style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1)
                                            }
                                        } else if (badgeText != null) {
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
                                    Text(human.subtitle, style = AdaptiveType.body, color = c.ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(AdaptiveSpace.minTouch)
                                        .clip(CircleShape)
                                        .clickable { onTogglePin(tool) }
                                        .semantics {
                                            role = Role.Switch
                                            contentDescription = if (pinned) "Unpin ${human.title}" else "Pin ${human.title} to Home"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(if (pinned) c.accent else c.surface2),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = AdaptiveIcons.Pin,
                                            contentDescription = null,
                                            tint = if (pinned) c.accentInk else c.ink3,
                                            modifier = Modifier.size(17.dp)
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
