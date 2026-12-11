package com.jagoo.driver.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// ── Colores primarios Jagoo ──────────────────────────────────────────────────
val JagooYellow      = Color(0xFFFFD600)
val JagooYellowLight = Color(0xFFFFF176)
val JagooYellowBadge = Color(0xFFFFE082)
val JagooYellowDeep  = Color(0xFFF9A825)   // amarillo más profundo para contraste

val JagooGreen       = Color(0xFF00AF57)
val JagooGreenLight  = Color(0xFFE6F9EE)
val JagooGreenMid    = Color(0xFF009A4C)   // verde medio para gradientes
val JagooGreenDark   = Color(0xFF006B35)   // verde profundo para fondos hero y contraste

// ── Superficie / fondo ───────────────────────────────────────────────────────
val JagooBackground  = Color(0xFFF4F5F7)
val JagooCardWhite   = Color(0xFFFFFFFF)
val JagooDarkSurface = Color(0xFF006B35)   // fondo verde marca hero (modo rider)
val JagooCardDark    = Color(0xFF008A44)   // tarjeta verde sobre hero

// ── Estados ──────────────────────────────────────────────────────────────────
val JagooRed         = Color(0xFFD32F2F)
val JagooRedSoft     = Color(0xFFFFEBEE)
val JagooSuccess     = Color(0xFF00AF57)
val JagooOnline      = Color(0xFF00C853)   // punto verde vivo "En línea"
val JagooOffline     = Color(0xFF78909C)   // gris azulado "Desconectado"

// ── Texto ────────────────────────────────────────────────────────────────────
val JagooTextPrimary   = Color(0xFF1C211E)
val JagooTextSecondary = Color(0xFF555F5A)
val JagooTextMuted     = Color(0xFF5A5A5A)
val JagooTextOnDark    = Color(0xFFE6F9EE)   // texto claro sobre fondo verde

// ── Shapes reutilizables ─────────────────────────────────────────────────────
val HeaderBottomShape  = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
val CardShape          = RoundedCornerShape(20.dp)
val PillShape          = CircleShape

// ── Brushes ──────────────────────────────────────────────────────────────────
/** Hero verde marca del rider. */
val JagooRiderHeroBrush: Brush = Brush.verticalGradient(
    listOf(JagooGreen, JagooGreenMid, JagooGreenDark)
)

/** Badge de ganancia con acento dorado. */
val JagooGoldBrush: Brush = Brush.linearGradient(
    listOf(Color(0xFFFFE082), JagooYellow, Color(0xFFFFC107))
)

/** Degradado cálido de encabezados del cliente. */
val JagooHeaderBrush: Brush = Brush.verticalGradient(
    listOf(Color(0xFFFFE566), JagooYellow, Color(0xFFFFC107))
)
