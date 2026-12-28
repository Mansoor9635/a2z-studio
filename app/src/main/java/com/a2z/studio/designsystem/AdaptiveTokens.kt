package com.a2z.studio.designsystem

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
    glass = Color(0xC7FFFFFF),
    glassRim = Color(0xEBFFFFFF),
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
    glass = Color(0xC4181C24),
    glassRim = Color(0x24FFFFFF),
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

/** 8dp spatial grid tokens (4dp micro step reserved for tight icon/text gaps). */
object AdaptiveSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val minTouch = 48.dp
    val dockBottomClearance = 104.dp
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

/** Expressive hierarchy with strict tabular numeral support for sizes, percentages & ETAs. */
object AdaptiveType {
    private val Family = FontFamily.SansSerif

    val heroMetric = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    )
    val display = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.75).sp
    )
    val titleLg = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    )
    val title = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp
    )
    val body = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
    val bodyStrong = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
    val label = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
    val labelStrong = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
    val section = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp
    )
    val metric = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    )
    val tabular = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
}

/** Fast, interruptible motion specs (150-300ms target, honoring reduced motion). */
object AdaptiveMotion {
    const val FAST_MS = 150
    const val STANDARD_MS = 220
    const val MORPH_MS = 260

    fun <T> adaptiveSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 520f)

    fun <T> adaptiveTween(reducedMotion: Boolean, ms: Int = STANDARD_MS): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else tween(durationMillis = ms)
}
