package com.a2z.studio.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class CategoryPalette(
    val ink: Color,
    val container: Color
)

@Immutable
data class AdaptiveColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val hairline: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val accent: Color,
    val accentInk: Color,
    val accentSoft: Color,
    val glass: Color,
    val glassRim: Color,
    val image: CategoryPalette,
    val video: CategoryPalette,
    val audio: CategoryPalette,
    val document: CategoryPalette,
    val archive: CategoryPalette,
    val ok: Color,
    val okBg: Color,
    val warn: Color,
    val warnBg: Color,
    val err: Color,
    val errBg: Color
)

val LightAdaptiveColors = AdaptiveColors(
    isDark = false,
    canvas = Color(0xFFF4F5F7),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFECEEF2),
    surface3 = Color(0xFFE3E6EC),
    hairline = Color(0x14111419),
    ink = Color(0xFF111419),
    ink2 = Color(0xFF4B5361),
    ink3 = Color(0xFF646D7C),
    accent = Color(0xFF1F5EFF),
    accentInk = Color(0xFFFFFFFF),
    accentSoft = Color(0x1A1F5EFF),
    glass = Color(0xF5FFFFFF),
    glassRim = Color(0x1C111419),
    image = CategoryPalette(ink = Color(0xFF0F766E), container = Color(0x1C0F766E)),
    video = CategoryPalette(ink = Color(0xFF1D4ED8), container = Color(0x1A1D4ED8)),
    audio = CategoryPalette(ink = Color(0xFF9A4A06), container = Color(0x1CB45309)),
    document = CategoryPalette(ink = Color(0xFFBE123C), container = Color(0x1ABE123C)),
    archive = CategoryPalette(ink = Color(0xFF3F6212), container = Color(0x1F4D7C0F)),
    ok = Color(0xFF047857),
    okBg = Color(0x1A047857),
    warn = Color(0xFF92400E),
    warnBg = Color(0x1FD97706),
    err = Color(0xFFB91C1C),
    errBg = Color(0x1AB91C1C)
)

val DarkAdaptiveColors = AdaptiveColors(
    isDark = true,
    canvas = Color(0xFF0D0F12),
    surface = Color(0xFF15181E),
    surface2 = Color(0xFF1E222B),
    surface3 = Color(0xFF272C37),
    hairline = Color(0x14FFFFFF),
    ink = Color(0xFFF2F4F8),
    ink2 = Color(0xFFB3BAC7),
    ink3 = Color(0xFF8D96A8),
    accent = Color(0xFF5C8BFF),
    accentInk = Color(0xFF071024),
    accentSoft = Color(0x295C8BFF),
    glass = Color(0xF2171B22),
    glassRim = Color(0x28FFFFFF),
    image = CategoryPalette(ink = Color(0xFF5EEAD4), container = Color(0x245EEAD4)),
    video = CategoryPalette(ink = Color(0xFF93C5FD), container = Color(0x2493C5FD)),
    audio = CategoryPalette(ink = Color(0xFFFCD34D), container = Color(0x24FCD34D)),
    document = CategoryPalette(ink = Color(0xFFFDA4AF), container = Color(0x24FDA4AF)),
    archive = CategoryPalette(ink = Color(0xFFBEF264), container = Color(0x21BEF264)),
    ok = Color(0xFF6EE7B7),
    okBg = Color(0x246EE7B7),
    warn = Color(0xFFFCD34D),
    warnBg = Color(0x24FCD34D),
    err = Color(0xFFFCA5A5),
    errBg = Color(0x24FCA5A5)
)

/** Unified 8dp spatial grid tokens used identically across every screen. */
object AdaptiveSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val minTouch = 48.dp

    // Canonical layout rhythm tokens
    val screenH = 16.dp
    val topPad = 12.dp
    val sectionGap = 20.dp
    val headerToBody = 8.dp
    val itemGap = 12.dp
    val cardPad = 16.dp
    val dockBottomClearance = 120.dp
    val sheetBottomClearance = 112.dp
    val plainBottomClearance = 36.dp
}

/** Adaptive Depth corner hierarchy. */
object AdaptiveRadius {
    val hero = 24.dp
    val tile = 20.dp
    val tileLg = 22.dp
    val control = 16.dp
    val chip = 14.dp
    val pill = 999.dp
}

/**
 * Balanced, even typography scale across the entire app.
 * PlatformTextStyle(includeFontPadding = false) + LineHeightStyle prevents uneven vertical
 * spacing or overlapping rows across OEM system fonts (vivo, Samsung, Pixel, Xiaomi).
 */
object AdaptiveType {
    private val Family = FontFamily.SansSerif
    private val Platform = PlatformTextStyle(includeFontPadding = false)
    private val HeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None
    )

    private fun style(
        sizeSp: Float,
        lineHeightSp: Float,
        weight: FontWeight,
        letterSpacingSp: Float = 0f,
        tabular: Boolean = false
    ) = TextStyle(
        fontFamily = Family,
        fontWeight = weight,
        fontSize = sizeSp.sp,
        lineHeight = lineHeightSp.sp,
        letterSpacing = letterSpacingSp.sp,
        fontFeatureSettings = if (tabular) "tnum" else null,
        platformStyle = Platform,
        lineHeightStyle = HeightStyle
    )

    val heroMetric = style(32f, 40f, FontWeight.Bold, -0.8f, tabular = true)
    val metric = style(22f, 30f, FontWeight.Bold, -0.4f, tabular = true)
    val display = style(24f, 32f, FontWeight.Bold, -0.5f)
    val titleLg = style(18f, 26f, FontWeight.Bold, -0.3f)
    val title = style(15f, 22f, FontWeight.SemiBold, -0.15f)
    val body = style(14f, 21f, FontWeight.Normal)
    val bodyStrong = style(14f, 21f, FontWeight.SemiBold)
    val label = style(12.5f, 18f, FontWeight.Medium)
    val labelStrong = style(12.5f, 18f, FontWeight.SemiBold)
    val section = style(12f, 18f, FontWeight.SemiBold, 0.7f)
    val tabular = style(12.5f, 18f, FontWeight.Medium, tabular = true)
}

/** Smooth high-refresh-rate motion curves (zero full-screen alpha flattening). */
object AdaptiveMotion {
    const val FAST_MS = 140
    const val STANDARD_MS = 220
    const val NAV_PUSH_MS = 220
    const val NAV_POP_MS = 190
    const val MORPH_MS = 240

    /** Flagship decelerating ease for 60/90/120/144Hz GPU slide transitions. */
    val FluidEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> adaptiveSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.86f, stiffness = 500f)

    fun <T> adaptiveTween(reducedMotion: Boolean, ms: Int = STANDARD_MS): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else tween(durationMillis = ms, easing = FluidEasing)

    fun navSlideSpec(reducedMotion: Boolean, ms: Int): FiniteAnimationSpec<IntOffset> =
        if (reducedMotion) snap() else tween(durationMillis = ms, easing = FluidEasing)
}
