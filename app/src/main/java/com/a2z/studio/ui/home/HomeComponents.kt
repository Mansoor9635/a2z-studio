package com.a2z.studio.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a2z.studio.designsystem.AdaptiveIcons
import com.a2z.studio.designsystem.AdaptiveMotion
import com.a2z.studio.designsystem.AdaptiveRadius
import com.a2z.studio.designsystem.AdaptiveSpace
import com.a2z.studio.designsystem.AdaptiveTheme
import com.a2z.studio.designsystem.AdaptiveType
import com.a2z.studio.engine.FileRecommendationResult
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.engine.IntentSearchEngine
import com.a2z.studio.engine.RecommendedAction
import com.a2z.studio.engine.SearchMatch
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.JobRecord
import com.a2z.studio.model.JobStatus
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.AdaptiveTile
import com.a2z.studio.ui.components.CategoryIconBadge
import com.a2z.studio.ui.components.SkeletonBlock
import com.a2z.studio.ui.components.pressScale
import com.a2z.studio.ui.components.rememberSkeletonAlpha
import com.a2z.studio.ui.components.toolIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun HomeHeader(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(c.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AdaptiveIcons.BrandMark,
                    contentDescription = null,
                    tint = c.accentInk,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "A2Z Studio",
                    style = AdaptiveType.display,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Private. Offline. Yours.",
                    style = AdaptiveType.label,
                    color = c.ink3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 48dp accessible hit area around a compact, understated 40dp settings button
        Box(
            modifier = Modifier
                .size(AdaptiveSpace.minTouch)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenSettings)
                .semantics {
                    role = Role.Button
                    contentDescription = "Open Settings"
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface)
                    .border(1.dp, c.hairline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AdaptiveIcons.Settings,
                    contentDescription = null,
                    tint = c.ink2,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun HomeSearchSection(
    queryState: TextFieldState,
    matches: List<SearchMatch>,
    recentSearches: List<String>,
    onSelectMatch: (SearchMatch) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenAllTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    val reduced = AdaptiveTheme.reducedMotion
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val query = queryState.text.toString()
    val isActive = focused || query.isNotBlank()

    val bgColor by animateColorAsState(
        targetValue = if (focused) c.surface else c.searchSurface,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.FAST_MS),
        label = "homeSearchBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) c.focusRing else c.hairline,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.FAST_MS),
        label = "homeSearchBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused) 1.5.dp else 1.dp,
        animationSpec = AdaptiveMotion.adaptiveSpring(reduced),
        label = "homeSearchBorderW"
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) c.accent else c.ink3,
        animationSpec = AdaptiveMotion.adaptiveTween(reduced, AdaptiveMotion.FAST_MS),
        label = "homeSearchIcon"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 52.dp)
                    .clip(RoundedCornerShape(AdaptiveRadius.search))
                    .background(bgColor)
                    .border(borderWidth, borderColor, RoundedCornerShape(AdaptiveRadius.search))
                    .padding(start = 16.dp, end = if (query.isNotEmpty()) 4.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(AdaptiveIcons.Search, null, tint = iconTint, modifier = Modifier.size(19.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "What do you want to do?",
                            style = AdaptiveType.body,
                            color = c.ink3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        state = queryState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = AdaptiveType.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        onKeyboardAction = {
                            val top = matches.firstOrNull()
                            if (top != null) {
                                onSubmitQuery(query)
                                focusManager.clearFocus(force = true)
                                onSelectMatch(top)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .semantics {
                                contentDescription = "Search what you want to do, such as make photo smaller or MP4 to MP3"
                            }
                    )
                }
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = if (reduced) fadeIn() else scaleIn(spring(dampingRatio = 0.78f, stiffness = 560f)) + fadeIn(),
                    exit = if (reduced) fadeOut() else scaleOut() + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { queryState.clearText() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AdaptiveIcons.Close, "Clear search", tint = c.ink2, modifier = Modifier.size(16.dp))
                    }
                }
            }

            AnimatedVisibility(visible = isActive) {
                Box(
                    modifier = Modifier
                        .sizeIn(minHeight = AdaptiveSpace.minTouch)
                        .clip(RoundedCornerShape(AdaptiveRadius.control))
                        .clickable {
                            queryState.clearText()
                            focusManager.clearFocus(force = true)
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1)
                }
            }
        }

        AnimatedVisibility(
            visible = isActive,
            enter = if (reduced) fadeIn() else expandVertically(AdaptiveMotion.adaptiveSpring(false)) + fadeIn(),
            exit = if (reduced) fadeOut() else shrinkVertically(AdaptiveMotion.adaptiveSpring(false)) + fadeOut()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(AdaptiveRadius.tile),
                color = c.surface,
                border = BorderStroke(1.dp, c.hairline)
            ) {
                if (query.isBlank()) {
                    Column(
                        modifier = Modifier.padding(AdaptiveSpace.cardPad),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (recentSearches.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("RECENT SEARCHES", style = AdaptiveType.section, color = c.ink3)
                                    Text(
                                        text = "Clear",
                                        style = AdaptiveType.labelStrong,
                                        color = c.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onClearRecentSearches)
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    recentSearches.forEach { term ->
                                        SuggestionPill(term, icon = AdaptiveIcons.History) {
                                            queryState.setTextAndPlaceCursorAtEnd(term)
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("POPULAR REQUESTS", style = AdaptiveType.section, color = c.ink3)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IntentSearchEngine.popularSuggestions.forEach { phrase ->
                                    SuggestionPill(phrase) {
                                        queryState.setTextAndPlaceCursorAtEnd(phrase)
                                    }
                                }
                            }
                        }
                    }
                } else if (matches.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AdaptiveSpace.cardPad)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No matching action found", style = AdaptiveType.title, color = c.ink)
                        Text(
                            "Try everyday phrases like \"make photo smaller\", \"combine PDFs\", or \"MP4 to MP3\".",
                            style = AdaptiveType.body,
                            color = c.ink2
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                    .background(c.surface2)
                                    .clickable { queryState.clearText() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Clear", style = AdaptiveType.labelStrong, color = c.ink)
                            }
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                    .background(c.accentSoft)
                                    .clickable {
                                        focusManager.clearFocus(force = true)
                                        queryState.clearText()
                                        onOpenAllTools()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Browse all tools", style = AdaptiveType.labelStrong, color = c.accent)
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        matches.forEachIndexed { idx, match ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = c.hairline,
                                    modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 60.dp)
                                    .clickable {
                                        onSubmitQuery(query)
                                        focusManager.clearFocus(force = true)
                                        queryState.clearText()
                                        onSelectMatch(match)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(match.toolId.category, toolIcon(match.toolId), size = 38.dp, iconSize = 18.dp, cornerRadius = 11.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(match.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(match.subtitle, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (match.matchHint != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(AdaptiveRadius.pill))
                                            .background(c.accentSoft)
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(match.matchHint, style = AdaptiveType.labelStrong, color = c.accent, maxLines = 1)
                                    }
                                } else {
                                    Icon(AdaptiveIcons.ChevronRight, null, tint = c.ink3, modifier = Modifier.size(16.dp))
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
private fun SuggestionPill(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    Row(
        modifier = Modifier
            .sizeIn(minHeight = 38.dp)
            .clip(RoundedCornerShape(AdaptiveRadius.pill))
            .background(c.surface2)
            .border(1.dp, c.hairline, RoundedCornerShape(AdaptiveRadius.pill))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = c.ink3, modifier = Modifier.size(14.dp))
        }
        Text(text, style = AdaptiveType.label, color = c.ink2, maxLines = 1)
    }
}

/**
 * Calm, unmistakable geometric folder-and-file emblem drawn with Canvas.
 * Lightweight (zero raster assets), crisp at every DPI, adapts to light & dark palettes.
 */
@Composable
private fun FileFolderEmblem(modifier: Modifier = Modifier) {
    val c = AdaptiveTheme.colors
    val paperFill = if (c.isDark) Color(0xFF282E3D) else Color(0xFFFFFFFF)
    val paperStroke = if (c.isDark) Color(0xFF3A4256) else Color(0xFFD5DAE5)
    val backTab = if (c.isDark) c.accent.copy(alpha = 0.28f) else c.accent.copy(alpha = 0.18f)
    val frontSheet = if (c.isDark) c.accent.copy(alpha = 0.88f) else c.accent

    Canvas(modifier = modifier.size(64.dp)) {
        val w = size.width
        val h = size.height

        // Back folder tab
        val backPath = Path().apply {
            moveTo(w * 0.08f, h * 0.28f)
            lineTo(w * 0.08f, h * 0.22f)
            quadraticTo(w * 0.08f, h * 0.14f, w * 0.16f, h * 0.14f)
            lineTo(w * 0.36f, h * 0.14f)
            quadraticTo(w * 0.42f, h * 0.14f, w * 0.46f, h * 0.22f)
            lineTo(w * 0.50f, h * 0.28f)
            lineTo(w * 0.84f, h * 0.28f)
            quadraticTo(w * 0.92f, h * 0.28f, w * 0.92f, h * 0.36f)
            lineTo(w * 0.92f, h * 0.78f)
            quadraticTo(w * 0.92f, h * 0.86f, w * 0.84f, h * 0.86f)
            lineTo(w * 0.16f, h * 0.86f)
            quadraticTo(w * 0.08f, h * 0.86f, w * 0.08f, h * 0.78f)
            close()
        }
        drawPath(backPath, color = backTab)

        // Inner file sheet peeking cleanly out
        drawRoundRect(
            color = paperFill,
            topLeft = Offset(w * 0.21f, h * 0.20f),
            size = Size(w * 0.58f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )
        drawRoundRect(
            color = paperStroke,
            topLeft = Offset(w * 0.21f, h * 0.20f),
            size = Size(w * 0.58f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
            style = Stroke(width = 1.4.dp.toPx())
        )
        // Minimal abstract line markers on sheet
        val lineColor = if (c.isDark) c.ink3.copy(alpha = 0.55f) else c.ink3.copy(alpha = 0.38f)
        drawLine(lineColor, Offset(w * 0.32f, h * 0.32f), Offset(w * 0.62f, h * 0.32f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(lineColor, Offset(w * 0.32f, h * 0.40f), Offset(w * 0.52f, h * 0.40f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)

        // Front rounded folder flap
        drawRoundRect(
            color = frontSheet,
            topLeft = Offset(w * 0.08f, h * 0.42f),
            size = Size(w * 0.84f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
        // Subtle tactile grip notch
        val notchColor = if (c.isDark) Color(0xFF101727).copy(alpha = 0.32f) else Color.White.copy(alpha = 0.38f)
        drawLine(notchColor, Offset(w * 0.40f, h * 0.65f), Offset(w * 0.60f, h * 0.65f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
fun FileSelectionHero(
    onBrowseFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    val heroInteraction = remember { MutableInteractionSource() }
    val btnInteraction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(heroInteraction, 0.988f)
            .clickable(
                interactionSource = heroInteraction,
                indication = androidx.compose.material3.ripple(bounded = true)
            ) {
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onBrowseFiles()
            }
            .semantics {
                role = Role.Button
                contentDescription = "Start here. Choose a file to find the right tools for it. Files never leave your device."
            },
        shape = RoundedCornerShape(AdaptiveRadius.hero),
        color = c.surface,
        border = BorderStroke(1.dp, c.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "START HERE",
                        style = AdaptiveType.section,
                        color = c.accent
                    )
                    Text(
                        text = "Choose a file",
                        style = AdaptiveType.heroTitle,
                        color = c.ink,
                        maxLines = 2
                    )
                    Text(
                        text = "We'll find the right tools for it.",
                        style = AdaptiveType.body,
                        color = c.ink2
                    )
                }
                FileFolderEmblem()
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 54.dp)
                        .pressScale(btnInteraction, 0.975f)
                        .clip(RoundedCornerShape(AdaptiveRadius.control))
                        .background(c.accent)
                        .clickable(
                            interactionSource = btnInteraction,
                            indication = androidx.compose.material3.ripple(bounded = true)
                        ) {
                            if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onBrowseFiles()
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(AdaptiveIcons.Plus, null, tint = c.accentInk, modifier = Modifier.size(19.dp))
                        Text(
                            text = "Browse files",
                            style = AdaptiveType.title.copy(fontWeight = FontWeight.SemiBold),
                            color = c.accentInk,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AdaptiveIcons.Shield, null, tint = c.ok, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Files never leave your device.",
                        style = AdaptiveType.label,
                        color = c.ink3
                    )
                }
            }
        }
    }
}

@Composable
fun InspectingFileSkeleton(modifier: Modifier = Modifier) {
    val c = AdaptiveTheme.colors
    val alpha = rememberSkeletonAlpha()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AdaptiveRadius.hero),
        color = c.surface,
        border = BorderStroke(1.dp, c.hairline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonBlock(modifier = Modifier.size(48.dp), height = 48.dp, cornerRadius = 14.dp, alpha = alpha)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.6f), height = 16.dp, alpha = alpha)
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.38f), height = 12.dp, alpha = alpha)
                }
            }
            Text("Checking your file\u2026", style = AdaptiveType.label, color = c.ink3)
            SkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 52.dp, cornerRadius = 14.dp, alpha = alpha)
            SkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 52.dp, cornerRadius = 14.dp, alpha = alpha)
        }
    }
}

@Composable
fun SelectedFilePanel(
    files: List<InputFileInfo>,
    recommendation: FileRecommendationResult,
    onAction: (RecommendedAction) -> Unit,
    onChangeFiles: () -> Unit,
    onClearFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    val lead = files.firstOrNull()
    val context = LocalContext.current
    var showMore by remember(files) { mutableStateOf(false) }

    val thumb by produceState<Bitmap?>(null, lead?.uriString, lead?.category, files.size) {
        value = if (files.size == 1 && lead != null && lead.category == FileCategory.IMAGE) {
            withContext(Dispatchers.IO) { decodeSampledUri(context, lead.uriString, 160) }
        } else null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(AdaptiveMotion.adaptiveSpring(AdaptiveTheme.reducedMotion)),
        shape = RoundedCornerShape(AdaptiveRadius.hero),
        color = c.surface,
        border = BorderStroke(1.dp, if (recommendation.isUnsupported || recommendation.isCorrupt) c.warn.copy(alpha = 0.45f) else c.accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Selected file header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.size(48.dp)) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb!!.asImageBitmap(),
                            contentDescription = "Selected image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        CategoryIconBadge(
                            category = lead?.category ?: FileCategory.ARCHIVE,
                            size = 48.dp,
                            iconSize = 22.dp,
                            cornerRadius = 14.dp
                        )
                    }
                    if (files.size > 1) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .sizeIn(minWidth = 20.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(c.accent)
                                .border(1.5.dp, c.surface, CircleShape)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = files.size.toString(),
                                style = AdaptiveType.labelStrong,
                                color = c.accentInk
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = recommendation.headline,
                        style = AdaptiveType.title,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = recommendation.subtitle,
                        style = AdaptiveType.tabular,
                        color = c.ink3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(AdaptiveSpace.minTouch)
                        .clip(CircleShape)
                        .clickable(onClick = onClearFiles)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Remove selected file"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(AdaptiveIcons.Close, null, tint = c.ink3, modifier = Modifier.size(18.dp))
                }
            }

            // Optional calm warning/unsupported/password callout
            if (recommendation.warningTitle != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (recommendation.isMixedBatch) c.surface2 else c.warnBg)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (recommendation.isPasswordProtected) AdaptiveIcons.Lock else if (recommendation.isMixedBatch) AdaptiveIcons.Info else AdaptiveIcons.Alert,
                            contentDescription = null,
                            tint = if (recommendation.isMixedBatch) c.ink2 else c.warn,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = recommendation.warningTitle,
                            style = AdaptiveType.bodyStrong,
                            color = if (recommendation.isMixedBatch) c.ink else c.warn
                        )
                    }
                    recommendation.warningMessage?.let {
                        Text(it, style = AdaptiveType.label, color = c.ink2)
                    }
                    recommendation.nextStep?.let {
                        Text(it, style = AdaptiveType.label, color = c.ink3)
                    }
                }
            }

            if (recommendation.primaryActions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "WHAT WOULD YOU LIKE TO DO?",
                        style = AdaptiveType.section,
                        color = c.ink3
                    )

                    recommendation.primaryActions.forEach { action ->
                        RecommendedActionRow(action, onClick = { onAction(action) })
                    }

                    if (recommendation.moreActions.isNotEmpty()) {
                        AnimatedVisibility(visible = showMore) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                recommendation.moreActions.forEach { action ->
                                    RecommendedActionRow(action, onClick = { onAction(action) })
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showMore = !showMore },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (showMore) "Show fewer options" else "Other tools for this file",
                                    style = AdaptiveType.labelStrong,
                                    color = c.ink2
                                )
                                Icon(
                                    imageVector = AdaptiveIcons.ChevronDown,
                                    contentDescription = null,
                                    tint = c.ink2,
                                    modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = if (showMore) 180f else 0f }
                                )
                            }
                        }
                    }
                }
            }

            // Secondary file management row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Original stays untouched",
                    style = AdaptiveType.label,
                    color = c.ink3
                )
                Text(
                    text = "Change file",
                    style = AdaptiveType.labelStrong,
                    color = c.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onChangeFiles)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun RecommendedActionRow(
    action: RecommendedAction,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val bg = if (action.isPrimary) c.accentSoft else c.surface2
    val border = if (action.isPrimary) c.accent.copy(alpha = 0.35f) else c.hairline
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 58.dp)
            .pressScale(interaction, 0.985f)
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(15.dp))
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryIconBadge(action.toolId.category, toolIcon(action.toolId), size = 36.dp, iconSize = 18.dp, cornerRadius = 11.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(action.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(action.subtitle, style = AdaptiveType.label, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = AdaptiveIcons.ChevronRight,
            contentDescription = null,
            tint = if (action.isPrimary) c.accent else c.ink3,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileSourceSheet(
    onDismiss: () -> Unit,
    onPickPhotosVideos: () -> Unit,
    onPickDocuments: () -> Unit,
    onPickMultiple: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AdaptiveSpace.screenH)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Choose files", style = AdaptiveType.titleLg, color = c.ink)
                Text("Files stay on your device — no extra permissions needed.", style = AdaptiveType.label, color = c.ink3)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AdaptiveRadius.tile))
                    .background(c.surface2)
                    .border(1.dp, c.hairline, RoundedCornerShape(AdaptiveRadius.tile))
            ) {
                SourceSheetRow(
                    icon = AdaptiveIcons.Image,
                    category = FileCategory.IMAGE,
                    title = "Photos and videos",
                    subtitle = "Pick from your gallery",
                    onClick = { onDismiss(); onPickPhotosVideos() }
                )
                HorizontalDivider(color = c.hairline, modifier = Modifier.padding(start = 68.dp, end = 16.dp))
                SourceSheetRow(
                    icon = AdaptiveIcons.Folder,
                    category = FileCategory.DOCUMENT,
                    title = "Documents and files",
                    subtitle = "PDFs, audio, text, ZIP & more",
                    onClick = { onDismiss(); onPickDocuments() }
                )
                HorizontalDivider(color = c.hairline, modifier = Modifier.padding(start = 68.dp, end = 16.dp))
                SourceSheetRow(
                    icon = AdaptiveIcons.Grid,
                    category = FileCategory.ARCHIVE,
                    title = "Select multiple files",
                    subtitle = "Process several files at once",
                    onClick = { onDismiss(); onPickMultiple() }
                )
            }
        }
    }
}

@Composable
private fun SourceSheetRow(
    icon: ImageVector,
    category: FileCategory,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CategoryIconBadge(category, icon, size = 40.dp, iconSize = 20.dp, cornerRadius = 12.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = AdaptiveType.title, color = c.ink, maxLines = 1)
            Text(subtitle, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(AdaptiveIcons.ChevronRight, null, tint = c.ink3, modifier = Modifier.size(18.dp))
    }
}

data class QuickActionCardData(
    val toolId: ToolId?, // null = "More tools"
    val title: String,
    val subtitle: String,
    val category: FileCategory?,
    val icon: ImageVector
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickActionCard(
    data: QuickActionCardData,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val c = AdaptiveTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val hapticsOn = AdaptiveTheme.hapticsEnabled

    Surface(
        modifier = modifier
            .sizeIn(minHeight = 116.dp)
            .pressScale(interaction, 0.968f)
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = {
                    if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = onLongClick?.let { cb ->
                    {
                        if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                }
            )
            .semantics {
                role = Role.Button
                contentDescription = "${data.title}. ${data.subtitle}"
            },
        shape = RoundedCornerShape(AdaptiveRadius.tile),
        color = c.surface,
        border = BorderStroke(1.dp, c.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AdaptiveSpace.cardPad),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (data.category != null) {
                CategoryIconBadge(
                    category = data.category,
                    icon = data.icon,
                    size = 40.dp,
                    iconSize = 20.dp,
                    cornerRadius = 12.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface2),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(data.icon, null, tint = c.ink2, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = data.title,
                    style = AdaptiveType.title,
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = data.subtitle,
                    style = AdaptiveType.label,
                    color = c.ink3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CompactRecentEmptyState(modifier: Modifier = Modifier) {
    val c = AdaptiveTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AdaptiveRadius.tile),
        color = c.surface,
        border = BorderStroke(1.dp, c.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface2),
                contentAlignment = Alignment.Center
            ) {
                Icon(AdaptiveIcons.Folder, null, tint = c.ink3, modifier = Modifier.size(19.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("No files yet.", style = AdaptiveType.title, color = c.ink)
                Text("Files you work on will appear here.", style = AdaptiveType.label, color = c.ink3)
            }
        }
    }
}

@Composable
fun RecentResultCard(
    job: JobRecord,
    onOpenResult: () -> Unit,
    onOpenFile: () -> Unit,
    onShareFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AdaptiveTheme.colors
    val leadOut = job.outputs.firstOrNull()
    val thumb by produceState<Bitmap?>(null, leadOut?.filePath, leadOut?.mimeType) {
        value = if (leadOut != null && leadOut.mimeType.startsWith("image/")) {
            withContext(Dispatchers.IO) { decodeSampledFile(leadOut.filePath, 144) }
        } else null
    }
    val actionLabel = remember(job.toolId) { HumanLabels.forTool(job.toolId).pastTenseTitle }
    val timeLabel = remember(job.finishedAtMs, job.createdAtMs) {
        HumanLabels.relativeTime(if (job.finishedAtMs > 0L) job.finishedAtMs else job.createdAtMs)
    }

    val isLarger = job.status == JobStatus.OUTPUT_LARGER
    val isPartial = job.status == JobStatus.PARTIAL_FAILURE
    val statusBg = if (isLarger || isPartial) c.warnBg else c.okBg
    val statusInk = if (isLarger || isPartial) c.warn else c.ok
    val statusIcon = if (isLarger || isPartial) AdaptiveIcons.Alert else AdaptiveIcons.Check
    val statusLabel = when {
        isPartial -> "${job.outputs.size} saved"
        isLarger -> "Larger"
        job.toolId == ToolId.ARCHIVE_EXTRACT -> "Extracted"
        job.toolId == ToolId.CHECKSUM_HASH -> "Verified"
        job.totalInputBytes > 0L && job.totalOutputBytes > 0L -> Formatters.deltaBadge(job.totalInputBytes, job.totalOutputBytes)
        else -> "Saved"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenResult)
            .semantics {
                contentDescription = "${job.title}, $actionLabel, $statusLabel"
            },
        shape = RoundedCornerShape(AdaptiveRadius.tile),
        color = c.surface,
        border = BorderStroke(1.dp, c.hairline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    CategoryIconBadge(job.category, toolIcon(job.toolId), size = 44.dp, iconSize = 20.dp, cornerRadius = 12.dp)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = job.title,
                        style = AdaptiveType.title,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (timeLabel.isNotEmpty()) "$actionLabel \u00B7 $timeLabel" else actionLabel,
                        style = AdaptiveType.label,
                        color = c.ink3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sizeText = when {
                        job.toolId == ToolId.ARCHIVE_EXTRACT || job.toolId == ToolId.CHECKSUM_HASH -> job.statusMessage
                        job.totalInputBytes > 0L && job.totalOutputBytes > 0L ->
                            "${Formatters.bytes(job.totalInputBytes)} \u2192 ${Formatters.bytes(job.totalOutputBytes)}"
                        else -> job.statusMessage
                    }
                    if (sizeText.isNotBlank()) {
                        Text(sizeText, style = AdaptiveType.tabular, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(AdaptiveRadius.pill))
                        .background(statusBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(statusIcon, null, tint = statusInk, modifier = Modifier.size(12.dp))
                    Text(statusLabel, style = AdaptiveType.tabular.copy(fontWeight = FontWeight.SemiBold), color = statusInk, maxLines = 1)
                }
            }

            if (leadOut != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InlineResultAction(
                        label = "Open",
                        icon = AdaptiveIcons.Open,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFile
                    )
                    InlineResultAction(
                        label = "Share",
                        icon = AdaptiveIcons.Share,
                        modifier = Modifier.weight(1f),
                        onClick = onShareFile
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineResultAction(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = AdaptiveTheme.colors
    Row(
        modifier = modifier
            .sizeIn(minHeight = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.hairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = c.ink, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = AdaptiveType.labelStrong, color = c.ink, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionsEditorSheet(
    pins: List<ToolId>,
    initialSlotIndex: Int,
    hasCustomPins: Boolean,
    onDismiss: () -> Unit,
    onSetSlot: (Int, ToolId) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onReset: () -> Unit
) {
    val c = AdaptiveTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickingSlotIndex by remember { mutableStateOf(initialSlotIndex) }
    val slotLabels = listOf("Shortcut 1", "Shortcut 2", "Shortcut 3", "Shortcut 4", "Shortcut 5")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AdaptiveSpace.screenH)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (pickingSlotIndex in 0..4) "Choose ${slotLabels[pickingSlotIndex]}" else "Customize shortcuts",
                        style = AdaptiveType.titleLg,
                        color = c.ink
                    )
                    Text(
                        text = if (pickingSlotIndex in 0..4) "Pick any supported tool" else {
                            if (hasCustomPins) "Your custom order is locked in" else "Tap any slot to customize, or reorder"
                        },
                        style = AdaptiveType.label,
                        color = c.ink3
                    )
                }
                Text(
                    text = if (pickingSlotIndex in 0..4) "Back" else "Reset",
                    style = AdaptiveType.labelStrong,
                    color = c.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (pickingSlotIndex in 0..4) pickingSlotIndex = -1
                            else onReset()
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (pickingSlotIndex !in 0..4) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AdaptiveRadius.tile))
                        .background(c.surface2)
                        .border(1.dp, c.hairline, RoundedCornerShape(AdaptiveRadius.tile))
                ) {
                    slotLabels.forEachIndexed { idx, slotLabel ->
                        val tool = pins.getOrElse(idx) { ToolId.entries[idx] }
                        val copy = HumanLabels.forTool(tool)
                        if (idx > 0) HorizontalDivider(color = c.hairline, modifier = Modifier.padding(start = 64.dp, end = 14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pickingSlotIndex = idx }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryIconBadge(tool.category, toolIcon(tool), size = 38.dp, iconSize = 18.dp, cornerRadius = 11.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(copy.title, style = AdaptiveType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(slotLabel, style = AdaptiveType.label, color = c.ink3)
                            }
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(c.surface)
                                        .clickable { onSwapSlots(idx, idx - 1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        AdaptiveIcons.ChevronDown,
                                        "Move up",
                                        tint = c.ink2,
                                        modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = 180f }
                                    )
                                }
                            }
                            if (idx < 4) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(c.surface)
                                        .clickable { onSwapSlots(idx, idx + 1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(AdaptiveIcons.ChevronDown, "Move down", tint = c.ink2, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val grouped = ToolId.entries.groupBy { it.category }
                    grouped.forEach { (cat, list) ->
                        item(key = "pick_${cat.name}") {
                            Text(cat.plural.uppercase(), style = AdaptiveType.section, color = c.ink3, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                        }
                        item(key = "pick_grp_${cat.name}") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(AdaptiveRadius.tile))
                                    .background(c.surface2)
                                    .border(1.dp, c.hairline, RoundedCornerShape(AdaptiveRadius.tile))
                            ) {
                                list.forEachIndexed { idx, t ->
                                    val copy = HumanLabels.forTool(t)
                                    val isCurrent = pins.getOrNull(pickingSlotIndex) == t
                                    if (idx > 0) HorizontalDivider(color = c.hairline, modifier = Modifier.padding(start = 60.dp, end = 14.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onSetSlot(pickingSlotIndex, t)
                                                pickingSlotIndex = -1
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CategoryIconBadge(t.category, toolIcon(t), size = 34.dp, iconSize = 17.dp, cornerRadius = 10.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(copy.title, style = AdaptiveType.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(copy.subtitle, style = AdaptiveType.label, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (isCurrent) {
                                            Icon(AdaptiveIcons.Check, "Selected", tint = c.accent, modifier = Modifier.size(18.dp))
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

private fun decodeSampledUri(context: android.content.Context, uriString: String, targetPx: Int): Bitmap? =
    runCatching {
        val uri = Uri.parse(uriString)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return@runCatching null
        var sample = 1
        while (maxSide / sample > targetPx) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()

private fun decodeSampledFile(path: String, targetPx: Int): Bitmap? =
    runCatching {
        val f = File(path)
        if (!f.exists()) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return@runCatching null
        var sample = 1
        while (maxSide / sample > targetPx) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
        BitmapFactory.decodeFile(path, opts)
    }.getOrNull()
