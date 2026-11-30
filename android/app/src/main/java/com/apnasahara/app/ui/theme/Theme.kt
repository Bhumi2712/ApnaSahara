package com.apnasahara.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = Saffron,
    onPrimary = White,
    primaryContainer = SaffronContainer,
    onPrimaryContainer = OnSaffronContainer,
    secondary = Teal,
    onSecondary = White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = OnTealContainer,
    tertiary = Orange,
    onTertiary = Black,
    tertiaryContainer = OrangeContainer,
    onTertiaryContainer = OnOrangeContainer,
    background = Cream,
    onBackground = DarkText,
    surface = CreamSurface,
    onSurface = DarkText,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = LightText,
    error = EmergencyRed,
    onError = White,
    errorContainer = EmergencyRedContainer,
    onErrorContainer = OnEmergencyRedContainer,
    outline = WarmOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = SaffronLight,
    onPrimary = OnSaffronContainer,
    primaryContainer = DarkSaffronContainer,
    onPrimaryContainer = SaffronContainer,
    secondary = LightTeal,
    onSecondary = OnTealContainer,
    secondaryContainer = DarkTealContainer,
    onSecondaryContainer = TealContainer,
    tertiary = Orange,
    onTertiary = Black,
    tertiaryContainer = OnOrangeContainer,
    onTertiaryContainer = OrangeContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    error = EmergencyRed,
    onError = White,
    errorContainer = EmergencyRedDark,
    onErrorContainer = EmergencyRedContainer,
    outline = DarkOnSurfaceVariant
)

@Composable
fun ApnaSaharaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = if (darkTheme) {
                    DarkSurface.toArgb()
                } else {
                    SaffronDark.toArgb()
                }
                window.navigationBarColor = colorScheme.surface.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ApnaSaharaTypography,
        content = content
    )
}
