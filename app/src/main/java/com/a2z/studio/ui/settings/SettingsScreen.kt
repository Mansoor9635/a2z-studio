package com.a2z.studio.ui.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.runtime.mutableStateOf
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
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.engine.SafeFileStore
import com.a2z.studio.engine.UpdateState
import com.a2z.studio.model.DeviceStatus
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.ThemeMode
import com.a2z.studio.ui.components.AdaptiveSwitch
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.GlidingSegmentedControl
import com.a2z.studio.ui.components.LocalToastController
import com.a2z.studio.ui.components.MorphCtaState
import com.a2z.studio.ui.components.MorphingActionButton
import com.a2z.studio.ui.components.SkeletonBlock
import com.a2z.studio.ui.components.ToastTone
import com.a2z.studio.ui.components.TopScreenBar
import com.a2z.studio.ui.components.rememberSkeletonAlpha

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    deviceStatus: DeviceStatus,
    updateState: UpdateState,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onStripExifChange: (Boolean) -> Unit,
    onDefaultPresetChange: (SmartPreset) -> Unit = {},
    onMaxParallelChange: (Int) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onShowTechnicalChange: (Boolean) -> Unit,
    onResetPreferences: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val toast = LocalToastController.current
    val c = AdaptiveTheme.colors
    var showResetConfirm by remember { mutableStateOf(false) }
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
            contentPadding = PaddingValues(
                start = AdaptiveSpace.screenH,
                end = AdaptiveSpace.screenH,
                top = AdaptiveSpace.topPad,
                bottom = AdaptiveSpace.plainBottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.itemGap)
        ) {
            item { Text("APPEARANCE", style = AdaptiveType.section, color = c.ink3, modifier = Modifier.padding(top = AdaptiveSpace.xs)) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Theme mode", style = AdaptiveType.bodyStrong, color = c.ink)
                        GlidingSegmentedControl(
                            labels = ThemeMode.entries.map { it.label },
                            selectedIndex = ThemeMode.entries.indexOf(prefs.themeMode).coerceAtLeast(0),
                            onSelect = { idx -> onThemeChange(ThemeMode.entries[idx]) }
                        )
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

            item { Text("DEFAULTS & PROCESSING", style = AdaptiveType.section, color = c.ink3, modifier = Modifier.padding(top = AdaptiveSpace.sm)) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Default quality preset", style = AdaptiveType.bodyStrong, color = c.ink)
                        val defaultPresets = listOf(SmartPreset.SMALLEST, SmartPreset.BALANCED, SmartPreset.BEST_QUALITY)
                        GlidingSegmentedControl(
                            labels = defaultPresets.map { HumanLabels.presetLabel(it) },
                            selectedIndex = defaultPresets.indexOf(prefs.defaultPreset).coerceAtLeast(1),
                            onSelect = { idx -> onDefaultPresetChange(defaultPresets[idx]) }
                        )
                        HorizontalDivider(color = c.hairline)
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
                        val speedCaps = listOf(0, 1, 2)
                        GlidingSegmentedControl(
                            labels = listOf("Auto", "1 job", "2 jobs"),
                            selectedIndex = speedCaps.indexOf(prefs.maxParallelJobs).coerceAtLeast(0),
                            onSelect = { idx -> onMaxParallelChange(speedCaps[idx]) }
                        )
                    }
                }
            }

            item { Text("STORAGE", style = AdaptiveType.section, color = c.ink3, modifier = Modifier.padding(top = AdaptiveSpace.sm)) }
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
                                    toast.show("Cleared ${Formatters.bytes(freed)}", ToastTone.SUCCESS)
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

            item { Text("APP UPDATES", style = AdaptiveType.section, color = c.ink3, modifier = Modifier.padding(top = AdaptiveSpace.sm)) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Crossfade(
                        targetState = updateState,
                        animationSpec = com.a2z.studio.designsystem.AdaptiveMotion.adaptiveTween(AdaptiveTheme.reducedMotion, 220),
                        label = "updateHandoff"
                    ) { state ->
                        val skelAlpha = rememberSkeletonAlpha()
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(AdaptiveSpace.lg),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (state) {
                                UpdateState.Checking -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SkeletonBlock(modifier = Modifier.size(36.dp), height = 36.dp, cornerRadius = 11.dp, alpha = skelAlpha)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.55f), height = 14.dp, alpha = skelAlpha)
                                            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.8f), height = 11.dp, alpha = skelAlpha)
                                        }
                                    }
                                    SkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 46.dp, cornerRadius = AdaptiveRadius.pill, alpha = skelAlpha)
                                }

                                is UpdateState.Available -> {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("Update available · v${state.info.versionName}", style = AdaptiveType.title, color = c.ink)
                                            Text(
                                                "Ready to download (${Formatters.bytes(state.info.assetSizeBytes)})",
                                                style = AdaptiveType.tabular,
                                                color = c.accent
                                            )
                                        }
                                        Icon(AdaptiveIcons.Download, null, tint = c.accent, modifier = Modifier.size(20.dp))
                                    }
                                    if (state.info.releaseNotes.isNotBlank()) {
                                        Text(
                                            state.info.releaseNotes.lineSequence().take(3).joinToString("\n").replace("#", "").trim(),
                                            style = AdaptiveType.label,
                                            color = c.ink2,
                                            maxLines = 4
                                        )
                                    }
                                    MorphingActionButton(
                                        state = MorphCtaState.IDLE,
                                        idleText = "Download v${state.info.versionName}",
                                        runningText = "Downloading…",
                                        doneText = "Install update",
                                        progress = 0f,
                                        onClick = onDownloadUpdate
                                    )
                                }

                                is UpdateState.Downloading -> {
                                    val pct = (state.progress * 100f).toInt()
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Downloading v${state.info.versionName}", style = AdaptiveType.title, color = c.ink)
                                        Text(
                                            "${Formatters.bytes(state.downloadedBytes)} / ${Formatters.bytes(state.totalBytes)}",
                                            style = AdaptiveType.tabular,
                                            color = c.ink3
                                        )
                                    }
                                    MorphingActionButton(
                                        state = MorphCtaState.RUNNING,
                                        idleText = "Download",
                                        runningText = "Downloading · $pct%",
                                        doneText = "Install update",
                                        progress = state.progress,
                                        onClick = onCancelUpdateDownload
                                    )
                                    Text(
                                        "Tap the bar above to cancel download.",
                                        style = AdaptiveType.label,
                                        color = c.ink3
                                    )
                                }

                                is UpdateState.ReadyToInstall -> {
                                    Text("v${state.info.versionName} is ready to install", style = AdaptiveType.title, color = c.ok)
                                    Text(
                                        "Tap Install to open Android's package installer. Your saved history and files are kept.",
                                        style = AdaptiveType.label,
                                        color = c.ink2
                                    )
                                    MorphingActionButton(
                                        state = MorphCtaState.DONE,
                                        idleText = "Install",
                                        runningText = "Preparing…",
                                        doneText = "Install v${state.info.versionName}",
                                        progress = 1f,
                                        onClick = onInstallUpdate
                                    )
                                }

                                is UpdateState.UpToDate -> {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("You're up to date", style = AdaptiveType.bodyStrong, color = c.ok)
                                            Text("A2Z Studio v${state.currentVersion}", style = AdaptiveType.tabular, color = c.ink3)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minHeight = 40.dp)
                                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                .background(c.surface2)
                                                .clickable(onClick = onCheckUpdates)
                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("Check again", style = AdaptiveType.labelStrong, color = c.ink)
                                        }
                                    }
                                }

                                is UpdateState.Error -> {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("Update check failed", style = AdaptiveType.bodyStrong, color = c.err)
                                            Text(state.message, style = AdaptiveType.label, color = c.ink2)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minHeight = 40.dp)
                                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                .background(c.accentSoft)
                                                .clickable(onClick = onCheckUpdates)
                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("Retry", style = AdaptiveType.labelStrong, color = c.accent)
                                        }
                                    }
                                }

                                UpdateState.Idle -> {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("Check for updates", style = AdaptiveType.bodyStrong, color = c.ink)
                                            Text(
                                                "Installed: v${com.a2z.studio.BuildConfig.VERSION_NAME.substringBefore('-')}",
                                                style = AdaptiveType.tabular,
                                                color = c.ink3
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minHeight = 40.dp)
                                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                                .background(c.accentSoft)
                                                .clickable(onClick = onCheckUpdates)
                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("Check", style = AdaptiveType.labelStrong, color = c.accent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Text("PRIVACY & ABOUT", style = AdaptiveType.section, color = c.ink3, modifier = Modifier.padding(top = AdaptiveSpace.sm)) }
            item {
                AdaptiveTile(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(AdaptiveSpace.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(AdaptiveIcons.Shield, null, tint = c.ok, modifier = Modifier.size(18.dp))
                            Text("100% on-device processing", style = AdaptiveType.title, color = c.ink)
                        }
                        Text(
                            "Your files never leave your phone. No accounts, no ads, no tracking, and originals are never overwritten without asking. Internet is only used when you check or download app updates.",
                            style = AdaptiveType.body,
                            color = c.ink2
                        )
                        HorizontalDivider(color = c.hairline, modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "A2Z Studio · v${com.a2z.studio.BuildConfig.VERSION_NAME}",
                                style = AdaptiveType.label,
                                color = c.ink3
                            )
                            Text(
                                "Reset preferences",
                                style = AdaptiveType.labelStrong,
                                color = c.err,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showResetConfirm = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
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

    if (showResetConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset preferences?") },
            text = { Text("Restores default theme, shortcuts, quality preset, and search suggestions. Your saved files and history are not affected.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showResetConfirm = false
                    onResetPreferences()
                    toast.show("Preferences reset", ToastTone.SUCCESS)
                }) { Text("Reset") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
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
        AdaptiveSwitch(
            checked = checked,
            onCheckedChange = onChecked,
            contentDesc = title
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
