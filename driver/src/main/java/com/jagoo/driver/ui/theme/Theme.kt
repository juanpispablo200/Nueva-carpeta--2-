package com.jagoo.driver.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat

private val LightColorScheme = lightColorScheme(
    primary = JagooInkBlack,
    onPrimary = JagooCardWhite,
    primaryContainer = JagooGreenLight,
    onPrimaryContainer = JagooInkBlack,
    secondary = JagooGreen,
    onSecondary = JagooInkBlack,
    secondaryContainer = JagooGreenLight,
    onSecondaryContainer = JagooInkBlack,
    tertiary = JagooYellow,
    onTertiary = JagooInkBlack,
    background = JagooBackground,
    surface = JagooCardWhite,
    onBackground = JagooTextPrimary,
    onSurface = JagooTextPrimary,
    outline = JagooBorderBlack
)

@Composable
fun JagooDriverTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            WindowInsetsControllerCompat(window, view).isAppearanceLightStatusBars = true
        }
    }

    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = AppTypography,
        content = content
    )
}
