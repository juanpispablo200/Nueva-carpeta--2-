package com.jagoo.app.ui.screens

import android.location.Location
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import com.jagoo.app.data.remote.SupabaseClient
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.CartViewModel
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.roundToInt

@Serializable
data class DriverLocationDto(
    val lat: Double? = null,
    val lng: Double? = null,
    @SerialName("location_updated_at") val updatedAt: String? = null,
    @SerialName("courier_name") val courierName: String? = null
)

/**
 * MapaTrackingScreen — muestra el mapa con la posición del repartidor en tiempo real,
 * ritmo de desplazamiento, indicador de señal viva y botón para centrar cámara.
 */
@Composable
fun MapaTrackingScreen(
    cartViewModel: CartViewModel,
    modifier: Modifier = Modifier
) {
    val activeOrder by cartViewModel.activeOrder.collectAsState()
    val orderId = activeOrder?.id

    var driverLatLng by remember { mutableStateOf<LatLng?>(null) }
    var previousPos by remember { mutableStateOf<LatLng?>(null) }
    var previousPingMs by remember { mutableStateOf<Long?>(null) }
    var lastPingMs by remember { mutableStateOf<Long?>(null) }
    var speedKmh by remember { mutableStateOf<Int?>(null) }
    var signalAgeSeconds by remember { mutableIntStateOf(0) }
    var courierName by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }

    val cameraState = rememberCameraPositionState()
    val markerState = rememberMarkerState()
    val scope = rememberCoroutineScope()

    fun applyLocationUpdate(newPos: LatLng) {
        val now = System.currentTimeMillis()
        val prev = previousPos
        val prevMs = previousPingMs
        if (prev != null && prevMs != null && now > prevMs) {
            val res = FloatArray(1)
            Location.distanceBetween(
                prev.latitude, prev.longitude,
                newPos.latitude, newPos.longitude,
                res
            )
            val dtSec = (now - prevMs) / 1000.0
            if (dtSec in 1.0..120.0) {
                val kmh = ((res[0] / dtSec) * 3.6).roundToInt()
                speedKmh = kmh.coerceIn(0, 110)
            }
        }
        previousPos = newPos
        previousPingMs = now
        lastPingMs = now
        signalAgeSeconds = 0
        driverLatLng = newPos
        markerState.position = newPos
    }

    // Reloj para mostrar antigüedad del último ping GPS
    LaunchedEffect(lastPingMs) {
        val pingAt = lastPingMs ?: return@LaunchedEffect
        while (true) {
            signalAgeSeconds = ((System.currentTimeMillis() - pingAt) / 1000L).toInt().coerceAtLeast(0)
            delay(5_000L)
        }
    }

    // Cargar ubicación inicial y suscribirse a cambios via Realtime
    LaunchedEffect(orderId) {
        if (orderId == null) return@LaunchedEffect
        val supabase = SupabaseClient.client

        try {
            val result = supabase.postgrest
                .rpc("get_driver_location", buildJsonObject {
                    put("p_order_id", orderId)
                })
                .decodeList<DriverLocationDto>()

            result.firstOrNull()?.let { loc ->
                if (loc.lat != null && loc.lng != null) {
                    val pos = LatLng(loc.lat, loc.lng)
                    courierName = loc.courierName ?: ""
                    applyLocationUpdate(pos)
                    cameraState.position = CameraPosition.fromLatLngZoom(pos, 15.5f)
                }
            }
        } catch (_: Exception) {}
        loading = false

        // Suscripción en tiempo real a driver_live_locations (con RLS: solo repartidor del pedido activo)
        try {
            val channel = supabase.realtime.channel("driver-live-$orderId")
            channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "driver_live_locations"
            }.onEach { action ->
                val rec = when (action) {
                    is PostgresAction.Insert -> action.record
                    is PostgresAction.Update -> action.record
                    else -> null
                } ?: return@onEach
                val lat = rec["lat"]?.toString()?.toDoubleOrNull()
                val lng = rec["lng"]?.toString()?.toDoubleOrNull()
                if (lat != null && lng != null) {
                    val newPos = LatLng(lat, lng)
                    applyLocationUpdate(newPos)
                    cameraState.position = CameraPosition.fromLatLngZoom(newPos, 15.5f)
                }
            }.launchIn(this)
            channel.subscribe()
        } catch (_: Exception) {}

        // Respaldo cada 15s por si el WebSocket se desconecta en internet lento
        while (true) {
            delay(15_000L)
            try {
                val result = supabase.postgrest
                    .rpc("get_driver_location", buildJsonObject {
                        put("p_order_id", orderId)
                    })
                    .decodeList<DriverLocationDto>()
                result.firstOrNull()?.let { loc ->
                    if (loc.lat != null && loc.lng != null) {
                        val pos = LatLng(loc.lat, loc.lng)
                        if (loc.courierName != null) courierName = loc.courierName
                        applyLocationUpdate(pos)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "gpsPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val movementLabel = when {
        driverLatLng == null -> "Esperando GPS"
        signalAgeSeconds >= 45 -> "Señal hace ${signalAgeSeconds / 60} min"
        speedKmh != null && speedKmh!! >= 3 -> "En movimiento · ~${speedKmh} km/h"
        speedKmh != null -> "En parada o tráfico"
        else -> "GPS en vivo"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Cabecera oscura (#0F1A14 -> #0D2619) con acento verde y chip en vivo
        Card(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = JagooInkBlack),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color(0xFF0F1A14), Color(0xFF0D2619))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.TwoWheeler,
                        contentDescription = null,
                        tint = JagooGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (courierName.isNotBlank())
                                "$courierName está en camino"
                            else
                                "Repartidor en camino",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = movementLabel,
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                if (driverLatLng != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(JagooGreen)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .alpha(if (signalAgeSeconds < 45) pulseAlpha else 1f)
                                .background(if (signalAgeSeconds < 45) JagooYellow else Color(0xFFFFB74D))
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (signalAgeSeconds < 45) "EN VIVO" else "PAUSADO",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Mapa
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        ) {
            if (loading) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.LightGray.copy(alpha = 0.3f))
                        .semantics { contentDescription = "Cargando mapa de seguimiento" },
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = JagooGreen, modifier = Modifier.size(32.dp))
                }
            } else if (driverLatLng == null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.LightGray.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🛵", fontSize = 36.sp, modifier = Modifier.clearAndSetSemantics {})
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Esperando que el repartidor\nactive su GPS",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 13.sp,
                            color = JagooTextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                GoogleMap(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = "Mapa con la ubicación en tiempo real del repartidor" },
                    cameraPositionState = cameraState,
                    properties = MapProperties(isMyLocationEnabled = false),
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = false,
                        scrollGesturesEnabled = true,
                        zoomGesturesEnabled = true
                    )
                ) {
                    Marker(
                        state = markerState,
                        title = courierName.ifBlank { "Repartidor" },
                        snippet = movementLabel,
                        icon = BitmapDescriptorFactory.defaultMarker(
                            BitmapDescriptorFactory.HUE_GREEN
                        )
                    )
                }

                // Botón flotante para volver a centrar en el repartidor
                driverLatLng?.let { pos ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clickable {
                                scope.launch {
                                    cameraState.animate(
                                        CameraUpdateFactory.newLatLngZoom(pos, 15.5f)
                                    )
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Centrar mapa en repartidor",
                                tint = JagooInkBlack,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Centrar",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = JagooInkBlack
                            )
                        }
                    }
                }
            }
        }
    }
}
