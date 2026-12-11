package com.jagoo.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import com.jagoo.app.BuildConfig
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private val LOJA_DEFAULT = LatLng(-3.9931, -79.2042)

private data class PlaceSuggestion(
    val title: String,
    val subtitle: String,
    val placeId: String? = null,
    val lat: Double? = null,
    val lng: Double? = null
)

@Composable
fun MapLocationPickerScreen(
    title: String = "Elegir en el mapa",
    showLabelChips: Boolean = true,
    showReferenceField: Boolean = true,
    initialLabel: String = "Casa",
    initialReference: String = "",
    initialLat: Double? = null,
    initialLng: Double? = null,
    confirmButtonText: String = "Confirmar ubicación",
    onBackClick: () -> Unit,
    onConfirm: (label: String, addressText: String, reference: String, lat: Double, lng: Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val startPoint = remember(initialLat, initialLng) {
        if (initialLat != null && initialLng != null) LatLng(initialLat, initialLng) else LOJA_DEFAULT
    }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(startPoint, if (initialLat != null) 17f else 16f)
    }

    var selectedLatLng by remember { mutableStateOf(startPoint) }
    var addressText by remember { mutableStateOf("Buscando dirección...") }
    var reverseLoading by remember { mutableStateOf(true) }
    var reverseError by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var searchingPlaces by remember { mutableStateOf(false) }

    var selectedLabel by remember { mutableStateOf(initialLabel) }
    var reference by remember { mutableStateOf(initialReference) }
    var locatingGps by remember { mutableStateOf(false) }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun moveToCurrentGps() {
        locatingGps = true
        fetchCurrentLatLng(context) { latLng ->
            scope.launch {
                locatingGps = false
                if (latLng != null) {
                    selectedLatLng = latLng
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(latLng, 17f),
                        durationMs = 500
                    )
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) moveToCurrentGps()
    }

    // Al abrir la pantalla: si no venimos editando un punto específico, centrar en GPS si hay permiso
    LaunchedEffect(Unit) {
        if (initialLat == null && initialLng == null && hasLocationPermission) {
            moveToCurrentGps()
        }
    }

    // Reverse geocoding cada vez que el usuario suelta el mapa (onRegionChangeComplete)
    fun runReverseGeocode(target: LatLng) {
        scope.launch {
            reverseLoading = true
            reverseError = null
            val resolved = withContext(Dispatchers.IO) {
                reverseGeocodeEcuador(context, target.latitude, target.longitude)
            }
            reverseLoading = false
            if (resolved != null) {
                addressText = resolved
            } else {
                addressText = "Punto seleccionado (${String.format(Locale.US, "%.5f", target.latitude)}, ${String.format(Locale.US, "%.5f", target.longitude)})"
                reverseError = "Sin conexión estable para leer el nombre de la calle. Puedes confirmar igual."
            }
        }
    }

    LaunchedEffect(cameraPositionState.isMoving) {
        if (!cameraPositionState.isMoving) {
            val target = cameraPositionState.position.target
            selectedLatLng = target
            runReverseGeocode(target)
        }
    }

    // Autocomplete con debounce (restringido a Ecuador, en español)
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 3) {
            suggestions = emptyList()
            searchingPlaces = false
            return@LaunchedEffect
        }
        delay(350)
        searchingPlaces = true
        val res = withContext(Dispatchers.IO) { searchPlacesEcuador(q) }
        suggestions = res
        searchingPlaces = false
    }

    val pinLift by animateDpAsState(
        targetValue = if (cameraPositionState.isMoving) (-10).dp else 0.dp,
        label = "pinLift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // 1. Mapa Google a pantalla completa
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = hasLocationPermission),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                myLocationButtonEnabled = false,
                compassEnabled = true
            )
        )

        // 2. Pin fijo en el centro de la pantalla
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 180.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Sombra en el suelo
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.25f))
            )
            // Pin Jagoo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset(y = pinLift - 4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(JagooGreen)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Pin de ubicación seleccionada",
                        tint = JagooYellow,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(10.dp)
                        .background(JagooGreen, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                )
            }
        }

        // 3. Barra superior flotante: botón atrás + buscador Places Ecuador
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = JagooGreen
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = JagooGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.foundation.text.BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = HelveticaFontFamily,
                                fontSize = 13.5.sp,
                                color = JagooTextPrimary
                            ),
                            decorationBox = { inner ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Buscar calle o sector en Ecuador...",
                                            fontFamily = HelveticaFontFamily,
                                            fontSize = 13.sp,
                                            color = JagooTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (searchingPlaces) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = JagooGreen,
                                strokeWidth = 2.dp
                            )
                        } else if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    suggestions = emptyList()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    tint = JagooTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Lista desplegable de sugerencias de Places / Nominatim
            if (suggestions.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        suggestions.take(5).forEachIndexed { index, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        searchQuery = ""
                                        suggestions = emptyList()
                                        scope.launch {
                                            val coords = if (item.lat != null && item.lng != null) {
                                                LatLng(item.lat, item.lng)
                                            } else if (item.placeId != null) {
                                                withContext(Dispatchers.IO) { fetchPlaceLatLng(item.placeId) }
                                            } else null
                                            if (coords != null) {
                                                selectedLatLng = coords
                                                cameraPositionState.animate(
                                                    CameraUpdateFactory.newLatLngZoom(coords, 17f),
                                                    durationMs = 500
                                                )
                                            }
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = JagooGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = JagooTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.subtitle.isNotBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            fontFamily = HelveticaFontFamily,
                                            fontSize = 11.5.sp,
                                            color = JagooTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (index < suggestions.take(5).lastIndex) {
                                HorizontalDivider(color = Color(0xFFEAECEF))
                            }
                        }
                    }
                }
            }
        }

        // 4. Panel inferior + botón "Mi ubicación"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            // Botón flotante "Mi ubicación" (48dp mínimo)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 14.dp, bottom = 10.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Surface(
                    shape = PillShape,
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) {
                            if (hasLocationPermission) {
                                moveToCurrentGps()
                            } else {
                                permLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        }
                        .semantics { contentDescription = "Centrar mapa en mi ubicación actual" }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        if (locatingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = JagooGreen,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Mi ubicación",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = JagooGreen
                        )
                    }
                }
            }

            // Tarjeta inferior con dirección detectada, nombre, referencia y Confirmar
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = JagooCardWhite,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = title,
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = JagooGreen,
                            modifier = Modifier.semantics { heading() }
                        )
                        if (reverseLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = JagooGreen,
                                strokeWidth = 2.dp
                            )
                        } else if (reverseError != null) {
                            TextButton(
                                onClick = { runReverseGeocode(selectedLatLng) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reintentar", color = JagooGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Dirección detectada debajo del mapa
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF3F6F3),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (reverseLoading) "Obteniendo dirección del punto..." else addressText,
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = JagooTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Mueve el mapa para ajustar el pin exacto",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.sp,
                                    color = JagooTextMuted
                                )
                            }
                        }
                    }

                    if (reverseError != null) {
                        Text(
                            text = reverseError!!,
                            fontFamily = HelveticaFontFamily,
                            fontSize = 11.5.sp,
                            color = JagooRed
                        )
                    }

                    // Chips de nombre (Casa, Trabajo, Otro)
                    if (showLabelChips) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("Casa", "Trabajo", "Otro").forEach { option ->
                                val selected = selectedLabel == option
                                Surface(
                                    shape = PillShape,
                                    color = if (selected) JagooGreen else Color(0xFFF3F6F3),
                                    border = if (selected) null else BorderStroke(1.dp, Color(0xFFDDE2DF)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable(role = Role.RadioButton) { selectedLabel = option }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = option,
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = if (selected) Color.White else JagooTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Campo de referencia
                    if (showReferenceField) {
                        OutlinedTextField(
                            value = reference,
                            onValueChange = { reference = it },
                            label = { Text("Referencia para el repartidor") },
                            placeholder = { Text("Ej. casa verde, portón negro, frente a la tienda") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            onConfirm(
                                selectedLabel.ifBlank { "Casa" },
                                addressText.trim(),
                                reference.trim(),
                                selectedLatLng.latitude,
                                selectedLatLng.longitude
                            )
                        },
                        enabled = !cameraPositionState.isMoving && addressText.isNotBlank(),
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JagooYellow,
                            disabledContainerColor = JagooYellow.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text(
                            text = confirmButtonText,
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = JagooGreen
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun fetchCurrentLatLng(context: Context, onResult: (LatLng?) -> Unit) {
    val fused = LocationServices.getFusedLocationProviderClient(context)
    val token = CancellationTokenSource()
    fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.token)
        .addOnSuccessListener { loc ->
            if (loc != null) onResult(LatLng(loc.latitude, loc.longitude))
            else fused.lastLocation
                .addOnSuccessListener { last ->
                    onResult(last?.let { LatLng(it.latitude, it.longitude) })
                }
                .addOnFailureListener { onResult(null) }
        }
        .addOnFailureListener { onResult(null) }
}

private fun reverseGeocodeEcuador(context: Context, lat: Double, lng: Double): String? {
    // 1. Intentar Google Geocoding API si hay MAPS_API_KEY
    val apiKey = BuildConfig.MAPS_API_KEY
    if (apiKey.isNotBlank()) {
        try {
            val url = URL("https://maps.googleapis.com/maps/api/geocode/json?latlng=$lat,$lng&language=es&key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (conn.responseCode == 200) {
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                if (json.optString("status") == "OK") {
                    val results = json.optJSONArray("results")
                    if (results != null && results.length() > 0) {
                        val formatted = results.getJSONObject(0).optString("formatted_address")
                            .replace(Regex("^[A-Z0-9]{4}\\+[A-Z0-9]{2,3},?\\s*"), "")
                            .trim()
                        if (formatted.isNotBlank()) return formatted
                    }
                }
            }
        } catch (_: Exception) {}
    }

    // 2. Fallback gratuito OpenStreetMap Nominatim (excelente en Loja y Ecuador)
    try {
        val url = URL("https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lng&zoom=18&addressdetails=1&accept-language=es")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "JagooDeliveryEcuador/1.0")
        }
        if (conn.responseCode == 200) {
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val addr = json.optJSONObject("address")
            if (addr != null) {
                val road = addr.optString("road").ifBlank { addr.optString("pedestrian") }.ifBlank { addr.optString("residential") }
                val house = addr.optString("house_number")
                val barrio = addr.optString("neighbourhood").ifBlank { addr.optString("suburb") }.ifBlank { addr.optString("quarter") }
                val city = addr.optString("city").ifBlank { addr.optString("town") }.ifBlank { addr.optString("village") }
                val street = listOf(road, house).filter { it.isNotBlank() }.joinToString(" ")
                val joined = listOf(street, barrio, city).filter { it.isNotBlank() }.distinct().joinToString(", ")
                if (joined.isNotBlank()) return joined
            }
        }
    } catch (_: Exception) {}

    // 3. Fallback Geocoder nativo Android
    return try {
        val geocoder = Geocoder(context, Locale("es", "EC"))
        @Suppress("DEPRECATION")
        geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0)
            ?.replace(Regex("^[A-Z0-9]{4}\\+[A-Z0-9]{2,3},?\\s*"), "")
            ?.trim()
    } catch (_: Exception) {
        null
    }
}

private fun searchPlacesEcuador(query: String): List<PlaceSuggestion> {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val apiKey = BuildConfig.MAPS_API_KEY

    // 1. Google Places Autocomplete restringido a Ecuador (components=country:ec, language=es)
    if (apiKey.isNotBlank()) {
        try {
            val url = URL("https://maps.googleapis.com/maps/api/place/autocomplete/json?input=$encoded&language=es&components=country:ec&key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (conn.responseCode == 200) {
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                if (json.optString("status") == "OK") {
                    val preds = json.optJSONArray("predictions") ?: JSONArray()
                    val out = mutableListOf<PlaceSuggestion>()
                    for (i in 0 until preds.length()) {
                        val p = preds.getJSONObject(i)
                        val sf = p.optJSONObject("structured_formatting")
                        val mainText = sf?.optString("main_text").orEmpty().ifBlank { p.optString("description") }
                        val secText = sf?.optString("secondary_text").orEmpty()
                        out.add(PlaceSuggestion(title = mainText, subtitle = secText, placeId = p.optString("place_id")))
                    }
                    if (out.isNotEmpty()) return out
                }
            }
        } catch (_: Exception) {}
    }

    // 2. Fallback Nominatim restringido a Ecuador (countrycodes=ec)
    return try {
        val url = URL("https://nominatim.openstreetmap.org/search?format=json&countrycodes=ec&accept-language=es&limit=5&q=$encoded")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "JagooDeliveryEcuador/1.0")
        }
        if (conn.responseCode != 200) return emptyList()
        val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val lat = o.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
            val lon = o.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
            val display = o.optString("display_name")
            val parts = display.split(",").map { it.trim() }
            PlaceSuggestion(
                title = parts.firstOrNull().orEmpty(),
                subtitle = parts.drop(1).take(2).joinToString(", "),
                lat = lat,
                lng = lon
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun fetchPlaceLatLng(placeId: String): LatLng? {
    val apiKey = BuildConfig.MAPS_API_KEY
    if (apiKey.isBlank()) return null
    return try {
        val url = URL("https://maps.googleapis.com/maps/api/place/details/json?place_id=$placeId&fields=geometry&key=$apiKey")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
        }
        if (conn.responseCode != 200) return null
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val loc = json.optJSONObject("result")?.optJSONObject("geometry")?.optJSONObject("location") ?: return null
        LatLng(loc.getDouble("lat"), loc.getDouble("lng"))
    } catch (_: Exception) {
        null
    }
}
