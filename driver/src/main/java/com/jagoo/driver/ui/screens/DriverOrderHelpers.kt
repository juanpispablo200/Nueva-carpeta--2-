package com.jagoo.driver.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.driver.data.remote.DriverOrderDto
import com.jagoo.driver.ui.theme.JagooGreen
import com.jagoo.driver.ui.theme.JagooGreenLight
import com.jagoo.driver.ui.theme.JagooTextMuted
import com.jagoo.driver.ui.theme.JagooTextPrimary
import com.jagoo.driver.ui.theme.JagooTextSecondary
import com.jagoo.driver.ui.theme.JagooYellow
import com.jagoo.driver.ui.theme.PoppinsFontFamily
import com.jagoo.driver.ui.theme.HelveticaFontFamily
import java.util.Locale

@Composable
internal fun DeliveryStepper(status: String) {
    val steps = listOf(
        "picked_up" to "Recogido",
        "on_the_way" to "En camino",
        "delivered" to "Entregado"
    )
    val currentIdx = when (status) {
        "pending", "accepted", "preparing", "ready" -> -1
        "picked_up" -> 0
        "on_the_way" -> 1
        "delivered" -> 2
        else -> 0
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFECEEF2)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, (_, label) ->
                val done = idx <= currentIdx
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (done) JagooGreen else Color(0xFFEAECEF))
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (done) JagooYellow else Color.Transparent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        label,
                        fontFamily = HelveticaFontFamily,
                        fontWeight = if (done) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        color = if (done) JagooGreen else JagooTextMuted
                    )
                }
            }
        }
    }
}

@Composable
internal fun InfoRow(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(vertical = 2.dp).semantics(mergeDescendants = true) {}
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(34.dp).clip(CircleShape).background(JagooGreenLight)
        ) {
            Icon(icon, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, fontFamily = HelveticaFontFamily, fontSize = 10.sp, color = JagooTextSecondary)
            Text(value, fontFamily = HelveticaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = JagooTextPrimary)
        }
    }
}

internal fun gananciaTexto(p: DriverOrderDto): String =
    p.driverAmount?.let { "Envío $${String.format(Locale.US, "%.2f", it)}" } ?: "Envío por definir"

internal fun statusLabel(status: String) = when (status) {
    "pending"    -> "Pendiente"
    "accepted"   -> "Aceptado"
    "preparing"  -> "En preparación"
    "ready"      -> "Listo para recoger"
    "picked_up"  -> "Recogido"
    "on_the_way" -> "En camino"
    "delivered"  -> "Entregado"
    "cancelled"  -> "Cancelado"
    else         -> status
}

/** Etiqueta del tipo de negocio que ve el repartidor. */
internal fun businessTypeLabel(type: String) = when (type) {
    "tienda"    -> "🛒 Tienda"
    "farmacia"  -> "💊 Medicamentos"
    "licoreria" -> "🍷 Licorería"
    else        -> "🍽️ Restaurante"
}

internal fun nextAction(status: String): Pair<String?, String> = when (status) {
    "pending", "accepted", "preparing", "ready" -> "picked_up"  to "Ya recibí el pedido"
    "picked_up"  -> "on_the_way" to "En camino al cliente"
    "on_the_way" -> "delivered"  to "Ya llegué · Entregado"
    else         -> null to ""
}

internal fun openGoogleMapsDirections(
    context: Context,
    lat: Double?,
    lng: Double?,
    fallbackQuery: String
) {
    val destination = if (lat != null && lng != null) {
        "$lat,$lng"
    } else {
        Uri.encode(fallbackQuery)
    }
    val mapsUrl = "https://www.google.com/maps/dir/?api=1&destination=$destination&travelmode=driving"
    val mapsAppIntent = Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl)).apply {
        setPackage("com.google.android.apps.maps")
    }
    runCatching {
        context.startActivity(mapsAppIntent)
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl)))
        }
    }
}
