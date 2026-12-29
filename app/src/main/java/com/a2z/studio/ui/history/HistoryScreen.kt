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
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.ExpandingSearchBar
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.toolIcon
import java.io.File

private enum class HistoryStatusFilter(val label: String) {
    ALL("All"),
    SAVED("Saved"),
    ATTENTION("Needs attention")
}

@Composable
fun HistoryScreen(
    jobs: List<JobRecord>,
    onOpenResult: (String) -> Unit,
    onRetryJob: (String) -> Unit = {},
    onDeleteJob: (String) -> Unit,
    onClearAll: () -> Unit,
    onPickFiles: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var filterCat by remember { mutableStateOf<FileCategory?>(null) }
    var statusFilter by remember { mutableStateOf(HistoryStatusFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val history = remember(jobs, query, filterCat, statusFilter) {
        val q = query.trim().lowercase()
        jobs.filter { it.status != JobStatus.QUEUED && it.status != JobStatus.RUNNING }
            .filter { filterCat == null || it.category == filterCat }
            .filter {
                when (statusFilter) {
                    HistoryStatusFilter.ALL -> true
                    HistoryStatusFilter.SAVED -> it.status == JobStatus.COMPLETED || it.status == JobStatus.OUTPUT_LARGER
                    HistoryStatusFilter.ATTENTION -> it.status == JobStatus.FAILED || it.status == JobStatus.CANCELLED || it.status == JobStatus.PARTIAL_FAILURE
                }
            }
            .filter {
                if (q.isEmpty()) true
                else {
                    val human = HumanLabels.forTool(it.toolId)
                    it.title.lowercase().contains(q) ||
                        it.toolId.title.lowercase().contains(q) ||
                        human.title.lowercase().contains(q) ||
                        human.pastTenseTitle.lowercase().contains(q) ||
                        it.outputFormat.simpleLabel.lowercase().contains(q)
                }
            }
    }

    val groupedByDate = remember(history) {
        val order = listOf("Today", "Yesterday", "This week", "Earlier")
        val map = history.groupBy { HumanLabels.dateBucket(if (it.finishedAtMs > 0L) it.finishedAtMs else it.createdAtMs) }
        order.mapNotNull { label -> map[label]?.takeIf { it.isNotEmpty() }?.let { label to it } }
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
        verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("History", style = AdaptiveType.display, color = c.ink)
                    Text(
                        if (history.size == 1) "1 entry" else "${history.size} entries",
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
            ExpandingSearchBar(
                state = queryState,
                placeholder = "Search file name, format, or action\u2026"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryStatusFilter.entries.forEach { sf ->
                    CatPill(sf.label, statusFilter == sf) { statusFilter = sf }
                }
                FileCategory.entries.forEach { cat ->
                    CatPill(cat.plural, filterCat == cat) { filterCat = if (filterCat == cat) null else cat }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                val filteredOut = query.isNotBlank() || filterCat != null || statusFilter != HistoryStatusFilter.ALL
                StateCallout(
                    tone = CalloutTone.NEUTRAL,
                    icon = AdaptiveIcons.History,
                    title = if (filteredOut) "No matching entries" else "Nothing here yet",
                    message = if (filteredOut) {
                        "Try clearing your search or switching filters."
                    } else {
                        "Files you work on appear here so you can reopen or share them anytime."
                    },
                    primaryLabel = if (filteredOut) "Reset filters" else "Choose a file",
                    onPrimary = {
                        if (filteredOut) {
                            queryState.clearText()
                            filterCat = null
                            statusFilter = HistoryStatusFilter.ALL
                        } else onPickFiles()
                    }
                )
            }
        } else {
            groupedByDate.forEach { (dateLabel, list) ->
                item(key = "hdr_$dateLabel") {
                    Text(
                        text = dateLabel.uppercase(),
                        style = AdaptiveType.section,
                        color = c.ink3,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(list, key = { it.id }) { job ->
                    val human = HumanLabels.forTool(job.toolId)
                    val timeLabel = HumanLabels.relativeTime(if (job.finishedAtMs > 0L) job.finishedAtMs else job.createdAtMs)
                    val leadOut = job.outputs.firstOrNull()
                    val fileMissing = leadOut != null && remember(leadOut.filePath) { !File(leadOut.filePath).exists() }
                    val needsRetry = job.status == JobStatus.FAILED || job.status == JobStatus.CANCELLED

                    AdaptiveTile(modifier = Modifier.fillMaxWidth(), onClick = { onOpenResult(job.id) }) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(job.category, toolIcon(job.toolId))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(job.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val sub = if (fileMissing) "${human.pastTenseTitle} \u00B7 File moved or removed" else "${human.pastTenseTitle} \u00B7 $timeLabel"
                                    Text(sub, style = AdaptiveType.label, color = if (fileMissing) c.warn else c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                when {
                                    needsRetry -> {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                .background(if (job.status == JobStatus.FAILED) c.errBg else c.surface2)
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                if (job.status == JobStatus.FAILED) "Failed" else "Cancelled",
                                                style = AdaptiveType.labelStrong,
                                                color = if (job.status == JobStatus.FAILED) c.err else c.ink2
                                            )
                                        }
                                    }
                                    job.toolId in setOf(ToolId.ARCHIVE_EXTRACT, ToolId.CHECKSUM_HASH, ToolId.PDF_TO_IMAGES) -> {
                                        Text(
                                            text = when (job.toolId) {
                                                ToolId.ARCHIVE_EXTRACT -> "Extracted"
                                                ToolId.CHECKSUM_HASH -> "Verified"
                                                else -> "${job.outputs.size} img"
                                            },
                                            style = AdaptiveType.labelStrong,
                                            color = c.ok
                                        )
                                    }
                                    job.totalInputBytes > 0L && job.totalOutputBytes > 0L -> {
                                        val warn = job.status == JobStatus.OUTPUT_LARGER
                                        Text(
                                            text = Formatters.deltaBadge(job.totalInputBytes, job.totalOutputBytes),
                                            style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (warn) c.warn else c.ok
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(AdaptiveSpace.minTouch)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onDeleteJob(job.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(AdaptiveIcons.Trash, "Remove from history", tint = c.ink3, modifier = Modifier.size(16.dp))
                                }
                            }

                            if (needsRetry) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minHeight = 38.dp)
                                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                            .background(c.accentSoft)
                                            .clickable { onRetryJob(job.id) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Retry", style = AdaptiveType.labelStrong, color = c.accent)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minHeight = 38.dp)
                                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                            .background(c.surface2)
                                            .clickable { onOpenResult(job.id) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Details", style = AdaptiveType.labelStrong, color = c.ink)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear history list?") },
            text = { Text("This only clears entries from the History tab. Saved copies and original files on your phone are not deleted.") },
            confirmButton = {
                TextButton(onClick = { showClearConfirm = false; onClearAll() }) { Text("Clear list") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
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
        Text(label, style = AdaptiveType.labelStrong, color = if (selected) c.accentInk else c.ink2, maxLines = 1)
    }
}
