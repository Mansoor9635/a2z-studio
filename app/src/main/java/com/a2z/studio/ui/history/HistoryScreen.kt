package com.a2z.studio.ui.history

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.Formatters
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.toolIcon

@Composable
fun HistoryScreen(
    jobs: List<JobRecord>,
    onOpenResult: (String) -> Unit,
    onDeleteJob: (String) -> Unit,
    onClearAll: () -> Unit,
    onPickFiles: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var filterCat by remember { mutableStateOf<FileCategory?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val history = remember(jobs, query, filterCat) {
        val q = query.trim().lowercase()
        jobs.filter { it.status != JobStatus.QUEUED && it.status != JobStatus.RUNNING }
            .filter { filterCat == null || it.category == filterCat }
            .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.toolId.title.lowercase().contains(q) }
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("History", style = AdaptiveType.display, color = c.ink)
                    Text(
                        if (history.size == 1) "1 saved result" else "${history.size} saved results",
                        style = AdaptiveType.tabular,
                        color = c.ink3
                    )
                }
                if (history.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showClearConfirm = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Clear",
                            style = AdaptiveType.labelStrong,
                            color = c.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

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
                    if (query.isEmpty()) Text("Search past conversions\u2026", style = AdaptiveType.body, color = c.ink3)
                    BasicTextField(
                        state = queryState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = AdaptiveType.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CatPill("All", filterCat == null) { filterCat = null }
                FileCategory.entries.forEach { cat ->
                    CatPill(cat.plural, filterCat == cat) { filterCat = if (filterCat == cat) null else cat }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                StateCallout(
                    tone = CalloutTone.NEUTRAL,
                    icon = AdaptiveIcons.History,
                    title = "No history yet",
                    message = "Completed conversions, hashes, archives, and skipped jobs appear here so you can reopen or share anytime.",
                    primaryLabel = "Add files",
                    onPrimary = onPickFiles
                )
            }
        } else {
            items(history, key = { it.id }) { job ->
                AdaptiveTile(modifier = Modifier.fillMaxWidth(), onClick = { onOpenResult(job.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryIconBadge(job.category, toolIcon(job.toolId))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(job.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${job.toolId.title} \u00B7 ${job.statusMessage}", style = AdaptiveType.tabular, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (job.toolId in setOf(com.a2z.studio.model.ToolId.ARCHIVE_EXTRACT, com.a2z.studio.model.ToolId.CHECKSUM_HASH, com.a2z.studio.model.ToolId.PDF_TO_IMAGES)) {
                            Text(
                                text = when (job.toolId) {
                                    com.a2z.studio.model.ToolId.ARCHIVE_EXTRACT -> "Extracted"
                                    com.a2z.studio.model.ToolId.CHECKSUM_HASH -> "Hashed"
                                    else -> "${job.outputs.size} img"
                                },
                                style = AdaptiveType.labelStrong,
                                color = c.ok
                            )
                        } else if (job.totalInputBytes > 0L && job.totalOutputBytes > 0L) {
                            val warn = job.status == JobStatus.OUTPUT_LARGER
                            Text(
                                text = Formatters.deltaBadge(job.totalInputBytes, job.totalOutputBytes),
                                style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                                color = if (warn) c.warn else c.ok
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(AdaptiveSpace.minTouch)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onDeleteJob(job.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AdaptiveIcons.Trash, "Remove history item", tint = c.ink3, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear history?") },
            text = { Text("Removes finished job logs from History. Saved files on your phone are not deleted.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showClearConfirm = false; onClearAll() }) { Text("Clear") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CatPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = AdaptiveTheme.colors
    Box(
        modifier = Modifier
            .sizeIn(minHeight = 38.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.pill))
            .background(if (selected) c.accent else c.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = AdaptiveType.labelStrong, color = if (selected) c.accentInk else c.ink2)
    }
}
