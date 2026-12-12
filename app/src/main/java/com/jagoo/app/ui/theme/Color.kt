package com.jagoo.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.jagoo.core.ui.theme.JagooBrandPalette

val JagooYellow      = Color(JagooBrandPalette.YELLOW_HEX)
val JagooYellowStrong = Color(JagooBrandPalette.YELLOW_STRONG_HEX)
val JagooYellowLight = Color(JagooBrandPalette.YELLOW_HEX)
val JagooYellowBadge = Color(JagooBrandPalette.YELLOW_HEX)

val JagooGreen        = Color(JagooBrandPalette.GREEN_HEX)
val JagooGreenMid     = Color(JagooBrandPalette.GREEN_MID_HEX)
val JagooGreenLight   = Color(JagooBrandPalette.GREEN_SOFT_HEX)
val JagooGreenSurface = Color(JagooBrandPalette.GREEN_HEX)
val JagooGreenIcon    = Color(JagooBrandPalette.GREEN_HEX)

val JagooInkBlack     = Color(JagooBrandPalette.INK_BLACK_HEX)
val JagooBorderBlack  = Color(JagooBrandPalette.BORDER_BLACK_HEX)

val JagooBackground   = Color(JagooBrandPalette.BACKGROUND_HEX)
val JagooCardWhite    = Color(JagooBrandPalette.CARD_WHITE_HEX)

val JagooRed          = Color(JagooBrandPalette.RED_HEX)

val JagooTextPrimary   = Color(JagooBrandPalette.INK_BLACK_HEX)
val JagooTextSecondary = Color(JagooBrandPalette.TEXT_SECONDARY_HEX)
val JagooTextGreen     = Color(JagooBrandPalette.GREEN_DARK_HEX)
val JagooTextMuted     = Color(JagooBrandPalette.TEXT_MUTED_HEX)

val JagooDivider          = Color(JagooBrandPalette.DIVIDER_HEX)
val JagooSearchBackground = Color(JagooBrandPalette.CARD_WHITE_HEX)
val JagooIconBgYellow     = Color(JagooBrandPalette.SURFACE_SOFT_HEX)

// Tokens semánticos de estado (sin amarillos pastel)
val JagooSuccess        = Color(JagooBrandPalette.GREEN_HEX)
val JagooWarning        = Color(JagooBrandPalette.YELLOW_STRONG_HEX)
val JagooSuccessSurface = Color(JagooBrandPalette.GREEN_SOFT_HEX)
val JagooWarningSurface = Color(JagooBrandPalette.SURFACE_SOFT_HEX)

// Tokens de profundidad y elevación
val JagooSurface1    = Color(JagooBrandPalette.BACKGROUND_HEX)
val JagooSurface2    = Color(JagooBrandPalette.SURFACE_SOFT_HEX)
val JagooCardShadow  = Color(0x14000000)
val JagooGreenDark   = Color(JagooBrandPalette.GREEN_DARK_HEX)
val JagooTextOnDark  = Color(JagooBrandPalette.CARD_WHITE_HEX)
val JagooOnline      = Color(JagooBrandPalette.ONLINE_HEX)
val JagooOffline     = Color(JagooBrandPalette.OFFLINE_HEX)

val JagooGoldBrush = Brush.linearGradient(
    listOf(JagooYellow, JagooYellowStrong)
)

/** Cabecera oscura (#0F1A14 -> verde muy oscuro) con alto contraste para texto blanco. */
val JagooHeaderBrush: Brush = Brush.verticalGradient(
    listOf(JagooInkBlack, JagooGreenMid)
)
