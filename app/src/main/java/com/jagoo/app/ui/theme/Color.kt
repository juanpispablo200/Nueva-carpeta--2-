package com.jagoo.app.ui.theme

import androidx.compose.ui.graphics.Color

val JagooYellow = Color(0xFFFFD600)
val JagooYellowLight = Color(0xFFFFF176)
val JagooYellowBadge = Color(0xFFFFE082)

val JagooGreen = Color(0xFF0B5D2E)
val JagooGreenLight = Color(0xFFE8F5E9)
val JagooGreenSurface = Color(0xFF0B5D2E)
val JagooGreenIcon = Color(0xFF0B5D2E)

val JagooBackground = Color(0xFFF7F8FA)
val JagooCardWhite = Color(0xFFFFFFFF)

val JagooRed = Color(0xFFD32F2F)

val JagooTextPrimary = Color(0xFF1C211E)
val JagooTextSecondary = Color(0xFF666666)
val JagooTextGreen = Color(0xFF0B5D2E)
val JagooTextMuted = Color(0xFF5A5A5A)

val JagooDivider = Color(0xFFEAECEF)
val JagooSearchBackground = Color(0xFFFFFFFF)
val JagooIconBgYellow = Color(0xFFFFF59D)

// Tokens semánticos de estado
val JagooSuccess = Color(0xFF2E7D32)
val JagooWarning = Color(0xFFF9A825)
val JagooSuccessSurface = Color(0xFFE8F5E9)
val JagooWarningSurface = Color(0xFFFFF8E1)


// ── Tokens de profundidad y elevación ────────────────────────────────────────
val JagooSurface1    = Color(0xFFF7F8FA)   // fondo base
val JagooSurface2    = Color(0xFFEFF1F5)   // fondo elevado leve
val JagooCardShadow  = Color(0x14000000)   // sombra suave tarjetas
val JagooGreenDark   = Color(0xFF063D1E)   // verde muy oscuro (acentos premium)
val JagooTextOnDark  = Color(0xFFE8F5E9)   // texto claro sobre verde oscuro
val JagooOnline      = Color(0xFF00C853)   // estado en línea
val JagooOffline     = Color(0xFF78909C)   // estado desconectado
val JagooGoldBrush   = androidx.compose.ui.graphics.Brush.linearGradient(
    listOf(Color(0xFFFFE082), JagooYellow, Color(0xFFFFC107))
)
/** Degradado cálido de los encabezados: más profundidad que un amarillo plano. */
val JagooHeaderBrush: androidx.compose.ui.graphics.Brush = androidx.compose.ui.graphics.Brush.verticalGradient(
    listOf(Color(0xFFFFE566), JagooYellow, Color(0xFFFFC107))
)

