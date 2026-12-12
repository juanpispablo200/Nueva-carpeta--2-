package com.jagoo.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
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
    onBackground = JagooTextPrimary,
    surface = JagooCardWhite,
    onSurface = JagooTextPrimary,
    outline = JagooBorderBlack,
    outlineVariant = JagooDivider,
    error = JagooRed,
    onError = JagooCardWhite
)

@Composable
fun JagooTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = LightColorScheme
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
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
