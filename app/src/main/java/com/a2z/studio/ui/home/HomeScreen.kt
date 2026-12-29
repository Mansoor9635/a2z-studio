package com.a2z.studio.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveMotion
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.ContextualActionResolver
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.engine.IntentSearchEngine
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.toolIcon

@Composable
fun HomeScreen(
    pinnedTools: List<ToolId>,
    hasCustomPins: Boolean,
    usageCounts: Map<ToolId, Int>,
    recentSearches: List<String>,
    selectedFiles: List<InputFileInfo>,
    isInspecting: Boolean,
    recentResults: List<JobRecord>,
    totalSavedBytes: Long,
    onPickPhotosVideos: () -> Unit,
    onPickDocuments: () -> Unit,
    onPickMultiple: () -> Unit,
    onClearSelectedFiles: () -> Unit,
    onOpenAllTools: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTool: (ToolId, OutputFormat?, Boolean) -> Unit,
    onOpenResult: (String) -> Unit,
    onOpenOutputFile: (OutputItem) -> Unit,
    onShareOutputFile: (OutputItem) -> Unit,
    onOpenSettings: () -> Unit,
    onSetPinnedSlot: (Int, ToolId) -> Unit,
    onSwapPinnedSlots: (Int, Int) -> Unit,
    onResetPinnedTools: () -> Unit,
    onRecordSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()

    var showFileSourceSheet by remember { mutableStateOf(false) }
    var showPinEditor by remember { mutableStateOf(false) }
    var editorInitialSlot by remember { mutableIntStateOf(-1) }

    val searchMatches = remember(query, usageCounts) {
        IntentSearchEngine.search(query, usageCounts = usageCounts, limit = 6)
    }

    val recommendation = remember(selectedFiles) {
        ContextualActionResolver.resolve(selectedFiles)
    }

    // Prioritize frequently used tools automatically ONLY when user hasn't customized shortcuts manually.
    val displayedTools = remember(pinnedTools, hasCustomPins, usageCounts) {
        val base = pinnedTools.ifEmpty {
            listOf(ToolId.IMAGE_COMPRESS, ToolId.IMAGE_CONVERT, ToolId.PDF_MERGE, ToolId.VIDEO_EXTRACT_AUDIO, ToolId.ARCHIVE_CREATE)
        }
        if (hasCustomPins || usageCounts.isEmpty()) base
        else base.sortedByDescending { usageCounts[it] ?: 0 }
    }

    val quickActionCards = remember(displayedTools) {
        buildList {
            displayedTools.take(5).forEach { id ->
                add(quickCardForTool(id))
            }
            add(
                QuickActionCardData(
                    toolId = null,
                    title = "More tools",
                    subtitle = "Explore all ${ToolId.entries.size} tools",
                    category = null,
                    icon = AdaptiveIcons.Grid
                )
            )
        }
    }

    val heroState = when {
        isInspecting -> 1
        selectedFiles.isNotEmpty() -> 2
        else -> 0
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding()
            .imePadding()
    ) {
        val isWide = maxWidth >= 600.dp
        val columns = if (isWide) 3 else 2
        val horizontalPad = if (isWide) 24.dp else AdaptiveSpace.screenH

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = AdaptiveSpace.topPad,
                bottom = AdaptiveSpace.dockBottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.sectionGap)
        ) {
            // 1. Minimal brand header
            item(key = "header") {
                HomeHeader(onOpenSettings = onOpenSettings)
            }

            // 2. Intelligent offline natural-language search
            item(key = "search") {
                HomeSearchSection(
                    queryState = queryState,
                    matches = searchMatches,
                    recentSearches = recentSearches,
                    onSelectMatch = { match ->
                        onOpenTool(match.toolId, match.suggestedFormat, selectedFiles.isNotEmpty())
                    },
                    onSubmitQuery = onRecordSearch,
                    onClearRecentSearches = onClearRecentSearches,
                    onOpenAllTools = onOpenAllTools
                )
            }

            // 3. Primary file-first hero <-> Context-aware selected file panel
            item(key = "hero") {
                AnimatedContent(
                    targetState = heroState,
                    transitionSpec = {
                        if (reduced) fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                        else (fadeIn(tween(AdaptiveMotion.STANDARD_MS)) + scaleIn(initialScale = 0.985f, animationSpec = AdaptiveMotion.adaptiveSpring(false))) togetherWith
                            fadeOut(tween(130))
                    },
                    label = "heroTransition"
                ) { state ->
                    when (state) {
                        1 -> InspectingFileSkeleton()
                        2 -> SelectedFilePanel(
                            files = selectedFiles,
                            recommendation = recommendation,
                            onAction = { action ->
                                onOpenTool(action.toolId, action.suggestedFormat, true)
                            },
                            onChangeFiles = { showFileSourceSheet = true },
                            onClearFiles = onClearSelectedFiles
                        )
                        else -> FileSelectionHero(onBrowseFiles = { showFileSourceSheet = true })
                    }
                }
            }

            // 4. Frequent actions: consistent equal-sized modular grid
            item(key = "quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.headerToBody)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "What do you want to do?",
                            style = AdaptiveType.sectionTitle,
                            color = c.ink,
                            modifier = Modifier.weight(1f).semantics { heading() }
                        )
                        Row(
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenAllTools)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("All tools", style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1)
                            Icon(AdaptiveIcons.ArrowRight, null, tint = c.accent, modifier = Modifier.size(14.dp))
                        }
                    }

                    val rows = quickActionCards.chunked(columns)
                    Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)) {
                        rows.forEachIndexed { rowIdx, rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
                            ) {
                                rowItems.forEachIndexed { colIdx, item ->
                                    val slotIdx = rowIdx * columns + colIdx
                                    QuickActionCard(
                                        data = item,
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        onClick = {
                                            val tool = item.toolId
                                            if (tool == null) onOpenAllTools()
                                            else onOpenTool(tool, null, false)
                                        },
                                        onLongClick = if (item.toolId != null && slotIdx in 0..4) {
                                            {
                                                editorInitialSlot = slotIdx
                                                showPinEditor = true
                                            }
                                        } else null
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Row(
                            modifier = Modifier
                                .sizeIn(minHeight = 36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    editorInitialSlot = -1
                                    showPinEditor = true
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(AdaptiveIcons.Edit, null, tint = c.ink3, modifier = Modifier.size(13.dp))
                            Text("Customize shortcuts", style = AdaptiveType.label, color = c.ink3)
                        }
                    }
                }
            }

            // 5. Recent files (compact empty state or actionable result cards)
            item(key = "recent_files") {
                Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.headerToBody)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Recent files",
                                style = AdaptiveType.sectionTitle,
                                color = c.ink,
                                modifier = Modifier.semantics { heading() }
                            )
                            if (totalSavedBytes > 0L) {
                                Text(
                                    text = "${Formatters.bytes(totalSavedBytes)} saved",
                                    style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ok,
                                    maxLines = 1
                                )
                            }
                        }
                        if (recentResults.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .sizeIn(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenHistory)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("See all", style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1)
                                Icon(AdaptiveIcons.ArrowRight, null, tint = c.accent, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    if (recentResults.isEmpty()) {
                        CompactRecentEmptyState()
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.sm)) {
                            recentResults.take(3).forEach { job ->
                                RecentResultCard(
                                    job = job,
                                    onOpenResult = { onOpenResult(job.id) },
                                    onOpenFile = { job.outputs.firstOrNull()?.let(onOpenOutputFile) },
                                    onShareFile = { job.outputs.firstOrNull()?.let(onShareOutputFile) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFileSourceSheet) {
        FileSourceSheet(
            onDismiss = { showFileSourceSheet = false },
            onPickPhotosVideos = onPickPhotosVideos,
            onPickDocuments = onPickDocuments,
            onPickMultiple = onPickMultiple
        )
    }

    if (showPinEditor) {
        QuickActionsEditorSheet(
            pins = displayedTools,
            initialSlotIndex = editorInitialSlot,
            hasCustomPins = hasCustomPins,
            onDismiss = { showPinEditor = false; editorInitialSlot = -1 },
            onSetSlot = onSetPinnedSlot,
            onSwapSlots = onSwapPinnedSlots,
            onReset = onResetPinnedTools
        )
    }
}

private fun quickCardForTool(toolId: ToolId): QuickActionCardData {
    val (title, subtitle) = when (toolId) {
        ToolId.IMAGE_COMPRESS -> "Compress" to "Make photos smaller"
        ToolId.VIDEO_COMPRESS -> "Compress video" to "Make videos smaller"
        ToolId.IMAGE_CONVERT -> "Convert" to "Change file format"
        ToolId.PDF_MERGE -> "Edit PDF" to "Combine PDF files"
        ToolId.VIDEO_EXTRACT_AUDIO -> "Extract audio" to "Save sound from video"
        ToolId.ARCHIVE_CREATE -> "ZIP & Unzip" to "Pack or open files"
        else -> {
            val copy = HumanLabels.forTool(toolId)
            copy.title to copy.subtitle
        }
    }
    return QuickActionCardData(
        toolId = toolId,
        title = title,
        subtitle = subtitle,
        category = toolId.category,
        icon = toolIcon(toolId)
    )
}
