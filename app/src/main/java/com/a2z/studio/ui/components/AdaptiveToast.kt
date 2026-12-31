package com.a2z.studio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

enum class ToastTone { INFO, SUCCESS, WARN, ERROR }

data class ToastMessage(
    val id: Long,
    val text: String,
    val tone: ToastTone = ToastTone.INFO,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val durationMs: Long = 2800L
)

@Stable
class AdaptiveToastController {
    private val seq = AtomicLong(1L)
    private val _current = MutableStateFlow<ToastMessage?>(null)
    val current: StateFlow<ToastMessage?> = _current.asStateFlow()

    fun show(
        text: String,
        tone: ToastTone = ToastTone.INFO,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        durationMs: Long = if (actionLabel != null) 4200L else 2800L
    ) {
        _current.value = ToastMessage(seq.incrementAndGet(), text, tone, actionLabel, onAction, durationMs)
    }

    fun dismiss() {
        _current.value = null
    }
}

val LocalToastController = staticCompositionLocalOf<AdaptiveToastController> {
    error("AdaptiveToastController not provided")
}

/**
 * Floating flagship toast capsule rendered cleanly above the dock/bottom bar.
 * AnimatedContent handles rapid consecutive messages cleanly; swipe down or tap to dismiss.
 */
@Composable
fun AdaptiveToastHost(
    controller: AdaptiveToastController,
    bottomOffset: Dp = 110.dp,
    modifier: Modifier = Modifier
) {
    val msg by controller.current.collectAsState()
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled

    LaunchedEffect(msg?.id) {
        val current = msg ?: return@LaunchedEffect
        if (hapticsOn && (current.tone == ToastTone.SUCCESS || current.tone == ToastTone.ERROR)) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        delay(current.durationMs)
        if (controller.current.value?.id == current.id) {
            controller.dismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = AdaptiveSpace.lg)
            .padding(bottom = bottomOffset),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedContent(
            targetState = msg,
            contentKey = { it?.id ?: 0L },
            transitionSpec = {
                if (reduced) {
                    fadeIn() togetherWith fadeOut()
                } else {
                    (slideInVertically(
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
                        initialOffsetY = { it / 2 + 20 }
                    ) + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f)) + fadeIn()) togetherWith
                        (slideOutVertically(
                            animationSpec = spring(dampingRatio = 0.92f, stiffness = 620f),
                            targetOffsetY = { it / 2 + 16 }
                        ) + scaleOut(targetScale = 0.95f) + fadeOut())
                }
            },
            label = "toastSwap"
        ) { active ->
            if (active != null) {
                val (tint, badgeBg, icon) = when (active.tone) {
                    ToastTone.SUCCESS -> Triple(c.ok, c.okBg, AdaptiveIcons.Check)
                    ToastTone.WARN -> Triple(c.warn, c.warnBg, AdaptiveIcons.Alert)
                    ToastTone.ERROR -> Triple(c.err, c.errBg, AdaptiveIcons.Alert)
                    ToastTone.INFO -> Triple(c.accent, c.accentSoft, AdaptiveIcons.Info)
                }
                Surface(
                    shape = RoundedCornerShape(AdaptiveRadius.pill),
                    color = c.glass,
                    border = BorderStroke(1.dp, c.glassRim),
                    shadowElevation = if (c.isDark) 10.dp else 6.dp,
                    modifier = Modifier
                        .pointerInput(active.id) {
                            detectVerticalDragGestures { _, drag ->
                                if (drag > 12f) controller.dismiss()
                            }
                        }
                        .clickable { controller.dismiss() }
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Row(
                        modifier = Modifier
                            .sizeIn(minHeight = 46.dp)
                            .padding(start = 8.dp, end = if (active.actionLabel != null) 8.dp else 16.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = active.text,
                            style = AdaptiveType.labelStrong,
                            color = c.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (active.actionLabel != null && active.onAction != null) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 34.dp)
                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                    .background(c.accentSoft)
                                    .clickable {
                                        controller.dismiss()
                                        active.onAction.invoke()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(active.actionLabel, style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
