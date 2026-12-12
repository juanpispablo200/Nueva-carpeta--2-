package com.jagoo.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooHeaderBrush
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooTextSecondary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.ProductViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun AddressesScreen(
    productViewModel: ProductViewModel,
    onBackClick: () -> Unit
) {
    val addresses by productViewModel.addresses.collectAsState()
    var showModeChooser by remember { mutableStateOf(false) }
    var showGpsDialog by remember { mutableStateOf(false) }
    var showMapPicker by remember { mutableStateOf(false) }
    var editingAddress by remember { mutableStateOf<com.jagoo.app.data.repository.AddressItem?>(null) }

    if (showMapPicker || editingAddress != null) {
        val target = editingAddress
        MapLocationPickerScreen(
            title = if (target != null) "Modificar ubicación" else "Elegir en el mapa",
            showLabelChips = true,
            showReferenceField = true,
            initialLabel = target?.label?.takeIf { it in listOf("Casa", "Trabajo", "Otro") } ?: "Casa",
            initialReference = target?.reference.orEmpty(),
            initialLat = target?.lat,
            initialLng = target?.lng,
            confirmButtonText = if (target != null) "Guardar ubicación" else "Confirmar ubicación",
            onBackClick = {
                showMapPicker = false
                editingAddress = null
            },
            onConfirm = { label, fullAddr, ref, lat, lng ->
                productViewModel.saveAddress(
                    id = target?.id ?: java.util.UUID.randomUUID().toString(),
                    label = label,
                    fullAddress = fullAddr,
                    isPrimary = true,
                    reference = ref,
                    lat = lat,
                    lng = lng
                )
                showMapPicker = false
                editingAddress = null
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
            .navigationBarsPadding()
    ) {
        // Header oscuro (#0F1A14 -> #0D2619)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(JagooHeaderBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Regresar",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = JagooGreen,
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Mis Direcciones",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color.White,
                modifier = Modifier.semantics { heading() }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Button(
                onClick = { showModeChooser = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Agregar",
                    tint = JagooInkBlack,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Agregar Nueva Dirección",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = JagooInkBlack
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(addresses) { addr ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = JagooCardWhite
                        ),
                        border = if (addr.isPrimary) BorderStroke(1.5.dp, JagooInkBlack) else null,
                        elevation = CardDefaults.cardElevation(defaultElevation = if (addr.isPrimary) 5.dp else 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClickLabel = "Usar como dirección principal") { productViewModel.setPrimaryAddress(addr.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = addr.isPrimary,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = JagooGreen)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = addr.label,
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = JagooTextPrimary
                                    )
                                    if (addr.isPrimary) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Dirección principal",
                                            tint = JagooGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = addr.fullAddress,
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 13.sp,
                                    color = Color(0xFF5A5A5A)
                                )

                                if (addr.reference.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Ref: ${addr.reference}",
                                        fontFamily = HelveticaFontFamily,
                                        fontSize = 12.sp,
                                        color = JagooGreen,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                if (addr.lat != null && addr.lng != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "📍 Punto exacto en mapa",
                                        fontFamily = HelveticaFontFamily,
                                        fontSize = 11.sp,
                                        color = Color(0xFF00AF57),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            IconButton(
                                onClick = { editingAddress = addr },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Modificar ${addr.label}",
                                    tint = JagooGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { productViewModel.deleteAddress(addr.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Eliminar ${addr.label}",
                                    tint = JagooRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showModeChooser) {
        Dialog(onDismissRequest = { showModeChooser = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = JagooCardWhite,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Agregar Nueva Dirección",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = JagooGreen
                    )
                    Text(
                        text = "Elige cómo deseas registrar tu punto de entrega:",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 13.sp,
                        color = Color(0xFF5A5A5A)
                    )
                    Button(
                        onClick = {
                            showModeChooser = false
                            showMapPicker = true
                        },
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = JagooYellow, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Elegir en el mapa",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showModeChooser = false
                            showGpsDialog = true
                        },
                        shape = PillShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Usar mi ubicación actual (GPS)",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = JagooGreen
                        )
                    }
                    TextButton(
                        onClick = { showModeChooser = false },
                        modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
                    ) {
                        Text("Cancelar", color = Color(0xFF5A5A5A))
                    }
                }
            }
        }
    }

    if (showGpsDialog) {
        AddAddressModal(
            onDismiss = { showGpsDialog = false },
            onSave = { label, fullAddr, ref, lat, lng ->
                productViewModel.saveAddress(
                    id = java.util.UUID.randomUUID().toString(),
                    label = label,
                    fullAddress = fullAddr,
                    isPrimary = true,
                    reference = ref,
                    lat = lat,
                    lng = lng
                )
                showGpsDialog = false
            }
        )
    }
}

@Composable
private fun AddAddressModal(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double?, Double?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var label by remember { mutableStateOf("Casa") }
    var fullAddress by remember { mutableStateOf("") }
    var houseOrApt by remember { mutableStateOf("") }
    var detectedLat by remember { mutableStateOf<Double?>(null) }
    var detectedLng by remember { mutableStateOf<Double?>(null) }
    var locating by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }

    fun fetchCurrentAddress() {
        locating = true
        gpsError = null
        detectGpsAddressWithCoords(
            context = context,
            onResult = { detected, lat, lng ->
                scope.launch {
                    locating = false
                    if (detected != null) {
                        fullAddress = detected
                        detectedLat = lat
                        detectedLng = lng
                    } else {
                        gpsError = "No se pudo obtener tu dirección. Activa el GPS o escríbela manualmente."
                    }
                }
            }
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) {
            fetchCurrentAddress()
        } else {
            gpsError = "Activa el permiso de ubicación para detectar tu dirección por GPS."
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = JagooCardWhite,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "Nueva Dirección de Entrega",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = JagooGreen
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Botón gratuito con GPS + Geocoder nativo de Android
                OutlinedButton(
                    onClick = {
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) {
                            fetchCurrentAddress()
                        } else {
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !locating,
                    shape = PillShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    if (locating) {
                        CircularProgressIndicator(color = JagooGreen, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detectando ubicación GPS...", fontFamily = HelveticaFontFamily, fontSize = 13.sp, color = JagooGreen)
                    } else {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Usar mi ubicación actual (GPS)", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = JagooGreen)
                    }
                }

                if (gpsError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(gpsError!!, fontFamily = HelveticaFontFamily, fontSize = 11.sp, color = JagooRed)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Etiqueta (Ej. Casa, Departamento, Trabajo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = fullAddress,
                    onValueChange = { fullAddress = it },
                    label = { Text("Calle principal y sector *") },
                    placeholder = { Text("Ej. Av. Amazonas y Eloy Alfaro, Quito") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = houseOrApt,
                    onValueChange = { houseOrApt = it },
                    label = { Text("Casa / Depto / Referencia (opcional)") },
                    placeholder = { Text("Ej. Depto 3B, portón verde") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancelar", color = Color(0xFF5A5A5A))
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            if (fullAddress.isNotBlank()) {
                                onSave(label.ifBlank { "Casa" }, fullAddress.trim(), houseOrApt.trim(), detectedLat, detectedLng)
                            }
                        },
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Guardar y Usar", color = JagooGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun cleanGpsLine(addr: android.location.Address?): String? {
    if (addr == null) return null
    val rawLine = addr.getAddressLine(0)
        ?.replace(Regex("^[A-Z0-9]{4}\\+[A-Z0-9]{2,3},?\\s*"), "")
        ?.trim()
    val street = listOfNotNull(
        addr.thoroughfare?.takeIf { it.isNotBlank() && !it.contains("+") },
        addr.subLocality?.takeIf { it.isNotBlank() && !it.contains("+") },
        addr.locality?.takeIf { it.isNotBlank() }
    ).distinct().joinToString(", ")
    return when {
        street.isNotBlank() -> street
        !rawLine.isNullOrBlank() -> rawLine
        else -> null
    }
}

/**
 * Obtiene calle exacta y barrio mediante OpenStreetMap Nominatim (gratis, sin API key),
 * ideal para direcciones precisas en ciudades de Ecuador como Loja, Cuenca, Quito o Guayaquil.
 */
private fun fetchNominatimAddress(lat: Double, lon: Double): String? {
    return try {
        val url = java.net.URL(
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=18&addressdetails=1&accept-language=es"
        )
        val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "JagooDeliveryEcuador/1.0")
        }
        if (conn.responseCode != 200) return null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = org.json.JSONObject(body)
        val addr = json.optJSONObject("address") ?: return null
        val road = addr.optString("road").ifBlank { addr.optString("pedestrian") }.ifBlank { addr.optString("residential") }
        val house = addr.optString("house_number")
        val barrio = addr.optString("neighbourhood").ifBlank { addr.optString("suburb") }.ifBlank { addr.optString("quarter") }
        val city = addr.optString("city").ifBlank { addr.optString("town") }.ifBlank { addr.optString("village") }

        val streetPart = listOf(road, house).filter { it.isNotBlank() }.joinToString(" ")
        val parts = listOf(streetPart, barrio, city).filter { it.isNotBlank() }.distinct()
        parts.joinToString(", ").takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}

@SuppressLint("MissingPermission")
internal fun detectGpsAddressWithCoords(
    context: Context,
    onResult: (address: String?, lat: Double?, lng: Double?) -> Unit
) {
    val fused = LocationServices.getFusedLocationProviderClient(context)
    val token = CancellationTokenSource()
    fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.token)
        .addOnSuccessListener { loc ->
            if (loc == null) {
                onResult(null, null, null)
                return@addOnSuccessListener
            }
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                val osmAddress = fetchNominatimAddress(loc.latitude, loc.longitude)
                val finalLine = if (!osmAddress.isNullOrBlank()) {
                    osmAddress
                } else {
                    try {
                        val geocoder = Geocoder(context, Locale("es", "EC"))
                        @Suppress("DEPRECATION")
                        cleanGpsLine(geocoder.getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull())
                    } catch (_: Exception) {
                        null
                    }
                } ?: "${String.format(Locale.US, "%.5f", loc.latitude)}, ${String.format(Locale.US, "%.5f", loc.longitude)}"

                withContext(Dispatchers.Main) {
                    onResult(finalLine, loc.latitude, loc.longitude)
                }
            }
        }
        .addOnFailureListener { onResult(null, null, null) }
}

@SuppressLint("MissingPermission")
internal fun detectGpsAddress(
    context: Context,
    onResult: (String?) -> Unit
) {
    detectGpsAddressWithCoords(context) { address, _, _ -> onResult(address) }
}
