package com.jagoo.driver.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat

private val LightColorScheme = lightColorScheme(
    primary = JagooYellow,
    onPrimary = JagooTextPrimary,
    primaryContainer = JagooYellowBadge,
    secondary = JagooGreen,
    onSecondary = JagooCardWhite,
    secondaryContainer = JagooGreenLight,
    background = JagooBackground,
    surface = JagooCardWhite
)

@Composable
fun JagooDriverTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            // Íconos claros sobre el hero oscuro del rider
            WindowInsetsControllerCompat(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = AppTypography,
        content = content
    )
}
