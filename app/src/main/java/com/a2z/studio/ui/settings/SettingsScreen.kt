package com.a2z.studio.ui.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.a2z.studio.data.UserPrefs
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.CapabilityRegistry
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.SafeFileStore
import com.a2z.studio.model.DeviceStatus
import com.a2z.studio.model.ThemeMode
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.TopScreenBar

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    deviceStatus: DeviceStatus,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onStripExifChange: (Boolean) -> Unit,
    onMaxParallelChange: (Int) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onShowTechnicalChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val c = AdaptiveTheme.colors
    // Only load FFmpeg/MediaCodec diagnostics when user explicitly enables technical details!
    val caps by androidx.compose.runtime.produceState<com.a2z.studio.model.CodecCapabilities?>(null, prefs.showTechnicalDetails) {
        if (prefs.showTechnicalDetails) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                CapabilityRegistry.inspect()
            }
        }
    }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        cacheBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SafeFileStore.stagingSizeBytes(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding()
    ) {
        TopScreenBar(title = "Settings", onBack = onBack)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = AdaptiveSpace.lg, end = AdaptiveSpace.lg, top = AdaptiveSpace.lg, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)
        ) {
            item { Text("APPEARANCE", style = AdaptiveType.section, color = c.ink3) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Theme mode", style = AdaptiveType.bodyStrong, color = c.ink)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(AdaptiveRadius.control))
                                .background(c.surface2)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val on = prefs.themeMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (on) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                                        .clickable { onThemeChange(mode) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(mode.label, style = AdaptiveType.labelStrong, color = if (on) c.ink else c.ink2)
                                }
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(color = c.hairline)
                            ToggleRow(
                                title = "Dynamic Color accent",
                                subtitle = "Use wallpaper hue for brand accent only",
                                checked = prefs.dynamicColor,
                                onChecked = onDynamicColorChange
                            )
                        }
                        HorizontalDivider(color = c.hairline)
                        ToggleRow(
                            title = "Reduced motion",
                            subtitle = "Replace spring morphs with instant transitions",
                            checked = prefs.reducedMotionOverride,
                            onChecked = onReducedMotionChange
                        )
                        HorizontalDivider(color = c.hairline)
                        ToggleRow(
                            title = "Light haptics",
                            subtitle = "Subtle taps on presets and completion",
                            checked = prefs.hapticsEnabled,
                            onChecked = onHapticsChange
                        )
                    }
                }
            }

            item { Text("PROCESSING & SAFETY", style = AdaptiveType.section, color = c.ink3) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ToggleRow(
                            title = "Remove location & photo info",
                            subtitle = "Protect privacy when saving or sharing files",
                            checked = prefs.stripExifDefault,
                            onChecked = onStripExifChange
                        )
                        HorizontalDivider(color = c.hairline)
                        ToggleRow(
                            title = "Show technical details",
                            subtitle = "Hidden by default. Shows codecs, engines & diagnostics.",
                            checked = prefs.showTechnicalDetails,
                            onChecked = onShowTechnicalChange
                        )
                        HorizontalDivider(color = c.hairline)
                        Text("Background speed", style = AdaptiveType.bodyStrong, color = c.ink)
                        Text(
                            if (prefs.showTechnicalDetails) {
                                "Device: ${deviceStatus.availableRamMb} MB free RAM · ${deviceStatus.thermalStatusLabel}"
                            } else {
                                "Auto adjusts to keep your phone smooth and cool"
                            },
                            style = AdaptiveType.tabular,
                            color = c.ink3
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(AdaptiveRadius.control))
                                .background(c.surface2)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(0 to "Auto", 1 to "1 job", 2 to "2 jobs").forEach { (cap, label) ->
                                val on = prefs.maxParallelJobs == cap
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (on) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                                        .clickable { onMaxParallelChange(cap) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, style = AdaptiveType.labelStrong, color = if (on) c.ink else c.ink2)
                                }
                            }
                        }
                    }
                }
            }

            item { Text("STORAGE", style = AdaptiveType.section, color = c.ink3) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AdaptiveSpace.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Temp staging cache", style = AdaptiveType.bodyStrong, color = c.ink)
                            Text("${Formatters.bytes(cacheBytes)} · ${Formatters.bytes(deviceStatus.freeStorageBytes)} free", style = AdaptiveType.tabular, color = c.ink3)
                        }
                        Box(
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                .background(c.surface2)
                                .clickable {
                                    val freed = SafeFileStore.clearStaging(context)
                                    cacheBytes = SafeFileStore.stagingSizeBytes(context)
                                    Toast.makeText(context, "Cleared ${Formatters.bytes(freed)}", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Clear", style = AdaptiveType.labelStrong, color = c.ink)
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(
                    visible = prefs.showTechnicalDetails,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.md)) {
                        Text("CODECS & ENGINES (ADVANCED)", style = AdaptiveType.section, color = c.ink3)
                        AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CodecRow("HW H.264 encoder", caps?.hasHwH264 == true)
                                CodecRow("HW HEVC encoder", caps?.hasHwHevc == true)
                                CodecRow("HW VP9 encoder", caps?.hasHwVp9 == true)
                                CodecRow("HW AAC encoder", caps?.hasHwAac == true)
                                CodecRow(caps?.ffmpegSummary ?: "Checking media engine\u2026", caps?.ffmpegAvailable == true)
                            }
                        }
                    }
                }
            }

            item { Text("PRIVACY & ABOUT", style = AdaptiveType.section, color = c.ink3) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(AdaptiveIcons.Shield, null, tint = c.ok, modifier = Modifier.size(18.dp))
                            Text("100% on-device processing", style = AdaptiveType.title, color = c.ink)
                        }
                        Text(
                            "Your files never leave your phone. No accounts, no ads, no tracking, and originals are never overwritten without asking.",
                            style = AdaptiveType.body,
                            color = c.ink2
                        )
                        HorizontalDivider(color = c.hairline, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            "A2Z Studio · v${com.a2z.studio.BuildConfig.VERSION_NAME}",
                            style = AdaptiveType.label,
                            color = c.ink3
                        )
                        if (prefs.showTechnicalDetails) {
                            HorizontalDivider(color = c.hairline, modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                "Open-source engines: Media3 Transformer (Apache 2.0), FFmpegKit Maintained (LGPL v3.0), PDFBox-Android (Apache 2.0), Apache Commons Compress & XZ.",
                                style = AdaptiveType.label,
                                color = c.ink3
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val c = AdaptiveTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = AdaptiveType.bodyStrong, color = c.ink)
            Text(subtitle, style = AdaptiveType.label, color = c.ink3)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = c.accentInk,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.surface,
                uncheckedTrackColor = c.surface3,
                uncheckedBorderColor = c.hairline
            )
        )
    }
}

@Composable
private fun CodecRow(label: String, supported: Boolean) {
    val c = AdaptiveTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = AdaptiveType.label, color = c.ink2, modifier = Modifier.weight(1f))
        Text(
            text = if (supported) "Ready" else "Unavailable",
            style = AdaptiveType.labelStrong,
            color = if (supported) c.ok else c.ink3
        )
    }
}
