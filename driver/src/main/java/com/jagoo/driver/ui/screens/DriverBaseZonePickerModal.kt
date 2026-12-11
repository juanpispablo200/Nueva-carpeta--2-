package com.jagoo.driver.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import com.jagoo.driver.ui.theme.JagooYellow
import com.jagoo.driver.ui.theme.PoppinsFontFamily
import com.jagoo.driver.ui.theme.HelveticaFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun DriverBaseZonePickerModal(
    onDismiss: () -> Unit,
    onConfirm: (label: String, lat: Double, lng: Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lojaCenter = remember { LatLng(-3.9931, -79.2042) }
    val hasLocationPermission = remember(context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(lojaCenter, 15f)
    }
    var selectedLatLng by remember { mutableStateOf(lojaCenter) }
    var zoneLabel by remember { mutableStateOf("Loja, Ecuador") }
    var loadingLabel by remember { mutableStateOf(false) }

    fun recenterGps() {
        if (!hasLocationPermission) return
        runCatching {
            LocationServices.getFusedLocationProviderClient(context).lastLocation
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        val pos = LatLng(loc.latitude, loc.longitude)
                        scope.launch {
                            cameraState.animate(CameraUpdateFactory.newLatLngZoom(pos, 16f), 450)
                        }
                    }
                }
        }
    }

    LaunchedEffect(Unit) { recenterGps() }

    LaunchedEffect(cameraState.isMoving) {
        if (!cameraState.isMoving) {
            val target = cameraState.position.target
            selectedLatLng = target
            loadingLabel = true
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    Geocoder(context, Locale("es", "EC"))
                        .getFromLocation(target.latitude, target.longitude, 1)
                        ?.firstOrNull()
                        ?.let { addr ->
                            listOfNotNull(
                                addr.thoroughfare?.takeIf { it.isNotBlank() && !it.contains("+") },
                                addr.subLocality?.takeIf { it.isNotBlank() && !it.contains("+") },
                                addr.locality?.takeIf { it.isNotBlank() }
                            ).distinct().joinToString(", ")
                                .ifBlank { addr.getAddressLine(0)?.replace(Regex("^[A-Z0-9]{4}\\+[A-Z0-9]{2,3},?\\s*"), "")?.trim() }
                        }
                }.getOrNull()
            }
            zoneLabel = resolved?.takeIf { it.isNotBlank() }
                ?: "Zona (${String.format(Locale.US, "%.4f", target.latitude)}, ${String.format(Locale.US, "%.4f", target.longitude)})"
            loadingLabel = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraState,
                properties = MapProperties(isMyLocationEnabled = hasLocationPermission),
                uiSettings = MapUiSettings(
                    myLocationButtonEnabled = false,
                    zoomControlsEnabled = false
                )
            )

            // Pin fijo al centro
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 110.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B4624))
                ) {
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = "Pin de zona base",
                        tint = JagooYellow,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Botón volver superior
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(14.dp)
                    .size(48.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color(0xFF0B4624))
                }
            }

            // Hoja inferior + botón Mi ubicación
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 14.dp, bottom = 10.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(role = Role.Button) { recenterGps() }
                            .semantics { contentDescription = "Centrar en mi ubicación actual" }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MyLocation, null, tint = Color(0xFF0B4624), modifier = Modifier.size(22.dp))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = Color.White,
                    shadowElevation = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Elige tu zona base",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color(0xFF0B4624)
                            )
                            if (loadingLabel) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color(0xFF0B4624),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                        Text(
                            text = zoneLabel,
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = Color(0xFF1C211E),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Mueve el mapa para fijar el punto central donde sueles operar.",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFF5A5A5A)
                        )
                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = { onConfirm(zoneLabel, selectedLatLng.latitude, selectedLatLng.longitude) },
                            enabled = !cameraState.isMoving,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Text(
                                "Confirmar zona base",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = Color(0xFF0B4624)
                            )
                        }
                    }
                }
            }
        }
    }
}
