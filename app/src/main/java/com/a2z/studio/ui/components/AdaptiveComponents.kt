package com.a2z.studio.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveMotion
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.designsystem.categoryPalette
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.ToolId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

fun categoryIcon(cat: FileCategory): ImageVector = when (cat) {
    FileCategory.IMAGE -> AdaptiveIcons.Image
    FileCategory.VIDEO -> AdaptiveIcons.Video
    FileCategory.AUDIO -> AdaptiveIcons.Audio
    FileCategory.DOCUMENT -> AdaptiveIcons.Document
    FileCategory.ARCHIVE -> AdaptiveIcons.Archive
}

fun toolIcon(id: ToolId): ImageVector = when (id) {
    ToolId.IMAGE_COMPRESS, ToolId.VIDEO_COMPRESS, ToolId.AUDIO_COMPRESS, ToolId.PDF_COMPRESS -> AdaptiveIcons.Compress
    ToolId.IMAGE_CONVERT, ToolId.VIDEO_CONVERT, ToolId.AUDIO_CONVERT -> AdaptiveIcons.Convert
    ToolId.IMAGE_RESIZE -> AdaptiveIcons.Crop
    ToolId.IMAGE_TRANSFORM -> AdaptiveIcons.Rotate
    ToolId.IMAGES_TO_PDF -> AdaptiveIcons.Document
    ToolId.VIDEO_TRIM -> AdaptiveIcons.Scissors
    ToolId.VIDEO_EXTRACT_AUDIO -> AdaptiveIcons.Audio
    ToolId.VIDEO_TO_GIF -> AdaptiveIcons.Video
    ToolId.VIDEO_FRAME_GRAB -> AdaptiveIcons.Image
    ToolId.AUDIO_TRIM -> AdaptiveIcons.Scissors
    ToolId.PDF_MERGE -> AdaptiveIcons.Merge
    ToolId.PDF_SPLIT -> AdaptiveIcons.Split
    ToolId.PDF_ROTATE -> AdaptiveIcons.Rotate
    ToolId.PDF_TO_IMAGES -> AdaptiveIcons.Image
    ToolId.PDF_SECURITY -> AdaptiveIcons.Lock
    ToolId.TEXT_UTILITY -> AdaptiveIcons.Edit
    ToolId.ARCHIVE_CREATE, ToolId.ARCHIVE_EXTRACT -> AdaptiveIcons.Archive
    ToolId.CHECKSUM_HASH -> AdaptiveIcons.Hash
}

@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.972f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = AdaptiveMotion.adaptiveSpring(AdaptiveTheme.reducedMotion),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun AdaptiveTile(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AdaptiveRadius.tile,
    backgroundColor: Color = AdaptiveTheme.colors.surface,
    borderColor: Color = AdaptiveTheme.colors.hairline,
    onClick: (() -> Unit)? = null,
    contentDesc: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        val haptics = LocalHapticFeedback.current
        val hapticsOn = AdaptiveTheme.hapticsEnabled
        Modifier
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(bounded = true)) {
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    } else Modifier
    val semMod = if (contentDesc != null) Modifier.semantics { contentDescription = contentDesc } else Modifier
    Surface(
        modifier = modifier
            .then(semMod)
            .then(clickMod),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun CategoryIconBadge(
    category: FileCategory,
    icon: ImageVector = categoryIcon(category),
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 13.dp
) {
    val pal = AdaptiveTheme.colors.categoryPalette(category)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(pal.container),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = pal.ink,
            modifier = Modifier.size(iconSize)
        )
    }
}

enum class DockTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", AdaptiveIcons.Home),
    TOOLS("tools", "Tools", AdaptiveIcons.Grid),
    QUEUE("queue", "Activity", AdaptiveIcons.Queue),
    HISTORY("history", "History", AdaptiveIcons.History)
}

/**
 * Floating frosted/liquid glass action dock.
 * Glass styling is strictly reserved for this dock and bottom action bars/sheets.
 */
@Composable
fun FrostedGlassDock(
    activeRoute: String,
    activeQueueCount: Int,
    onSelect: (DockTab) -> Unit,
    modifier: Modifier = Modifier,
    glideIndexProvider: () -> Float = { DockTab.entries.indexOfFirst { it.route == activeRoute }.coerceAtLeast(0).toFloat() }
) {
    val c = AdaptiveTheme.colors
    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled
    val tabs = DockTab.entries
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to c.canvas.copy(alpha = 0f),
                    0.35f to c.canvas.copy(alpha = 0.92f),
                    0.65f to c.canvas,
                    1f to c.canvas
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = AdaptiveSpace.lg, vertical = AdaptiveSpace.md)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(AdaptiveRadius.pill),
            color = c.glass,
            border = BorderStroke(1.dp, c.glassRim),
            shadowElevation = if (c.isDark) 8.dp else 4.dp
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val tabWidthPx = constraints.maxWidth.toFloat() / tabs.size
                val tabWidthDp = maxWidth / tabs.size

                // Single gliding capsule pill read in layout phase only (zero recompositions per frame!)
                Box(
                    modifier = Modifier
                        .offset { IntOffset((tabWidthPx * glideIndexProvider().coerceIn(0f, tabs.lastIndex.toFloat())).roundToInt(), 0) }
                        .width(tabWidthDp)
                        .height(50.dp)
                        .clip(RoundedCornerShape(AdaptiveRadius.pill))
                        .background(c.accentSoft)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = activeRoute == tab.route
                        val tint by animateColorAsState(
                            targetValue = if (selected) c.accent else c.ink2,
                            animationSpec = AdaptiveMotion.adaptiveTween(AdaptiveTheme.reducedMotion, AdaptiveMotion.FAST_MS),
                            label = "dockTint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.1f else 1f,
                            animationSpec = AdaptiveMotion.adaptiveSpring(AdaptiveTheme.reducedMotion),
                            label = "dockIconScale"
                        )
                        val interaction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = 50.dp)
                                .pressScale(interaction, 0.94f)
                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) {
                                    if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(tab)
                                }
                                .semantics {
                                    role = Role.Tab
                                    contentDescription = if (tab == DockTab.QUEUE && activeQueueCount > 0) {
                                        "${tab.label}, $activeQueueCount active"
                                    } else tab.label
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(19.dp).graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                    if (tab == DockTab.QUEUE && activeQueueCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 8.dp, y = (-5).dp)
                                                .sizeIn(minWidth = 16.dp, minHeight = 16.dp)
                                                .clip(CircleShape)
                                                .background(c.accent)
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (activeQueueCount > 9) "9+" else activeQueueCount.toString(),
                                                style = AdaptiveType.labelStrong,
                                                color = c.accentInk
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    style = AdaptiveType.navLabel.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FrostedBottomActionSheet(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val c = AdaptiveTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to c.canvas.copy(alpha = 0f),
                    0.35f to c.canvas.copy(alpha = 0.94f),
                    0.7f to c.canvas,
                    1f to c.canvas
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = AdaptiveSpace.lg, vertical = AdaptiveSpace.md)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(c.glass)
                .border(1.dp, c.glassRim, RoundedCornerShape(26.dp))
                .padding(8.dp)
        ) {
            content()
        }
    }
}

enum class MorphCtaState { IDLE, RUNNING, DONE, ERROR }

/**
 * Signature Adaptive Depth shape-morphing CTA:
 * Full capsule button -> rounded progress container -> result pill.
 */
@Composable
fun MorphingActionButton(
    state: MorphCtaState,
    idleText: String,
    runningText: String,
    doneText: String,
    progress: Float,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled

    val corner by animateDpAsState(
        targetValue = if (state == MorphCtaState.RUNNING) 18.dp else 27.dp,
        animationSpec = if (reduced) AdaptiveMotion.adaptiveSpring(true) else spring(dampingRatio = 0.80f, stiffness = 480f),
        label = "morphCorner"
    )
    val btnHeight by animateDpAsState(
        targetValue = if (state == MorphCtaState.RUNNING) 56.dp else 54.dp,
        animationSpec = AdaptiveMotion.adaptiveSpring(reduced),
        label = "morphHeight"
    )
    val bg by animateColorAsState(
        targetValue = when (state) {
            MorphCtaState.IDLE -> if (enabled) c.accent else c.surface3
            MorphCtaState.RUNNING -> c.surface2
            MorphCtaState.DONE -> c.ok
            MorphCtaState.ERROR -> c.err
        },
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.MORPH_MS),
        label = "morphBg"
    )
    val fg by animateColorAsState(
        targetValue = when (state) {
            MorphCtaState.IDLE -> if (enabled) c.accentInk else c.ink3
            MorphCtaState.RUNNING -> c.ink
            MorphCtaState.DONE -> if (c.isDark) Color(0xFF052016) else Color.White
            MorphCtaState.ERROR -> Color.White
        },
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.MORPH_MS),
        label = "morphFg"
    )
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, 180),
        label = "morphProgress"
    )

    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(btnHeight)
            .pressScale(interaction, 0.975f)
            .clip(shape)
            .background(bg)
            .border(
                width = if (state == MorphCtaState.RUNNING) 1.dp else 0.dp,
                color = if (state == MorphCtaState.RUNNING) c.hairline else Color.Transparent,
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true)
            ) {
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .semantics {
                role = Role.Button
                contentDescription = when (state) {
                    MorphCtaState.IDLE -> idleText
                    MorphCtaState.RUNNING -> runningText
                    MorphCtaState.DONE -> doneText
                    MorphCtaState.ERROR -> "Retry"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (state == MorphCtaState.RUNNING) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(animProgress.coerceAtLeast(0.04f))
                    .fillMaxHeight()
                    .background(c.accentSoft)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(animProgress.coerceAtLeast(0.04f))
                    .height(3.dp)
                    .background(c.accent)
            )
        }
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                if (reduced) fadeIn() togetherWith fadeOut()
                else (fadeIn() + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 540f))) togetherWith fadeOut()
            },
            label = "morphContent"
        ) { target ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.padding(horizontal = AdaptiveSpace.lg)
            ) {
                when (target) {
                    MorphCtaState.RUNNING -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = c.accent,
                        trackColor = c.accentSoft,
                        strokeWidth = 2.dp
                    )
                    MorphCtaState.DONE -> Icon(AdaptiveIcons.Check, null, tint = fg, modifier = Modifier.size(18.dp))
                    MorphCtaState.ERROR -> Icon(AdaptiveIcons.Alert, null, tint = fg, modifier = Modifier.size(18.dp))
                    MorphCtaState.IDLE -> Unit
                }
                Text(
                    text = when (target) {
                        MorphCtaState.IDLE -> idleText
                        MorphCtaState.RUNNING -> runningText
                        MorphCtaState.DONE -> doneText
                        MorphCtaState.ERROR -> "Retry"
                    },
                    style = AdaptiveType.bodyStrong.copy(fontFeatureSettings = "tnum"),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (target == MorphCtaState.IDLE) {
                    Icon(AdaptiveIcons.ArrowRight, null, tint = fg, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
fun TopScreenBar(
    title: String,
    badge: String? = null,
    badgeColor: Color = AdaptiveTheme.colors.accent,
    badgeBg: Color = AdaptiveTheme.colors.accentSoft,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = AdaptiveTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AdaptiveSpace.lg, vertical = AdaptiveSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.sm),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(AdaptiveSpace.minTouch)
                    .clip(CircleShape)
                    .background(c.surface2)
                    .clickable(onClick = onBack)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Navigate back"
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(AdaptiveIcons.Back, null, tint = c.ink, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = AdaptiveType.titleLg,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            trailing()
        } else if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                    .background(badgeBg)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = badge,
                    style = AdaptiveType.labelStrong,
                    color = badgeColor,
                    maxLines = 1
                )
            }
        }
    }
}

enum class CalloutTone { NEUTRAL, WARN, ERROR, OK }

@Composable
fun StateCallout(
    tone: CalloutTone,
    icon: ImageVector,
    title: String,
    message: String,
    nextStep: String? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    val (bg, fg, border) = when (tone) {
        CalloutTone.WARN -> Triple(c.warnBg, c.warn, c.warn.copy(alpha = 0.45f))
        CalloutTone.ERROR -> Triple(c.errBg, c.err, c.err.copy(alpha = 0.45f))
        CalloutTone.OK -> Triple(c.okBg, c.ok, c.ok.copy(alpha = 0.45f))
        CalloutTone.NEUTRAL -> Triple(c.surface, c.ink2, c.hairline)
    }
    AdaptiveTile(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = bg,
        borderColor = border
    ) {
        Column(
            modifier = Modifier.padding(AdaptiveSpace.lg),
            verticalArrangement = Arrangement.spacedBy(AdaptiveSpace.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.sm)) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
                Text(title, style = AdaptiveType.bodyStrong, color = fg)
            }
            Text(message, style = AdaptiveType.body, color = c.ink)
            if (!nextStep.isNullOrBlank()) {
                Text(nextStep, style = AdaptiveType.label, color = c.ink2)
            }
            if (primaryLabel != null && onPrimary != null) {
                Row(
                    modifier = Modifier.padding(top = AdaptiveSpace.xs),
                    horizontalArrangement = Arrangement.spacedBy(AdaptiveSpace.sm)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .sizeIn(minHeight = AdaptiveSpace.minTouch)
                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                            .background(c.surface)
                            .border(1.dp, c.hairline, RoundedCornerShape(AdaptiveRadius.pill))
                            .clickable(onClick = onPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(primaryLabel, style = AdaptiveType.labelStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (secondaryLabel != null && onSecondary != null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = AdaptiveSpace.minTouch)
                                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                .background(c.accentSoft)
                                .clickable(onClick = onSecondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(secondaryLabel, style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** Real draggable Before / After preview slider rendered from staged preview JPEGs. */
@Composable
fun BeforeAfterSlider(
    beforePath: String,
    afterPath: String,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    val beforeBmp by produceState<Bitmap?>(null, beforePath) {
        value = withContext(Dispatchers.IO) {
            if (beforePath.isNotBlank() && File(beforePath).exists()) BitmapFactory.decodeFile(beforePath) else null
        }
    }
    val afterBmp by produceState<Bitmap?>(null, afterPath) {
        value = withContext(Dispatchers.IO) {
            if (afterPath.isNotBlank() && File(afterPath).exists()) BitmapFactory.decodeFile(afterPath) else null
        }
    }
    if (beforeBmp == null && afterBmp == null) return

    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled
    var fraction by remember { mutableFloatStateOf(0.5f) }
    var lastHalfSide by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.tile))
            .background(c.surface2)
            .border(1.dp, c.hairline, RoundedCornerShape(AdaptiveRadius.tile))
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    fraction = (offset.x / widthPx).coerceIn(0.08f, 0.92f)
                    if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val next = (change.position.x / widthPx).coerceIn(0.08f, 0.92f)
                    val side = if (next < 0.5f) -1f else 1f
                    if (lastHalfSide != 0f && side != lastHalfSide && hapticsOn) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    lastHalfSide = side
                    fraction = next
                }
            }
            .semantics {
                contentDescription = "Before and after comparison slider. Drag left or right to compare."
            }
    ) {
        afterBmp?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "Compressed output preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        beforeBmp?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Original file preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(right = size.width * fraction) {
                            this@drawWithContent.drawContent()
                        }
                    }
            )
        }
        // Divider line + handle
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((widthPx * fraction).roundToInt() - 1, 0) }
                .width(2.dp)
                .fillMaxHeight()
                .background(Color.White)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((widthPx * fraction).roundToInt() - 16, 0) }
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, Color(0x33000000), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("\u2039\u203A", color = Color(0xFF111419), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        // Corner labels
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                .background(Color(0xB30D0F12))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text("Before", style = AdaptiveType.label, color = Color.White)
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(AdaptiveRadius.pill))
                .background(Color(0xB30D0F12))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text("After", style = AdaptiveType.label, color = Color.White)
        }
    }
}
