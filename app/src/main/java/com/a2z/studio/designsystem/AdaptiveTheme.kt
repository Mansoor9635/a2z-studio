package com.a2z.studio.designsystem

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.ThemeMode

val LocalAdaptiveColors = staticCompositionLocalOf { LightAdaptiveColors }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalShowTechnicalDetails = staticCompositionLocalOf { false }

object AdaptiveTheme {
    val colors: AdaptiveColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAdaptiveColors.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current

    val hapticsEnabled: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalHapticsEnabled.current

    val showTechnicalDetails: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalShowTechnicalDetails.current
}

fun AdaptiveColors.categoryPalette(category: FileCategory): CategoryPalette = when (category) {
    FileCategory.IMAGE -> image
    FileCategory.VIDEO -> video
    FileCategory.AUDIO -> audio
    FileCategory.DOCUMENT -> document
    FileCategory.ARCHIVE -> archive
}

@Composable
fun A2ZStudioTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    reducedMotionOverride: Boolean = false,
    hapticsEnabled: Boolean = true,
    showTechnicalDetails: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Dynamic Color overrides ONLY the single brand accent; solid tonal surfaces stay intact.
    val baseColors = if (useDark) DarkAdaptiveColors else LightAdaptiveColors
    val colors = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        baseColors.copy(
            accent = dyn.primary,
            accentInk = dyn.onPrimary,
            accentSoft = dyn.primary.copy(alpha = if (useDark) 0.22f else 0.12f)
        )
    } else {
        baseColors
    }

    val systemAnimatorScale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    val reducedMotion = reducedMotionOverride || systemAnimatorScale == 0f

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insets = WindowCompat.getInsetsController(window, view)
            val lightBars = colors.canvas.luminance() > 0.5f
            insets.isAppearanceLightStatusBars = lightBars
            insets.isAppearanceLightNavigationBars = lightBars
        }
    }

    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.accentInk,
            background = colors.canvas,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.ink2,
            outline = colors.hairline,
            error = colors.err
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.accentInk,
            background = colors.canvas,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.ink2,
            outline = colors.hairline,
            error = colors.err
        )
    }

    val typography = Typography(
        displaySmall = AdaptiveType.display,
        titleLarge = AdaptiveType.titleLg,
        titleMedium = AdaptiveType.title,
        bodyMedium = AdaptiveType.body,
        bodyLarge = AdaptiveType.bodyStrong,
        labelMedium = AdaptiveType.label,
        labelLarge = AdaptiveType.labelStrong
    )

    CompositionLocalProvider(
        LocalAdaptiveColors provides colors,
        LocalReducedMotion provides reducedMotion,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalShowTechnicalDetails provides showTechnicalDetails
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = typography,
            content = content
        )
    }
}
