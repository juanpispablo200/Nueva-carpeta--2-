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

val JagooGreen       = Color(0xFF0B5D2E)
val JagooGreenLight  = Color(0xFFE8F5E9)
val JagooGreenMid    = Color(0xFF1B7A42)   // verde medio para gradientes
val JagooGreenDark   = Color(0xFF063D1E)   // verde oscuro para fondos hero

// ── Superficie / fondo ───────────────────────────────────────────────────────
val JagooBackground  = Color(0xFFF4F5F7)
val JagooCardWhite   = Color(0xFFFFFFFF)
val JagooDarkSurface = Color(0xFF0F1E16)   // fondo oscuro hero (modo rider)
val JagooCardDark    = Color(0xFF1A2E20)   // tarjeta oscura sobre hero

// ── Estados ──────────────────────────────────────────────────────────────────
val JagooRed         = Color(0xFFD32F2F)
val JagooRedSoft     = Color(0xFFFFEBEE)
val JagooSuccess     = Color(0xFF2E7D32)
val JagooOnline      = Color(0xFF00C853)   // punto verde vivo "En línea"
val JagooOffline     = Color(0xFF78909C)   // gris azulado "Desconectado"

// ── Texto ────────────────────────────────────────────────────────────────────
val JagooTextPrimary   = Color(0xFF1C211E)
val JagooTextSecondary = Color(0xFF555F5A)
val JagooTextMuted     = Color(0xFF5A5A5A)
val JagooTextOnDark    = Color(0xFFE8F5E9)   // texto claro sobre fondo oscuro

// ── Shapes reutilizables ─────────────────────────────────────────────────────
val HeaderBottomShape  = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
val CardShape          = RoundedCornerShape(20.dp)
val PillShape          = CircleShape

// ── Brushes ──────────────────────────────────────────────────────────────────
/** Hero oscuro del rider: da sensación de profesionalismo nocturno. */
val JagooRiderHeroBrush: Brush = Brush.verticalGradient(
    listOf(JagooGreenDark, JagooGreen, JagooGreenMid)
)

/** Badge de ganancia con acento dorado. */
val JagooGoldBrush: Brush = Brush.linearGradient(
    listOf(Color(0xFFFFE082), JagooYellow, Color(0xFFFFC107))
)

/** Degradado cálido de encabezados del cliente. */
val JagooHeaderBrush: Brush = Brush.verticalGradient(
    listOf(Color(0xFFFFE566), JagooYellow, Color(0xFFFFC107))
)
