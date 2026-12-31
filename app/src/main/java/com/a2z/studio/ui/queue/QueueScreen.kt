package com.a2z.studio.ui.queue

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.model.DeviceStatus
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CalloutTone
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.StateCallout
import com.a2z.studio.ui.components.toolIcon

@Composable
fun QueueScreen(
    jobs: List<JobRecord>,
    deviceStatus: DeviceStatus,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onOpenResult: (String) -> Unit,
    onPickFiles: () -> Unit,
    onClearCompleted: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val showTech = AdaptiveTheme.showTechnicalDetails
    val running = jobs.filter { it.status == JobStatus.RUNNING }
    val waiting = jobs.filter { it.status == JobStatus.QUEUED }
    val attention = jobs.filter { it.status == JobStatus.FAILED || it.status == JobStatus.CANCELLED || it.status == JobStatus.PARTIAL_FAILURE }
    val completed = jobs.filter { it.status == JobStatus.COMPLETED || it.status == JobStatus.OUTPUT_LARGER }
    val activeCount = running.size + waiting.size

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Activity", style = AdaptiveType.display, color = c.ink)
                    Text(
                        if (showTech) {
                            "$activeCount active · up to ${deviceStatus.maxHeavyConcurrency} heavy job(s) · ${deviceStatus.thermalStatusLabel}"
                        } else {
                            if (activeCount == 0) "Nothing running right now" else "$activeCount running \u00B7 continues in background"
                        },
                        style = AdaptiveType.tabular,
                        color = c.ink3
                    )
                }
                if (completed.isNotEmpty() || attention.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearCompleted),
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

        if (running.isNotEmpty() && (deviceStatus.isThermallyThrottled || deviceStatus.isLowRamDevice)) {
            item {
                StateCallout(
                    tone = if (deviceStatus.isThermallyThrottled) CalloutTone.WARN else CalloutTone.NEUTRAL,
                    icon = AdaptiveIcons.Thermometer,
                    title = if (deviceStatus.isThermallyThrottled) "Keeping your phone cool" else "Smooth background mode",
                    message = if (showTech) {
                        "Parallel encodes limited to 1 job (${deviceStatus.availableRamMb} MB free RAM · ${deviceStatus.thermalStatusLabel})."
                    } else {
                        "Processing one file at a time to keep your phone smooth and cool."
                    }
                )
            }
        }

        if (jobs.isEmpty()) {
            item {
                StateCallout(
                    tone = CalloutTone.NEUTRAL,
                    icon = AdaptiveIcons.Queue,
                    title = "No activity yet",
                    message = "Files you compress, convert, or unpack run safely in the background and show their progress here.",
                    primaryLabel = "Choose a file",
                    onPrimary = onPickFiles
                )
            }
        }

        if (running.isNotEmpty()) {
            item { Text("IN PROGRESS", style = AdaptiveType.section, color = c.ink3) }
            items(running, key = { it.id }) { job ->
                val isIndeterminate = job.progress <= 0.03f
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CategoryIconBadge(job.category, toolIcon(job.toolId))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(job.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val eta = if (job.etaSeconds > 0 && !isIndeterminate) " \u00B7 ${Formatters.eta(job.etaSeconds)}" else ""
                                Text("${HumanLabels.forTool(job.toolId).title}$eta", style = AdaptiveType.tabular, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (!isIndeterminate) {
                                Text(
                                    text = "${(job.progress * 100f).toInt()}%",
                                    style = AdaptiveType.tabular,
                                    color = c.accent
                                )
                            }
                        }
                        if (isIndeterminate) {
                            LinearProgressIndicator(
                                color = c.accent,
                                trackColor = c.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                            )
                        } else {
                            val smoothProgress by animateFloatAsState(
                                targetValue = job.progress.coerceIn(0.04f, 1f),
                                animationSpec = com.a2z.studio.designsystem.AdaptiveMotion.adaptiveTween(AdaptiveTheme.reducedMotion, 220),
                                label = "queueProgress"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                    .background(c.surface3)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(smoothProgress)
                                        .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                        .background(c.accent)
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                job.statusMessage.ifBlank { "Working in background\u2026" },
                                style = AdaptiveType.label,
                                color = c.ink2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                    .background(c.surface2)
                                    .clickable { onCancel(job.id) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Cancel", style = AdaptiveType.labelStrong, color = c.ink)
                            }
                        }
                    }
                }
            }
        }

        if (waiting.isNotEmpty()) {
            item { Text("WAITING", style = AdaptiveType.section, color = c.ink3) }
            items(waiting, key = { it.id }) { job ->
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(AdaptiveSpace.cardPad),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryIconBadge(job.category, toolIcon(job.toolId), size = 38.dp, iconSize = 18.dp, cornerRadius = 11.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(job.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Waiting \u00B7 ${HumanLabels.forTool(job.toolId).title}", style = AdaptiveType.label, color = c.ink3, maxLines = 1)
                        }
                        Box(
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                .background(c.surface2)
                                .clickable { onCancel(job.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Cancel", style = AdaptiveType.labelStrong, color = c.ink)
                        }
                    }
                }
            }
        }

        if (attention.isNotEmpty()) {
            item { Text("NEEDS ATTENTION", style = AdaptiveType.section, color = c.ink3) }
            items(attention, key = { it.id }) { job ->
                AdaptiveTile(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (job.status == JobStatus.FAILED) c.err.copy(alpha = 0.4f) else c.warn.copy(alpha = 0.4f),
                    onClick = { onOpenResult(job.id) }
                ) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CategoryIconBadge(job.category, toolIcon(job.toolId))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(job.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(job.statusMessage.ifBlank { job.status.name }, style = AdaptiveType.label, color = c.ink2, maxLines = 2)
                            }
                        }
                        if (job.errorNextStep.isNotBlank()) {
                            Text(job.errorNextStep, style = AdaptiveType.label, color = c.ink3)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 38.dp)
                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                    .background(c.surface2)
                                    .clickable { onRetry(job.id) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Retry", style = AdaptiveType.labelStrong, color = c.ink)
                            }
                            if (job.outputs.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minHeight = 38.dp)
                                        .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                        .background(c.accentSoft)
                                        .clickable { onOpenResult(job.id) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("View ${job.outputs.size} saved", style = AdaptiveType.labelStrong, color = c.accent)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (completed.isNotEmpty()) {
            item { Text("RECENTLY COMPLETED", style = AdaptiveType.section, color = c.ink3) }
            items(completed.take(10), key = { it.id }) { job ->
                AdaptiveTile(modifier = Modifier.fillMaxWidth(), onClick = { onOpenResult(job.id) }) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryIconBadge(job.category, toolIcon(job.toolId), size = 38.dp, iconSize = 18.dp, cornerRadius = 11.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(job.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(job.statusMessage, style = AdaptiveType.tabular, color = c.ink3, maxLines = 1)
                        }
                        Icon(AdaptiveIcons.ChevronRight, null, tint = c.ink3, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
