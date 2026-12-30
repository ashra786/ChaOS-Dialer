package com.hyperdial.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.hyperdial.app.data.util.AppLocalization
import com.hyperdial.app.data.util.LocalAppStrings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class HyperColors(
    val background: Color,
    val card: Color,
    val cardElevated: Color,
    val cardPressed: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val searchField: Color,
    val accentBlue: Color,
    val accentGreen: Color,
    val accentGreenContainer: Color,
    val accentRed: Color,
    val accentRedContainer: Color,
    val accentOrange: Color,
    val isDark: Boolean
)

private val DarkHyperColors = HyperColors(
    background = OledBlack,
    card = DarkCard,
    cardElevated = DarkCardElevated,
    cardPressed = DarkCardPressed,
    hairline = DarkHairline,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textTertiary = DarkTextTertiary,
    searchField = DarkSearchField,
    accentBlue = HyperBlue,
    accentGreen = HyperGreen,
    accentGreenContainer = HyperGreenSoft,
    accentRed = HyperRed,
    accentRedContainer = HyperRedSoft,
    accentOrange = HyperOrange,
    isDark = true
)

private val LightHyperColors = HyperColors(
    background = LightBackground,
    card = LightCard,
    cardElevated = LightCardElevated,
    cardPressed = LightCardPressed,
    hairline = LightHairline,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textTertiary = LightTextTertiary,
    searchField = LightSearchField,
    accentBlue = HyperBlue,
    accentGreen = HyperGreen,
    accentGreenContainer = Color(0xFFDDF7E4),
    accentRed = HyperRed,
    accentRedContainer = Color(0xFFFFE5E3),
    accentOrange = HyperOrange,
    isDark = false
)

val LocalHyperColors = staticCompositionLocalOf { DarkHyperColors }

object HyperTheme {
    val colors: HyperColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHyperColors.current
}

private val HyperDarkColorScheme = darkColorScheme(
    primary = HyperBlue,
    onPrimary = Color.White,
    secondary = HyperGreen,
    onSecondary = Color.White,
    tertiary = HyperOrange,
    background = OledBlack,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = DarkTextSecondary,
    error = HyperRed,
    onError = Color.White,
    outline = DarkHairline,
    outlineVariant = DarkHairline
)

private val HyperLightColorScheme = lightColorScheme(
    primary = HyperBlue,
    onPrimary = Color.White,
    secondary = HyperGreen,
    onSecondary = Color.White,
    tertiary = HyperOrange,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCardElevated,
    onSurfaceVariant = LightTextSecondary,
    error = HyperRed,
    onError = Color.White,
    outline = LightHairline,
    outlineVariant = LightHairline
)

val HyperDialShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HyperDialTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val hyperColors = if (darkTheme) DarkHyperColors else LightHyperColors
    val colorScheme = if (darkTheme) HyperDarkColorScheme else HyperLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val appLanguage by AppLocalization.currentLanguage.collectAsState()
    val appStrings = AppLocalization.stringsFor(appLanguage)

    CompositionLocalProvider(
        LocalHyperColors provides hyperColors,
        LocalAppStrings provides appStrings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HyperDialTypography,
            shapes = HyperDialShapes,
            content = content
        )
    }
}
