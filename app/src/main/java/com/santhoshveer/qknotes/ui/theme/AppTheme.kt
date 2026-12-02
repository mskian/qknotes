package com.santhoshveer.qknotes.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.santhoshveer.qknotes.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006A71),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8F0F3),
    onPrimaryContainer = Color(0xFF002022),
    secondary = Color(0xFF35597A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCEAF8),
    onSecondaryContainer = Color(0xFF092136),
    tertiary = Color(0xFF5B4BA8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEAE4FF),
    onTertiaryContainer = Color(0xFF190E4B),
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF101822),
    surface = Color(0xFFF7F9FC),
    onSurface = Color(0xFF101822),
    surfaceVariant = Color(0xFFDAE3EE),
    onSurfaceVariant = Color(0xFF3E4B5B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF3F8),
    surfaceContainer = Color(0xFFE8EEF5),
    surfaceContainerHigh = Color(0xFFDFE7F0),
    surfaceContainerHighest = Color(0xFFD5E0EC),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFC0CDDB),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5CE2E8),
    onPrimary = Color(0xFF00363A),
    primaryContainer = Color(0xFF0C4E54),
    onPrimaryContainer = Color(0xFFCCF4F7),
    secondary = Color(0xFFA6CBEB),
    onSecondary = Color(0xFF0D2F4A),
    secondaryContainer = Color(0xFF214461),
    onSecondaryContainer = Color(0xFFD8E9F9),
    tertiary = Color(0xFFCBBFFF),
    onTertiary = Color(0xFF2B1F6E),
    tertiaryContainer = Color(0xFF43368A),
    onTertiaryContainer = Color(0xFFE8E2FF),
    background = Color(0xFF0C1117),
    onBackground = Color(0xFFEDF3FA),
    surface = Color(0xFF0C1117),
    onSurface = Color(0xFFEDF3FA),
    surfaceVariant = Color(0xFF313E4E),
    onSurfaceVariant = Color(0xFFBAC8D8),
    surfaceContainerLowest = Color(0xFF080B10),
    surfaceContainerLow = Color(0xFF141C26),
    surfaceContainer = Color(0xFF1B2431),
    surfaceContainerHigh = Color(0xFF222E3E),
    surfaceContainerHighest = Color(0xFF2B394C),
    outline = Color(0xFF8496AA),
    outlineVariant = Color(0xFF3A495C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D24),
    onErrorContainer = Color(0xFFFFDAD6)
)

private fun ColorScheme.enhanceDynamicLight(): ColorScheme {
    val pureWhite = Color(0xFFFFFFFF)
    val crispPaper = lerp(background, Color(0xFFF8FAFC), 0.50f)
    val deepInk = Color(0xFF0F1720)
    return copy(
        primary = lerp(primary, deepInk, 0.08f),
        primaryContainer = lerp(primaryContainer, pureWhite, 0.32f),
        onPrimaryContainer = lerp(onPrimaryContainer, deepInk, 0.45f),
        secondaryContainer = lerp(secondaryContainer, pureWhite, 0.30f),
        onSecondaryContainer = lerp(onSecondaryContainer, deepInk, 0.40f),
        tertiaryContainer = lerp(tertiaryContainer, pureWhite, 0.32f),
        onTertiaryContainer = lerp(onTertiaryContainer, deepInk, 0.40f),
        background = crispPaper,
        onBackground = lerp(onBackground, deepInk, 0.45f),
        surface = crispPaper,
        onSurface = lerp(onSurface, deepInk, 0.45f),
        onSurfaceVariant = lerp(onSurfaceVariant, Color(0xFF334155), 0.35f),
        surfaceContainerLowest = pureWhite,
        surfaceContainerLow = lerp(surfaceContainerLow, Color(0xFFF0F4F8), 0.42f),
        surfaceContainer = lerp(surfaceContainer, Color(0xFFE7EDF4), 0.38f),
        surfaceContainerHigh = lerp(surfaceContainerHigh, Color(0xFFDEE6F0), 0.34f),
        surfaceContainerHighest = lerp(surfaceContainerHighest, Color(0xFFD3DFEB), 0.30f),
        outline = lerp(outline, Color(0xFF5B6B7D), 0.25f),
        outlineVariant = lerp(outlineVariant, Color(0xFFBAC7D6), 0.35f)
    )
}

private fun ColorScheme.enhanceDynamicDark(): ColorScheme {
    val obsidianCanvas = lerp(background, Color(0xFF0D1117), 0.45f)
    val softIce = Color(0xFFF0F5FA)
    return copy(
        primary = lerp(primary, Color.White, 0.08f),
        primaryContainer = lerp(primaryContainer, primary, 0.12f),
        onPrimaryContainer = lerp(onPrimaryContainer, Color.White, 0.30f),
        secondaryContainer = lerp(secondaryContainer, secondary, 0.08f),
        onSecondaryContainer = lerp(onSecondaryContainer, Color.White, 0.25f),
        tertiaryContainer = lerp(tertiaryContainer, tertiary, 0.08f),
        onTertiaryContainer = lerp(onTertiaryContainer, Color.White, 0.25f),
        background = obsidianCanvas,
        onBackground = lerp(onBackground, softIce, 0.38f),
        surface = obsidianCanvas,
        onSurface = lerp(onSurface, softIce, 0.38f),
        onSurfaceVariant = lerp(onSurfaceVariant, Color(0xFFCBD5E1), 0.30f),
        surfaceContainerLowest = lerp(surfaceContainerLowest, Color(0xFF080B10), 0.55f),
        surfaceContainerLow = lerp(surfaceContainerLow, Color(0xFF151C25), 0.35f),
        surfaceContainer = lerp(surfaceContainer, Color(0xFF1C2532), 0.32f),
        surfaceContainerHigh = lerp(surfaceContainerHigh, Color(0xFF243040), 0.28f),
        surfaceContainerHighest = lerp(surfaceContainerHighest, Color(0xFF2D3B4F), 0.25f),
        outline = lerp(outline, Color(0xFF94A3B8), 0.22f),
        outlineVariant = lerp(outlineVariant, Color(0xFF3E4E63), 0.32f)
    )
}

private fun ColorScheme.toEnhancedAmoled(isDynamic: Boolean): ColorScheme {
    val tintSource = primary
    val tintWeight = if (isDynamic) 0.065f else 0.025f
    val borderTintWeight = if (isDynamic) 0.16f else 0.08f

    return copy(
        primary = lerp(primary, Color.White, 0.10f),
        primaryContainer = lerp(primaryContainer, Color(0xFF0D141B), 0.12f),
        onPrimaryContainer = lerp(onPrimaryContainer, Color.White, 0.32f),
        onSecondaryContainer = lerp(onSecondaryContainer, Color.White, 0.25f),
        background = Color(0xFF000000),
        onBackground = Color(0xFFF3F7FC),
        surface = Color(0xFF000000),
        onSurface = Color(0xFFF3F7FC),
        onSurfaceVariant = Color(0xFFC5D2E0),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = lerp(Color(0xFF0E1218), tintSource, tintWeight),
        surfaceContainer = lerp(Color(0xFF151C24), tintSource, tintWeight * 1.15f),
        surfaceContainerHigh = lerp(Color(0xFF1D2632), tintSource, tintWeight * 1.25f),
        surfaceContainerHighest = lerp(Color(0xFF273342), tintSource, tintWeight * 1.35f),
        outline = lerp(Color(0xFF8B9BB0), tintSource, borderTintWeight),
        outlineVariant = lerp(Color(0xFF334154), tintSource, borderTintWeight)
    )
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 260, easing = FastOutSlowInEasing)

    val primary by animateColorAsState(target.primary, spec, label = "c_primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "c_onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "c_primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "c_onPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, spec, label = "c_secondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "c_secondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "c_onSecondaryContainer")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "c_tertiary")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, spec, label = "c_tertiaryContainer")
    val background by animateColorAsState(target.background, spec, label = "c_background")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "c_onBackground")
    val surface by animateColorAsState(target.surface, spec, label = "c_surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "c_onSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "c_surfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "c_onSurfaceVariant")
    val surfaceContainerLowest by animateColorAsState(target.surfaceContainerLowest, spec, label = "c_surfLowest")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, spec, label = "c_surfLow")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "c_surf")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "c_surfHigh")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, spec, label = "c_surfHighest")
    val outline by animateColorAsState(target.outline, spec, label = "c_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "c_outlineVariant")
    val error by animateColorAsState(target.error, spec, label = "c_error")
    val errorContainer by animateColorAsState(target.errorContainer, spec, label = "c_errorContainer")
    val onErrorContainer by animateColorAsState(target.onErrorContainer, spec, label = "c_onErrorContainer")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        tertiaryContainer = tertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer
    )
}

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val ExpressiveTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.25).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun QKnotesTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val context = LocalContext.current

    val isDynamicActive = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val targetScheme = when {
        isDynamicActive -> {
            val enhanced = if (useDark) {
                dynamicDarkColorScheme(context).enhanceDynamicDark()
            } else {
                dynamicLightColorScheme(context).enhanceDynamicLight()
            }
            if (themeMode == ThemeMode.AMOLED) enhanced.toEnhancedAmoled(isDynamic = true) else enhanced
        }
        themeMode == ThemeMode.AMOLED -> DarkColorScheme.toEnhancedAmoled(isDynamic = false)
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val animatedScheme = animateColorScheme(targetScheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !useDark
            insets.isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = animatedScheme,
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        content = content
    )
}
