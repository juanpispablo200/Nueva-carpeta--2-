package com.jagoo.driver.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.jagoo.driver.ui.theme.JagooYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun DriverLiveGoogleMap(
    recenterTrigger: Int = 0,
    destinationTitle: String? = null,
    destinationAddress: String? = null,
    customerLat: Double? = null,
    customerLng: Double? = null,
    customerReference: String? = null,
    businessLat: Double? = null,
    businessLng: Double? = null,
    businessTitle: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lojaCenter = remember { LatLng(-3.99313, -79.20422) }
    val hasLocationPermission = remember(context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(lojaCenter, 14.5f)
    }
    var destinationLatLng by remember { mutableStateOf<LatLng?>(null) }

    LaunchedEffect(hasLocationPermission, recenterTrigger) {
        if (!hasLocationPermission) return@LaunchedEffect
        try {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            fused.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    val target = LatLng(loc.latitude, loc.longitude)
                    cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(target, 15.8f))
                }
            }
        } catch (_: SecurityException) {
            // Permiso revocado en tiempo de ejecución
        } catch (_: Exception) {
            // Mantiene el centro por defecto en Loja
        }
    }

    LaunchedEffect(customerLat, customerLng, destinationAddress) {
        if (customerLat != null && customerLng != null) {
            destinationLatLng = LatLng(customerLat, customerLng)
            return@LaunchedEffect
        }
        val query = destinationAddress?.takeIf { it.isNotBlank() }
        if (query == null) {
            destinationLatLng = null
            return@LaunchedEffect
        }
        destinationLatLng = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                val matches = Geocoder(context, Locale("es", "EC")).getFromLocationName(query, 1)
                matches?.firstOrNull()?.let { LatLng(it.latitude, it.longitude) }
            }.getOrNull()
        }
    }

    val businessLatLng = remember(businessLat, businessLng) {
        if (businessLat != null && businessLng != null) LatLng(businessLat, businessLng) else null
    }

    GoogleMap(
        modifier = modifier.semantics {
            contentDescription = "Mapa real de entregas de Jagoo Rider"
        },
        cameraPositionState = cameraPositionState,
        properties = MapProperties(
            isMyLocationEnabled = hasLocationPermission
        ),
        uiSettings = MapUiSettings(
            myLocationButtonEnabled = false,
            zoomControlsEnabled = false,
            compassEnabled = false,
            mapToolbarEnabled = false
        )
    ) {
        businessLatLng?.let { bizPos ->
            Marker(
                state = MarkerState(position = bizPos),
                title = businessTitle ?: "Negocio",
                snippet = "Punto de recogida"
            )
        }
        destinationLatLng?.let { target ->
            val snippetText = listOfNotNull(
                customerReference?.takeIf { it.isNotBlank() }?.let { "Ref: $it" },
                destinationAddress?.takeIf { it.isNotBlank() }
            ).joinToString(" · ").ifBlank { "Punto exacto de entrega" }
            Marker(
                state = MarkerState(position = target),
                title = destinationTitle ?: "Entrega al cliente",
                snippet = snippetText
            )
        }
    }
}

@Composable
internal fun DriverRouteMapCanvas(
    showRoute: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .background(Color(0xFFECF1ED))
            .semantics {
                contentDescription = if (showRoute) {
                    "Mapa de ruta activa entre el comercio y el cliente"
                } else {
                    "Mapa de zona de entregas"
                }
            }
    ) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            color = Color(0xFFD9E9DC),
            topLeft = Offset(w * 0.04f, h * 0.28f),
            size = Size(w * 0.30f, h * 0.14f),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = Color(0xFFD9E9DC),
            topLeft = Offset(w * 0.56f, h * 0.30f),
            size = Size(w * 0.38f, h * 0.12f),
            cornerRadius = CornerRadius(24f, 24f)
        )

        drawLine(
            color = Color(0xFFD0E3F0),
            start = Offset(0f, h * 0.17f),
            end = Offset(w, h * 0.14f),
            strokeWidth = 42f,
            cap = StrokeCap.Round
        )

        val roadColor = Color.White
        listOf(0.18f, 0.45f, 0.74f).forEach { rx ->
            drawLine(roadColor, Offset(w * rx, 0f), Offset(w * rx, h * 0.65f), strokeWidth = 18f)
        }
        listOf(0.22f, 0.38f, 0.50f).forEach { ry ->
            drawLine(roadColor, Offset(0f, h * ry), Offset(w, h * ry), strokeWidth = 16f)
        }

        val driverPos = Offset(w * 0.18f, h * 0.38f)
        drawCircle(Color(0xFF2563EB).copy(alpha = 0.22f), radius = 34f, center = driverPos)
        drawCircle(Color.White, radius = 18f, center = driverPos)
        drawCircle(Color(0xFF2563EB), radius = 12f, center = driverPos)

        if (showRoute) {
            val pickupPos = Offset(w * 0.45f, h * 0.24f)
            val corner1 = Offset(w * 0.45f, h * 0.38f)
            val corner2 = Offset(w * 0.74f, h * 0.24f)
            val dropoffPos = Offset(w * 0.74f, h * 0.12f)

            drawLine(Color(0xFF0B4624), driverPos, corner1, strokeWidth = 9f, cap = StrokeCap.Round)
            drawLine(Color(0xFF0B4624), corner1, pickupPos, strokeWidth = 9f, cap = StrokeCap.Round)

            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 18f), 0f)
            drawLine(Color(0xFF0B4624), pickupPos, corner2, strokeWidth = 8f, cap = StrokeCap.Round, pathEffect = dash)
            drawLine(Color(0xFF0B4624), corner2, dropoffPos, strokeWidth = 8f, cap = StrokeCap.Round, pathEffect = dash)

            drawCircle(Color.White, radius = 22f, center = pickupPos)
            drawCircle(Color(0xFF0B4624), radius = 18f, center = pickupPos)
            drawCircle(JagooYellow, radius = 7f, center = pickupPos)

            drawRoundRect(
                color = Color(0xFF0B4624),
                topLeft = Offset(dropoffPos.x - 22f, dropoffPos.y - 22f),
                size = Size(44f, 44f),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = JagooYellow,
                topLeft = Offset(dropoffPos.x - 17f, dropoffPos.y - 17f),
                size = Size(34f, 34f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawCircle(Color(0xFF0B4624), radius = 5f, center = dropoffPos)
        }
    }
}
