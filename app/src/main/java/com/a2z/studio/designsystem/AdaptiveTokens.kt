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
    val searchSurface: Color,
    val hairline: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val inkDisabled: Color,
    val accent: Color,
    val accentInk: Color,
    val accentSoft: Color,
    val selectedBg: Color,
    val pressedBg: Color,
    val focusRing: Color,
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
    canvas = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFECEEF3),
    surface3 = Color(0xFFE2E5EC),
    searchSurface = Color(0xFFECEEF3),
    hairline = Color(0xFFE2E5EC),
    ink = Color(0xFF14171F),
    ink2 = Color(0xFF4B5262),
    ink3 = Color(0xFF606879),
    inkDisabled = Color(0xFF98A0B0),
    accent = Color(0xFF2F54B8),
    accentInk = Color(0xFFFFFFFF),
    accentSoft = Color(0x182F54B8),
    selectedBg = Color(0x142F54B8),
    pressedBg = Color(0x0D14171F),
    focusRing = Color(0xFF2F54B8),
    glass = Color(0xF5FFFFFF),
    glassRim = Color(0x1814171F),
    image = CategoryPalette(ink = Color(0xFF0E7565), container = Color(0x170E7565)),
    video = CategoryPalette(ink = Color(0xFF2F54B8), container = Color(0x162F54B8)),
    audio = CategoryPalette(ink = Color(0xFF6443B5), container = Color(0x166443B5)),
    document = CategoryPalette(ink = Color(0xFFB4284E), container = Color(0x16B4284E)),
    archive = CategoryPalette(ink = Color(0xFF4A6F18), container = Color(0x184A6F18)),
    ok = Color(0xFF087451),
    okBg = Color(0x17087451),
    warn = Color(0xFF8F4E08),
    warnBg = Color(0x1FD98A1A),
    err = Color(0xFFB4232E),
    errBg = Color(0x18B4232E)
)

val DarkAdaptiveColors = AdaptiveColors(
    isDark = true,
    canvas = Color(0xFF101114),
    surface = Color(0xFF171A21),
    surface2 = Color(0xFF222633),
    surface3 = Color(0xFF282C36),
    searchSurface = Color(0xFF222633),
    hairline = Color(0xFF292D36),
    ink = Color(0xFFF4F6FA),
    ink2 = Color(0xFFA0A6B4),
    ink3 = Color(0xFF8C93A3),
    inkDisabled = Color(0xFF5D6475),
    accent = Color(0xFFB3C8FA),
    accentInk = Color(0xFF101727),
    accentSoft = Color(0x24B3C8FA),
    selectedBg = Color(0x1FB3C8FA),
    pressedBg = Color(0x14FFFFFF),
    focusRing = Color(0xFFB3C8FA),
    glass = Color(0xF0171A21),
    glassRim = Color(0xFF2E3340),
    image = CategoryPalette(ink = Color(0xFF5CD5BC), container = Color(0x1F5CD5BC)),
    video = CategoryPalette(ink = Color(0xFFB3C8FA), container = Color(0x20B3C8FA)),
    audio = CategoryPalette(ink = Color(0xFFC4B5FD), container = Color(0x20C4B5FD)),
    document = CategoryPalette(ink = Color(0xFFEE7884), container = Color(0x20EE7884)),
    archive = CategoryPalette(ink = Color(0xFFC7E88A), container = Color(0x1EC7E88A)),
    ok = Color(0xFF5CD5BC),
    okBg = Color(0x1F5CD5BC),
    warn = Color(0xFFE6B35C),
    warnBg = Color(0x20E6B35C),
    err = Color(0xFFEE7884),
    errBg = Color(0x20EE7884)
)

/** Unified 4dp/8dp spatial grid tokens used identically across every screen. */
object AdaptiveSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val minTouch = 48.dp

    // Canonical layout rhythm tokens
    val screenH = 20.dp
    val topPad = 12.dp
    val sectionGap = 24.dp
    val headerToBody = 12.dp
    val itemGap = 12.dp
    val cardPad = 16.dp
    val dockBottomClearance = 118.dp
    val sheetBottomClearance = 112.dp
    val plainBottomClearance = 36.dp
}

/** Adaptive Depth corner hierarchy. */
object AdaptiveRadius {
    val hero = 24.dp
    val tile = 20.dp
    val tileLg = 22.dp
    val search = 20.dp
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
    val heroTitle = style(28f, 34f, FontWeight.Bold, -0.6f)
    val metric = style(22f, 30f, FontWeight.Bold, -0.4f, tabular = true)
    val display = style(26f, 32f, FontWeight.SemiBold, -0.5f)
    val sectionTitle = style(18f, 24f, FontWeight.SemiBold, -0.25f)
    val titleLg = style(18f, 25f, FontWeight.SemiBold, -0.25f)
    val title = style(15.5f, 21f, FontWeight.SemiBold, -0.15f)
    val body = style(14.5f, 21f, FontWeight.Normal)
    val bodyStrong = style(14.5f, 21f, FontWeight.SemiBold)
    val label = style(13f, 18f, FontWeight.Medium)
    val labelStrong = style(13f, 18f, FontWeight.SemiBold)
    val navLabel = style(12f, 16f, FontWeight.Medium)
    val section = style(12f, 17f, FontWeight.SemiBold, 0.7f)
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
