package com.jagoo.driver.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jagoo.core.ui.theme.JagooBrandPalette

// ── Colores primarios unificados Jagoo ──────────────────────────────────────
val JagooYellow       = Color(JagooBrandPalette.YELLOW_HEX)
val JagooYellowStrong = Color(JagooBrandPalette.YELLOW_STRONG_HEX)
val JagooYellowLight  = Color(JagooBrandPalette.YELLOW_HEX)
val JagooYellowBadge  = Color(JagooBrandPalette.YELLOW_HEX)
val JagooYellowDeep   = Color(JagooBrandPalette.YELLOW_STRONG_HEX)

val JagooGreen       = Color(JagooBrandPalette.GREEN_HEX)
val JagooGreenLight  = Color(JagooBrandPalette.GREEN_SOFT_HEX)
val JagooGreenMid    = Color(JagooBrandPalette.GREEN_MID_HEX)
val JagooGreenDark   = Color(JagooBrandPalette.GREEN_DARK_HEX)

val JagooInkBlack    = Color(JagooBrandPalette.INK_BLACK_HEX)
val JagooBorderBlack = Color(JagooBrandPalette.BORDER_BLACK_HEX)

// ── Superficie / fondo ───────────────────────────────────────────────────────
val JagooBackground  = Color(JagooBrandPalette.BACKGROUND_HEX)
val JagooCardWhite   = Color(JagooBrandPalette.CARD_WHITE_HEX)
val JagooDarkSurface = Color(JagooBrandPalette.GREEN_DARK_HEX)
val JagooCardDark    = Color(JagooBrandPalette.GREEN_MID_HEX)

// ── Estados ──────────────────────────────────────────────────────────────────
val JagooRed         = Color(JagooBrandPalette.RED_HEX)
val JagooRedSoft     = Color(JagooBrandPalette.RED_SOFT_HEX)
val JagooSuccess     = Color(JagooBrandPalette.GREEN_HEX)
val JagooOnline      = Color(JagooBrandPalette.ONLINE_HEX)
val JagooOffline     = Color(JagooBrandPalette.OFFLINE_HEX)

// ── Texto ────────────────────────────────────────────────────────────────────
val JagooTextPrimary   = Color(JagooBrandPalette.INK_BLACK_HEX)
val JagooTextSecondary = Color(JagooBrandPalette.TEXT_SECONDARY_HEX)
val JagooTextMuted     = Color(JagooBrandPalette.TEXT_MUTED_HEX)
val JagooTextOnDark    = Color(JagooBrandPalette.CARD_WHITE_HEX)

// ── Shapes reutilizables ─────────────────────────────────────────────────────
val HeaderBottomShape  = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
val CardShape          = RoundedCornerShape(16.dp)
val PillShape          = RoundedCornerShape(999.dp)

// ── Brushes ──────────────────────────────────────────────────────────────────
val JagooRiderHeroBrush: Brush = Brush.verticalGradient(
    listOf(JagooInkBlack, JagooGreenMid)
)

val JagooGoldBrush: Brush = Brush.linearGradient(
    listOf(JagooYellow, JagooYellowStrong)
)

val JagooHeaderBrush: Brush = Brush.verticalGradient(
    listOf(JagooInkBlack, JagooGreenMid)
)
