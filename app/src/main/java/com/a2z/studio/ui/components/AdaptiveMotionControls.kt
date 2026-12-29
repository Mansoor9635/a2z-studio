package com.a2z.studio.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveMotion
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import kotlinx.coroutines.delay

/**
 * Tactile liquid toggle with spring squash-and-stretch thumb deformation on press and flip.
 * Honors reducedMotion and guarantees a 48dp minimum interactive touch area.
 */
@Composable
fun AdaptiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDesc: String? = null
) {
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    var flipSquash by remember { mutableStateOf(false) }
    LaunchedEffect(checked) {
        if (!reduced) {
            flipSquash = true
            delay(130L)
            flipSquash = false
        }
    }
    val squashed = !reduced && (pressed || flipSquash)

    val trackColor by animateColorAsState(
        targetValue = if (checked) c.accent else c.surface3,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, 170),
        label = "swTrack"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) c.accent else c.hairline,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, 170),
        label = "swBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) c.accentInk else c.surface,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, 160),
        label = "swThumb"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (squashed) 31.dp else 24.dp,
        animationSpec = if (reduced) AdaptiveMotion.adaptiveSpring(true) else spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "swThumbW"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (squashed) 21.dp else 24.dp,
        animationSpec = if (reduced) AdaptiveMotion.adaptiveSpring(true) else spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "swThumbH"
    )
    val fraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reduced) AdaptiveMotion.adaptiveSpring(true) else spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "swFrac"
    )

    Box(
        modifier = modifier
            .sizeIn(minWidth = AdaptiveSpace.minTouch, minHeight = AdaptiveSpace.minTouch)
            .clickable(interactionSource = interaction, indication = null) {
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .semantics {
                role = Role.Switch
                if (contentDesc != null) contentDescription = contentDesc
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                .background(trackColor)
                .border(1.dp, trackBorder, RoundedCornerShape(AdaptiveRadius.pill))
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val maxTravel = (44.dp - thumbWidth).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .offset(x = maxTravel * fraction)
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                    .background(thumbColor)
            )
        }
    }
}

/**
 * Reusable segmented control with a single spring-gliding pill indicator.
 */
@Composable
fun GlidingSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (labels.isEmpty()) return
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled
    val safeIndex = selectedIndex.coerceIn(0, labels.lastIndex)

    val glide by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = if (reduced) AdaptiveMotion.adaptiveSpring(true) else spring(dampingRatio = 0.80f, stiffness = 480f),
        label = "segGlide"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.control))
            .background(c.surface2)
            .padding(4.dp)
    ) {
        val segWidthPx = constraints.maxWidth.toFloat() / labels.size
        val segWidthDp = maxWidth / labels.size

        // Single gliding white/obsidian pill capsule behind labels
        Box(
            modifier = Modifier
                .offset { IntOffset((segWidthPx * glide).toInt(), 0) }
                .width(segWidthDp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface)
                .border(0.75.dp, c.hairline, RoundedCornerShape(12.dp))
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            labels.forEachIndexed { idx, label ->
                val selected = idx == safeIndex
                val txtColor by animateColorAsState(
                    targetValue = if (selected) c.ink else c.ink2,
                    animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.FAST_MS),
                    label = "segTxt"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (hapticsOn && !selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(idx)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = AdaptiveType.labelStrong,
                        color = txtColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Calm tonal skeleton shimmer (no neon/gradient walls; solid calm tone under reducedMotion).
 */
@Composable
fun rememberSkeletonAlpha(): Float {
    val reduced = AdaptiveTheme.reducedMotion
    if (reduced) return 0.65f
    val transition = rememberInfiniteTransition(label = "skelPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 780, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skelAlpha"
    )
    return alpha
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    cornerRadius: Dp = 10.dp,
    alpha: Float = rememberSkeletonAlpha()
) {
    val c = AdaptiveTheme.colors
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(c.surface2.copy(alpha = alpha))
    )
}

/**
 * Expanding search bar with focus border ring, height expansion, animated clear button,
 * and sliding Cancel pill.
 */
@Composable
fun ExpandingSearchBar(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    onAutoFocusConsumed: () -> Unit = {}
) {
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val query = state.text.toString()
    val expanded = focused || query.isNotEmpty()

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            delay(180L)
            runCatching { focusRequester.requestFocus() }
            onAutoFocusConsumed()
        }
    }

    val barHeight by animateDpAsState(
        targetValue = if (expanded) 52.dp else 48.dp,
        animationSpec = AdaptiveMotion.adaptiveSpring(reduced),
        label = "searchH"
    )
    val bgColor by animateColorAsState(
        targetValue = if (focused) c.surface else c.surface2,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.FAST_MS),
        label = "searchBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) c.accent else c.hairline,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.FAST_MS),
        label = "searchBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused) 1.5.dp else 0.75.dp,
        animationSpec = AdaptiveMotion.adaptiveSpring(reduced),
        label = "searchBorderW"
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) c.accent else c.ink3,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.FAST_MS),
        label = "searchIcon"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(barHeight)
                .clip(RoundedCornerShape(AdaptiveRadius.control))
                .background(bgColor)
                .border(borderWidth, borderColor, RoundedCornerShape(AdaptiveRadius.control))
                .padding(start = 14.dp, end = if (query.isNotEmpty()) 4.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(AdaptiveIcons.Search, null, tint = iconTint, modifier = Modifier.size(18.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(placeholder, style = AdaptiveType.body, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    state = state,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = AdaptiveType.body.copy(color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = if (reduced) fadeIn() else scaleIn(spring(dampingRatio = 0.75f, stiffness = 560f)) + fadeIn(),
                exit = if (reduced) fadeOut() else scaleOut() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { state.clearText() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(AdaptiveIcons.Close, "Clear search", tint = c.ink2, modifier = Modifier.size(16.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reduced) fadeIn() else expandHorizontally(AdaptiveMotion.adaptiveSpring(false)) + fadeIn(),
            exit = if (reduced) fadeOut() else shrinkHorizontally(AdaptiveMotion.adaptiveSpring(false)) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .sizeIn(minHeight = AdaptiveSpace.minTouch)
                    .clip(RoundedCornerShape(AdaptiveRadius.control))
                    .clickable {
                        state.clearText()
                        focusManager.clearFocus(force = true)
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Cancel", style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1)
            }
        }
    }
}
