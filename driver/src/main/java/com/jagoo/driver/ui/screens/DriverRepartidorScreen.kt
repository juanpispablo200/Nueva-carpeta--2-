package com.jagoo.driver.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import android.location.Geocoder
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.jagoo.driver.BuildConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jagoo.driver.data.remote.DriverOrderDto
import com.jagoo.driver.ui.components.DriverDeliveryPinDialog
import com.jagoo.driver.ui.theme.*
import com.jagoo.driver.util.PhoneRules
import com.jagoo.driver.viewmodel.DriverRepartidorViewModel
import com.jagoo.driver.viewmodel.VerificationMessageDto
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DriverRepartidorScreen(
    repartidorViewModel: DriverRepartidorViewModel,
    onNavigateToGanancias: () -> Unit,
    onLogout: () -> Unit
) {
    val isAvailable        by repartidorViewModel.isAvailable.collectAsState()
    val driverName         by repartidorViewModel.driverName.collectAsState()
    val driverPlate        by repartidorViewModel.driverPlate.collectAsState()
    val disponibles        by repartidorViewModel.pedidosDisponibles.collectAsState()
    val misPedidos         by repartidorViewModel.misPedidos.collectAsState()
    val earningsToday      by repartidorViewModel.earnings.collectAsState()
    val loading            by repartidorViewModel.loading.collectAsState()
    val error              by repartidorViewModel.error.collectAsState()
    val pendingOpenOrderId by repartidorViewModel.pendingOpenOrderId.collectAsState()
    val pendingSyncCount   by repartidorViewModel.pendingSyncCount.collectAsState()

    LaunchedEffect(Unit) {
        repartidorViewModel.cargarEstadoInicial()
        repartidorViewModel.cargarPedidos()
        repartidorViewModel.cargarGanancias("today")
    }

    var selectedTab     by remember { mutableIntStateOf(0) }
    var dismissedIds    by remember { mutableStateOf(setOf<String>()) }
    var pedidoDetalleId by remember { mutableStateOf<String?>(null) }
    var isAccepting     by remember { mutableStateOf(false) }
    var errorDialog     by remember { mutableStateOf<String?>(null) }
    var deliveryPinOrder by remember { mutableStateOf<DriverOrderDto?>(null) }
    val baseZoneLabel       by repartidorViewModel.baseZoneLabel.collectAsState()
    val vehicleType         by repartidorViewModel.vehicleType.collectAsState()
    val estadoVerificacion  by repartidorViewModel.estadoVerificacion.collectAsState()
    val motivoVerificacion  by repartidorViewModel.motivoVerificacion.collectAsState()
    val documentos          by repartidorViewModel.documentos.collectAsState()
    val mensajesVerif       by repartidorViewModel.mensajesVerificacion.collectAsState()
    var showAdminMessages   by remember { mutableStateOf(false) }

    // Si el repartidor no está 'activo', mostrar pantalla de verificación (bloquea conexión y ofertas)
    if (estadoVerificacion != "activo") {
        DriverVerificationScreen(
            driverName = driverName,
            vehicleType = vehicleType,
            estadoVerificacion = estadoVerificacion,
            motivoVerificacion = motivoVerificacion,
            documentos = documentos,
            mensajes = mensajesVerif,
            onUploadDocument = { tipo, bytes, cb -> repartidorViewModel.subirDocumento(tipo, bytes, cb) },
            onSendResubmitNotice = { docTipo, cb -> repartidorViewModel.enviarAvisoResubida(docTipo, cb) },
            onSendMessageToAdmin = { txt, cb -> repartidorViewModel.enviarMensajeAdmin(txt, cb) },
            onRefresh = { repartidorViewModel.cargarVerificacion() },
            onLogout = onLogout
        )
        return
    }

    val pedidoDetalle = remember(pedidoDetalleId, misPedidos, disponibles) {
        pedidoDetalleId?.let { id ->
            misPedidos.firstOrNull { it.id == id } ?: disponibles.firstOrNull { it.id == id }
        }
    }

    val visibleOffers = remember(disponibles, dismissedIds) {
        disponibles.filterNot { it.id in dismissedIds }
    }

    LaunchedEffect(error) {
        if (error != null) {
            errorDialog = error
            repartidorViewModel.clearError()
        }
    }

    // Abrir pedido automáticamente cuando el usuario toca la notificación push
    LaunchedEffect(pendingOpenOrderId, misPedidos, disponibles) {
        val targetId = pendingOpenOrderId ?: return@LaunchedEffect
        val found = misPedidos.firstOrNull { it.id == targetId }
            ?: disponibles.firstOrNull { it.id == targetId }
        if (found != null) {
            pedidoDetalleId = found.id
            repartidorViewModel.consumePendingOrderId()
        }
    }

    if (showAdminMessages) {
        DriverAdminMessagesDialog(
            mensajes = mensajesVerif,
            onRefresh = { repartidorViewModel.cargarVerificacion() },
            onSendMessage = { txt, cb -> repartidorViewModel.enviarMensajeAdmin(txt, cb) },
            onDismiss = { showAdminMessages = false }
        )
    }

    errorDialog?.let { msg ->
        AlertDialog(
            onDismissRequest = { errorDialog = null },
            title = { Text("Aviso de Entrega", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold) },
            text  = { Text(msg, fontFamily = HelveticaFontFamily) },
            confirmButton = { TextButton(onClick = { errorDialog = null }) { Text("OK", color = JagooGreen) } }
        )
    }

    deliveryPinOrder?.let { pinOrder ->
        val freshOrder = misPedidos.firstOrNull { it.id == pinOrder.id } ?: pinOrder
        DriverDeliveryPinDialog(
            order = freshOrder,
            onVerifyPin = { pin, confirmCash, cb ->
                repartidorViewModel.verifyDeliveryPin(
                    orderId = freshOrder.id,
                    pin = pin,
                    confirmCash = confirmCash,
                    onResult = cb
                )
            },
            onCompleted = {
                deliveryPinOrder = null
                if (pedidoDetalleId == freshOrder.id) {
                    pedidoDetalleId = null
                }
            },
            onDismiss = { deliveryPinOrder = null }
        )
    }

    // Pantalla de Detalle de Entrega Activa
    pedidoDetalle?.let { pedido ->
        DriverDetalleScreen(
            pedido = pedido,
            isMyOrder = misPedidos.any { it.id == pedido.id },
            isAccepting = isAccepting,
            onAceptar = {
                if (isAccepting) return@DriverDetalleScreen
                isAccepting = true
                repartidorViewModel.aceptarPedido(
                    orderId = pedido.id,
                    onSuccess = {
                        isAccepting = false
                        pedidoDetalleId = pedido.id
                    },
                    onError = { msg ->
                        isAccepting = false
                        pedidoDetalleId = null
                        errorDialog = msg
                    }
                )
            },
            onRechazar = {
                dismissedIds = dismissedIds + pedido.id
                pedidoDetalleId = null
            },
            onCambiarEstado = { nuevoStatus ->
                if (nuevoStatus == "delivered") {
                    deliveryPinOrder = pedido
                } else {
                    repartidorViewModel.cambiarEstado(pedido.id, nuevoStatus)
                }
            },
            onConfirmarEdad = { onDone ->
                repartidorViewModel.confirmarEdad(pedido.id, onDone)
            },
            onSoltarPedido = {
                repartidorViewModel.soltarPedido(pedido.id) { err ->
                    if (err != null) {
                        errorDialog = err
                    } else {
                        dismissedIds = dismissedIds + pedido.id
                        pedidoDetalleId = null
                    }
                }
            },
            onBack = { pedidoDetalleId = null }
        )
        return
    }

    val hoyGanado = earningsToday?.totalEarnings ?: 0.0
    val hoyEntregas = earningsToday?.totalDeliveries ?: 0L

    Scaffold(
        containerColor = Color(0xFFF4F6F4),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            DriverBottomNavBar(
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    selectedTab = tab
                    if (tab == 1) {
                        repartidorViewModel.cargarGanancias("all")
                    } else if (tab == 0) {
                        repartidorViewModel.cargarGanancias("today")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (selectedTab) {
                0 -> {
                    DriverMapHomeContent(
                        isAvailable = isAvailable,
                        hoyGanado = hoyGanado,
                        misPedidos = misPedidos,
                        visibleOffers = visibleOffers,
                        totalAvailableCount = disponibles.size,
                        loading = loading,
                        isAccepting = isAccepting,
                        onToggleAvailable = { repartidorViewModel.toggleDisponible() },
                        onOpenGanancias = { selectedTab = 1 },
                        adminMessagesCount = mensajesVerif.count { it.autor == "admin" },
                        onOpenAdminMessages = {
                            repartidorViewModel.cargarVerificacion()
                            showAdminMessages = true
                        },
                        onRefresh = {
                            dismissedIds = emptySet()
                            repartidorViewModel.cargarPedidos()
                            repartidorViewModel.cargarGanancias("today")
                        },
                        onOpenOrder = { order -> pedidoDetalleId = order.id },
                        onAdvanceActiveOrder = { order, nextStatus ->
                            if (nextStatus == "delivered") {
                                deliveryPinOrder = order
                            } else {
                                repartidorViewModel.cambiarEstado(order.id, nextStatus)
                            }
                        },
                        onReleaseActiveOrder = { order ->
                            repartidorViewModel.soltarPedido(order.id) { err ->
                                if (err != null) {
                                    errorDialog = err
                                } else {
                                    dismissedIds = dismissedIds + order.id
                                }
                            }
                        },
                        onAcceptOffer = { oferta ->
                            if (isAccepting) return@DriverMapHomeContent
                            isAccepting = true
                            repartidorViewModel.aceptarPedido(
                                orderId = oferta.id,
                                onSuccess = {
                                    isAccepting = false
                                    pedidoDetalleId = oferta.id
                                },
                                onError = { msg ->
                                    isAccepting = false
                                    errorDialog = msg
                                }
                            )
                        },
                        onRejectOffer = { oferta ->
                            dismissedIds = dismissedIds + oferta.id
                        }
                    )
                }

                1 -> {
                    DriverGananciasScreen(
                        repartidorViewModel = repartidorViewModel,
                        onBackClick = { selectedTab = 0 },
                        showTopBackButton = false
                    )
                }

                else -> {
                    DriverProfileTabContent(
                        driverName = driverName,
                        remotePlate = driverPlate,
                        baseZoneLabel = baseZoneLabel,
                        isAvailable = isAvailable,
                        hoyGanado = hoyGanado,
                        hoyEntregas = hoyEntregas,
                        activasCount = misPedidos.size,
                        onToggleAvailable = { repartidorViewModel.toggleDisponible() },
                        onSavePlateToSupabase = { plate -> repartidorViewModel.guardarPlacaEnSupabase(plate) },
                        onSaveBaseZone = { label, lat, lng -> repartidorViewModel.guardarZonaBaseEnSupabase(label, lat, lng) },
                        onOpenGanancias = { selectedTab = 1 },
                        onLogout = onLogout
                    )
                }
            }

            com.jagoo.driver.ui.components.DriverNetworkBanner(
                pendingSyncCount = pendingSyncCount,
                onReconnect = {
                    repartidorViewModel.sincronizarColaPendiente()
                    repartidorViewModel.cargarPedidos()
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
private fun DriverBottomNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val items = listOf(
        Triple(0, "Mapa", Icons.Rounded.Map),
        Triple(1, "Ganancias", Icons.Rounded.Payments),
        Triple(2, "Perfil", Icons.Rounded.Person)
    )
    Surface(
        color = Color.White,
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = Color(0xFFE3EAE5), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (idx, label, icon) ->
                    val selected = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectTab(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) Color(0xFF00AF57) else Color.Transparent)
                                    .padding(horizontal = 18.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) Color(0xFF111815) else Color(0xFF6B7771),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = label,
                                fontFamily = HelveticaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (selected) Color(0xFF111815) else Color(0xFF6B7771)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverMapHomeContent(
    isAvailable: Boolean,
    hoyGanado: Double,
    misPedidos: List<DriverOrderDto>,
    visibleOffers: List<DriverOrderDto>,
    totalAvailableCount: Int,
    loading: Boolean,
    isAccepting: Boolean,
    onToggleAvailable: () -> Unit,
    onOpenGanancias: () -> Unit,
    adminMessagesCount: Int = 0,
    onOpenAdminMessages: () -> Unit = {},
    onRefresh: () -> Unit,
    onOpenOrder: (DriverOrderDto) -> Unit,
    onAdvanceActiveOrder: (DriverOrderDto, String) -> Unit,
    onReleaseActiveOrder: (DriverOrderDto) -> Unit,
    onAcceptOffer: (DriverOrderDto) -> Unit,
    onRejectOffer: (DriverOrderDto) -> Unit
) {
    val activeOrders = misPedidos.filter {
        it.status.lowercase() !in setOf("delivered", "cancelled")
    }
    var selectedActiveId by remember { mutableStateOf<String?>(null) }
    val activeOrder = activeOrders.find { it.id == selectedActiveId } ?: activeOrders.firstOrNull()
    val hasRouteTarget = isAvailable && (visibleOffers.isNotEmpty() || activeOrder != null)
    val context = LocalContext.current
    var recenterTrigger by remember { mutableIntStateOf(0) }
    var confirmReleaseOrder by remember { mutableStateOf<DriverOrderDto?>(null) }

    val activeDestTitle = activeOrder?.let { order ->
        if (order.status.lowercase() in setOf("picked_up", "on_the_way")) {
            order.customerName?.takeIf { it.isNotBlank() } ?: "Cliente"
        } else {
            order.restaurantName
        }
    }
    val activeDestAddress = activeOrder?.let { order ->
        if (order.status.lowercase() in setOf("picked_up", "on_the_way")) {
            order.deliveryAddress?.takeIf { it.isNotBlank() }
        } else {
            "${order.restaurantName}, Loja, Ecuador"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Mapa real de Google Maps (con fallback al canvas solo si falta MAPS_API_KEY)
        if (BuildConfig.MAPS_API_KEY.isNotBlank()) {
            DriverLiveGoogleMap(
                recenterTrigger = recenterTrigger,
                destinationTitle = activeDestTitle,
                destinationAddress = activeDestAddress,
                customerLat = activeOrder?.deliveryLat,
                customerLng = activeOrder?.deliveryLng,
                customerReference = activeOrder?.deliveryReference,
                businessLat = activeOrder?.restaurantLat,
                businessLng = activeOrder?.restaurantLng,
                businessTitle = activeOrder?.restaurantName,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            DriverRouteMapCanvas(
                showRoute = hasRouteTarget,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Botón flotante para centrar el GPS en la ubicación del repartidor
        if (BuildConfig.MAPS_API_KEY.isNotBlank()) {
            Surface(
                onClick = { recenterTrigger++ },
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Centrar en mi ubicación",
                        tint = Color(0xFF00AF57),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Gradiente sutil superior para legibilidad de hora/batería sobre el mapa
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .align(Alignment.TopCenter)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
        )

        // Etiquetas demostrativas solo si se muestra el mapa fallback (sin Google Maps real)
        if (hasRouteTarget && BuildConfig.MAPS_API_KEY.isBlank()) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 22.dp, top = 164.dp)
            ) {
                Text(
                    text = "Restaurante",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color(0xFF00AF57),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 26.dp, top = 96.dp)
            ) {
                Text(
                    text = "Cliente",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color(0xFF00AF57),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp, top = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "8 min",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = JagooTextPrimary
                    )
                    Text(
                        text = " · 2,1 km",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 12.sp,
                        color = JagooTextSecondary
                    )
                }
            }
        }

        // 2. HUD flotante superior profesional: [● En línea (switch)]   [💬] [💵 $X.XX hoy]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                border = BorderStroke(1.2.dp, if (isAvailable) Color(0xFF00AF57) else Color(0xFFD6DDD8)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = isAvailable,
                        role = Role.Switch,
                        onValueChange = { onToggleAvailable() }
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isAvailable) Color(0xFF00AF57) else Color(0xFF9EA6A1))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAvailable) "En línea" else "Desconectado",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = if (isAvailable) Color(0xFF00AF57) else JagooTextPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = isAvailable,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF111815),
                            checkedTrackColor = Color(0xFF00AF57),
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFC5CBC8)
                        )
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenAdminMessages,
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFD6DDD8)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = "Mensajes del administrador",
                            tint = Color(0xFF00AF57),
                            modifier = Modifier.size(20.dp)
                        )
                        if (adminMessagesCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 9.dp, end = 9.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE53935))
                            )
                        }
                    }
                }

                Surface(
                    onClick = onOpenGanancias,
                    shape = RoundedCornerShape(999.dp),
                    color = JagooInkBlack,
                    shadowElevation = 6.dp,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Payments,
                            contentDescription = "Ganancias hoy",
                            tint = JagooYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", hoyGanado)}",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "hoy",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }

        // 3. Hoja inferior blanca estilo Uber/Rappi
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp)
            ) {
                // Manija superior
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD5DBD7))
                )
                Spacer(Modifier.height(10.dp))

                when {
                    activeOrder != null -> {
                        // Selector de múltiples locales/paradas cuando el motorizado recoge una compra multi-tienda
                        if (activeOrders.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeOrders.take(4).forEachIndexed { idx, stop ->
                                    val selected = stop.id == activeOrder.id
                                    Surface(
                                        onClick = { selectedActiveId = stop.id },
                                        shape = CircleShape,
                                        color = if (selected) Color(0xFF00AF57) else Color(0xFFF2F5F3),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) Color(0xFF00AF57) else Color(0xFFD6DFD9)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${stop.restaurantName}",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = if (selected) Color(0xFF111815) else JagooTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        val isCash = activeOrder.paymentMethod.equals("cash", ignoreCase = true)
                        val clienteNombre = activeOrder.customerName?.takeIf { it.isNotBlank() } ?: "Cliente"
                        val direccionCliente = activeOrder.deliveryAddress?.takeIf { it.isNotBlank() }
                            ?: activeOrder.zoneName?.takeIf { it.isNotBlank() }
                            ?: "Dirección del cliente"
                        val isPickupStage = activeOrder.status.lowercase() in setOf("pending", "accepted", "preparing", "ready")
                        val (ctaLabel, nextStatus) = when (activeOrder.status.lowercase()) {
                            "picked_up" -> "En camino al cliente" to "on_the_way"
                            "on_the_way" -> (if (isCash) "Entregar · PIN y cobro" else "Entregar · Validar PIN") to "delivered"
                            else -> "Esperando PIN en negocio" to ""
                        }

                        // Fila título: Entrega en curso + pill Efectivo / Transferencia
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenOrder(activeOrder) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Entrega en curso",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = JagooTextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                activeOrder.driverAmount?.let { feeAmt ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = JagooGreen
                                    ) {
                                        Text(
                                            text = "Envío $${String.format(Locale.US, "%.2f", feeAmt)}",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isCash) JagooInkBlack else Color.White,
                                    shadowElevation = 2.dp
                                ) {
                                    Text(
                                        text = if (isCash) "Efectivo" else "Transferencia",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isCash) Color.White else JagooInkBlack,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Barra visual de progreso de etapa (1. Recoger → 2. En camino → 3. Entregar)
                        val activeStep = when (activeOrder.status.lowercase()) {
                            "picked_up" -> 1
                            "on_the_way" -> 2
                            else -> 0
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("1. Recoger", "2. En camino", "3. Entregar").forEachIndexed { i, stepLabel ->
                                val isCurrent = i == activeStep
                                val isDone = i < activeStep
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = when {
                                        isCurrent -> JagooInkBlack
                                        isDone -> JagooGreen
                                        else -> Color(0xFFF2F2EF)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stepLabel,
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = if (isCurrent || isDone) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp,
                                        color = when {
                                            isCurrent -> JagooYellow
                                            isDone -> Color.White
                                            else -> Color(0xFF56605B)
                                        },
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Tarjeta blanca con sombra suave de ruta: 1. Recoger en → 2. Entregar a + botones de contacto
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenOrder(activeOrder) }
                        ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0xFF00AF57))
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0xFF111815))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("1. Recoger en", fontFamily = HelveticaFontFamily, fontSize = 11.sp, color = JagooTextSecondary)
                                        Text(
                                            activeOrder.restaurantName,
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = JagooTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.Top) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .size(14.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0xFF00AF57))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("2. Entregar a", fontFamily = HelveticaFontFamily, fontSize = 11.sp, color = JagooTextSecondary)
                                        Text(
                                            clienteNombre,
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = JagooTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            direccionCliente,
                                            fontFamily = HelveticaFontFamily,
                                            fontSize = 12.sp,
                                            color = JagooTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(10.dp))

                            val rawPhone = activeOrder.customerPhone?.takeIf { it.isNotBlank() }
                                ?: activeOrder.restaurantPhone?.takeIf { it.isNotBlank() }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (rawPhone != null) {
                                    OutlinedIconButton(
                                        onClick = {
                                            val digits = rawPhone.filter { it.isDigit() }
                                            val intl = if (digits.startsWith("0")) "593${digits.drop(1)}" else digits
                                            val waUri = Uri.parse("https://wa.me/$intl")
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, waUri))
                                            }
                                        },
                                        border = BorderStroke(1.2.dp, Color(0xFF1DB954)),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Forum,
                                            contentDescription = "Escribir por WhatsApp al cliente",
                                            tint = Color(0xFF1DB954),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                OutlinedIconButton(
                                    onClick = {
                                        if (rawPhone != null) {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$rawPhone")))
                                            }
                                        } else {
                                            onOpenOrder(activeOrder)
                                        }
                                    },
                                    border = BorderStroke(1.2.dp, Color(0xFF00AF57)),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Phone,
                                        contentDescription = "Llamar al cliente",
                                        tint = Color(0xFF00AF57),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        }

                        if (!activeOrder.deliveryReference.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Ref: ${activeOrder.deliveryReference}",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color(0xFF00AF57)
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        // Navegación exacta con Google Maps: botón al negocio y botón al cliente
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    openGoogleMapsDirections(
                                        context = context,
                                        lat = activeOrder.restaurantLat,
                                        lng = activeOrder.restaurantLng,
                                        fallbackQuery = "${activeOrder.restaurantName}, Loja, Ecuador"
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE5E5E0)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                            ) {
                                Icon(Icons.Rounded.Store, null, tint = JagooInkBlack, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "Ir al negocio",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = JagooInkBlack,
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = {
                                    openGoogleMapsDirections(
                                        context = context,
                                        lat = activeOrder.deliveryLat,
                                        lng = activeOrder.deliveryLng,
                                        fallbackQuery = "$direccionCliente, Loja, Ecuador"
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .heightIn(min = 50.dp)
                            ) {
                            Icon(Icons.Rounded.Navigation, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "Ir al usuario",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (isPickupStage) {
                            DriverPickupPinCard(
                                pin = activeOrder.pickupPin,
                                locked = activeOrder.pickupPinLocked,
                                compact = true
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFF1F3F2),
                                border = BorderStroke(1.dp, Color(0xFFD9DFDB)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, null, tint = JagooTextSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "El comercio valida este PIN para pasar a Recogido",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = JagooTextSecondary
                                    )
                                }
                            }
                        } else {
                            // Acción principal estilo Uber Driver: deslizar para confirmar (evita toques accidentales en moto)
                            DriverSlideToConfirmButton(
                                label = "Desliza: $ctaLabel",
                                onConfirmed = {
                                    if (activeOrder.ageCheckRequired && nextStatus == "delivered" && activeOrder.ageVerifiedAt == null) {
                                        onOpenOrder(activeOrder)
                                    } else if (nextStatus.isNotBlank()) {
                                        onAdvanceActiveOrder(activeOrder, nextStatus)
                                    }
                                }
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { confirmReleaseOrder = activeOrder },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = JagooRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Rechazar envío",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = JagooRed
                            )
                        }
                    }

                    isAvailable && visibleOffers.isNotEmpty() -> {
                        val oferta = visibleOffers.first()
                        val offerNumber = (totalAvailableCount - visibleOffers.size + 1).coerceAtLeast(1)
                        val otherRestaurants = visibleOffers
                            .drop(1)
                            .map { it.restaurantName }
                            .filter { it.isNotBlank() && it != oferta.restaurantName }
                            .distinct()
                        DriverOfferBottomSheetBody(
                            oferta = oferta,
                            offerIndex = offerNumber,
                            totalOffers = totalAvailableCount.coerceAtLeast(1),
                            otherRestaurants = otherRestaurants,
                            isAccepting = isAccepting,
                            onAccept = { onAcceptOffer(oferta) },
                            onReject = { onRejectOffer(oferta) }
                        )
                    }

                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isAvailable) Color(0xFFF2F8F4) else Color(0xFFF5F6F5))
                                    .padding(14.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(if (isAvailable) Color(0xFF00AF57) else Color(0xFFE3E7E5))
                                ) {
                                    Icon(
                                        Icons.Rounded.TwoWheeler,
                                        contentDescription = null,
                                        tint = if (isAvailable) Color(0xFF111815) else Color(0xFF6B7771),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isAvailable) Color(0xFFDCFCE7) else Color(0xFFE5E7EB)
                                    ) {
                                        Text(
                                            text = if (isAvailable) "● ACTIVO EN TU ZONA" else "○ FUERA DE SERVICIO",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = if (isAvailable) Color(0xFF00AF57) else Color(0xFF555F5A),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (isAvailable) "Buscando pedidos cerca de ti" else "Conéctate para recibir pedidos",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.5.sp,
                                        color = JagooTextPrimary
                                    )
                                    Text(
                                        text = if (isAvailable) "Te avisaremos con sonido apenas llegue una oferta."
                                        else "Activa tu estado para empezar a generar ganancias hoy.",
                                        fontFamily = HelveticaFontFamily,
                                        fontSize = 12.sp,
                                        color = JagooTextSecondary
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            if (!isAvailable) {
                                Button(
                                    onClick = onToggleAvailable,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                ) {
                                    Icon(Icons.Rounded.PowerSettingsNew, null, tint = JagooInkBlack, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Conectarme ahora",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.5.sp,
                                        color = JagooInkBlack
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onRefresh,
                                    enabled = !loading,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                                    border = BorderStroke(1.2.dp, JagooInkBlack),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    if (loading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = JagooGreen,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Refresh, null, tint = JagooInkBlack, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Buscar ofertas ahora",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = JagooInkBlack
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmReleaseOrder?.let { orderToRelease ->
        AlertDialog(
            onDismissRequest = { confirmReleaseOrder = null },
            title = {
                Text(
                    "¿Rechazar este envío?",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = JagooTextPrimary
                )
            },
            text = {
                Text(
                    "El pedido de ${orderToRelease.restaurantName} volverá a estar disponible para otro repartidor.",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 13.5.sp,
                    color = JagooTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = orderToRelease
                        confirmReleaseOrder = null
                        onReleaseActiveOrder(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JagooRed)
                ) {
                    Text("Sí, rechazar", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReleaseOrder = null }) {
                    Text("Seguir con el envío", fontFamily = HelveticaFontFamily, color = JagooGreen)
                }
            }
        )
    }
}

@Composable
private fun DriverOfferBottomSheetBody(
    oferta: DriverOrderDto,
    offerIndex: Int,
    totalOffers: Int,
    otherRestaurants: List<String> = emptyList(),
    isAccepting: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    var timeLeft by remember(oferta.id) { mutableIntStateOf(30) }
    LaunchedEffect(oferta.id, isAccepting) {
        if (isAccepting) return@LaunchedEffect
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft--
        }
        onReject()
    }

    val isCash = oferta.paymentMethod.equals("cash", ignoreCase = true)
    val ganancia = oferta.driverAmount ?: 1.50
    val itemCount = oferta.items.sumOf { it.quantity }.takeIf { it > 0 }
    val businessLabel = when (oferta.businessType.lowercase()) {
        "farmacia" -> "Farmacia"
        "tienda" -> "Tienda"
        "licoreria" -> "Licorería"
        else -> "Restaurante"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "NUEVA OFERTA · $offerIndex DE $totalOffers",
                fontFamily = HelveticaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                color = Color(0xFF00AF57)
            )
            Text(
                "Expira en ${timeLeft} s",
                fontFamily = HelveticaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = if (timeLeft <= 8) Color(0xFFD32F2F) else JagooTextPrimary
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (timeLeft / 30f).coerceIn(0f, 1f) },
            color = Color(0xFF00AF57),
            trackColor = Color(0xFFE7ECE9),
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    oferta.restaurantName,
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = JagooTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (itemCount != null) "$businessLabel · pedido de $itemCount ${if (itemCount == 1) "producto" else "productos"}"
                    else "$businessLabel · entrega lista",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 12.sp,
                    color = JagooTextSecondary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "$${String.format(Locale.US, "%.2f", ganancia).replace('.', ',')}",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = JagooTextPrimary
                )
                Text(
                    "Tu ganancia",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 11.sp,
                    color = JagooTextSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Caja de 3 métricas: Distancia | Tiempo | Pago
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFFAFBFB),
            border = BorderStroke(1.dp, Color(0xFFE5E9E6)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OfferMetricCell(
                    top = oferta.zoneName?.take(12) ?: "Zona local",
                    bottom = "Sector",
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.height(28.dp).width(1.dp).background(Color(0xFFE5E9E6)))
                OfferMetricCell(
                    top = "~10 min",
                    bottom = "Tiempo",
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.height(28.dp).width(1.dp).background(Color(0xFFE5E9E6)))
                OfferMetricCell(
                    top = if (isCash) "Efectivo" else "Transfer.",
                    bottom = if (isCash && oferta.total > 0) "Cobrar $${String.format(Locale.US, "%.2f", oferta.total).replace('.', ',')}" else "Pago",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Ruta vertical: RECOGER → ENTREGAR
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 4.dp, end = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00AF57))
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(26.dp)
                        .background(Color(0xFFD5DBD7))
                )
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF00AF57))
                        .padding(2.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(JagooYellow)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("RECOGER", fontFamily = HelveticaFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = JagooTextSecondary)
                Text(
                    if (otherRestaurants.isNotEmpty()) {
                        "${oferta.restaurantName} + ${otherRestaurants.joinToString(", ")}"
                    } else {
                        oferta.restaurantName
                    },
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = JagooTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Text("ENTREGAR", fontFamily = HelveticaFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = JagooTextSecondary)
                Text(
                    oferta.deliveryAddress?.takeIf { it.isNotBlank() }
                        ?: oferta.zoneName?.takeIf { it.isNotBlank() }
                        ?: "Dirección exacta visible al aceptar",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = JagooTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Botones Rechazar + Aceptar entrega
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onReject,
                enabled = !isAccepting,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFFFF5F5)),
                border = BorderStroke(1.2.dp, Color(0xFFD32F2F)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Close, null, tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    "Rechazar",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = Color(0xFFC62828)
                )
            }
            Button(
                onClick = onAccept,
                enabled = !isAccepting,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00AF57)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .height(52.dp)
            ) {
                if (isAccepting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        "Aceptar entrega",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun OfferMetricCell(top: String, bottom: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 4.dp)
    ) {
        Text(
            top,
            fontFamily = HelveticaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = JagooTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            bottom,
            fontFamily = HelveticaFontFamily,
            fontSize = 10.sp,
            color = JagooTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DriverSlideToConfirmButton(
    label: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val thumbSize = 46.dp
    val padding = 4.dp
    val thumbPx = with(density) { thumbSize.toPx() }
    val paddingPx = with(density) { padding.toPx() }

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var dragOffsetPx by remember(label) { mutableFloatStateOf(0f) }
    val maxOffset = (trackWidthPx - thumbPx - paddingPx * 2f).coerceAtLeast(1f)
    val progress = (dragOffsetPx / maxOffset).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(JagooYellow)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .pointerInput(label, maxOffset) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragOffsetPx >= maxOffset * 0.72f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            dragOffsetPx = 0f
                            onConfirmed()
                        } else {
                            dragOffsetPx = 0f
                        }
                    },
                    onDragCancel = { dragOffsetPx = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxOffset)
                    }
                )
            }
            .padding(padding),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            fontFamily = HelveticaFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            color = JagooInkBlack.copy(alpha = (1f - progress * 0.7f).coerceIn(0.35f, 1f)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 52.dp)
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
                .size(thumbSize)
                .clip(RoundedCornerShape(12.dp))
                .background(JagooInkBlack)
        ) {
            Icon(
                imageVector = Icons.Rounded.DoubleArrow,
                contentDescription = label,
                tint = JagooYellow,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun DriverProfileTabContent(
    driverName: String,
    remotePlate: String,
    baseZoneLabel: String = "",
    isAvailable: Boolean,
    hoyGanado: Double,
    hoyEntregas: Long,
    activasCount: Int,
    onToggleAvailable: () -> Unit,
    onSavePlateToSupabase: (String) -> Unit,
    onSaveBaseZone: (label: String, lat: Double, lng: Double) -> Unit = { _, _, _ -> },
    onOpenGanancias: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("jagoo_driver_profile", Context.MODE_PRIVATE) }

    val avatarFile = remember { File(context.filesDir, "driver_avatar.jpg") }
    val vehicleFile = remember { File(context.filesDir, "driver_vehicle.jpg") }
    var avatarVersion by remember { mutableIntStateOf(if (avatarFile.exists()) 1 else 0) }
    var vehicleVersion by remember { mutableIntStateOf(if (vehicleFile.exists()) 1 else 0) }

    var vehicleModel by remember { mutableStateOf(prefs.getString("vehicle_model", "Honda XR 150") ?: "Honda XR 150") }
    var vehicleColor by remember { mutableStateOf(prefs.getString("vehicle_color", "Negro / Verde") ?: "Negro / Verde") }
    var vehiclePlate by remember {
        mutableStateOf(
            remotePlate.ifBlank { prefs.getString("vehicle_plate", "ABC-1234") ?: "ABC-1234" }
        )
    }
    LaunchedEffect(remotePlate) {
        if (remotePlate.isNotBlank()) {
            vehiclePlate = remotePlate
            prefs.edit().putString("vehicle_plate", remotePlate).apply()
        }
    }
    var showEditVehicleDialog by remember { mutableStateOf(false) }
    var showBaseZonePicker by remember { mutableStateOf(false) }

    if (showBaseZonePicker) {
        DriverBaseZonePickerModal(
            onDismiss = { showBaseZonePicker = false },
            onConfirm = { label, lat, lng ->
                onSaveBaseZone(label, lat, lng)
                showBaseZonePicker = false
            }
        )
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    avatarFile.outputStream().use { output -> input.copyTo(output) }
                }
                avatarVersion++
            }
        }
    }

    val vehiclePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    vehicleFile.outputStream().use { output -> input.copyTo(output) }
                }
                vehicleVersion++
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F7F6))
            .verticalScroll(rememberScrollState())
    ) {
        // Cabecera verde bosque con avatar editable + estado en vivo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HeaderBottomShape)
                .background(Color(0xFF00AF57))
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Column {
                Text(
                    "Mi Perfil",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = Color.White
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clickable { avatarPicker.launch("image/*") }
                    ) {
                        if (avatarVersion > 0 && avatarFile.exists()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(avatarFile)
                                    .memoryCacheKey("driver_avatar_$avatarVersion")
                                    .diskCacheKey("driver_avatar_$avatarVersion")
                                    .build(),
                                contentDescription = "Foto de perfil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .background(JagooYellow)
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .background(JagooYellow)
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = "Foto de perfil",
                                    tint = Color(0xFF00AF57),
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(26.dp)
                                .align(Alignment.BottomEnd)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = "Cambiar foto",
                                    tint = Color(0xFF00AF57),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(16.dp))

                    Column {
                        Text(
                            driverName,
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (isAvailable) Color(0xFF22C55E) else Color(0xFF9EA6A1))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isAvailable) "Conectado" else "Desconectado",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Estado de conexión
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7EAE8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Estado de conexión", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = JagooTextPrimary)
                        Text(
                            if (isAvailable) "Recibiendo ofertas" else "Actívate para recibir ofertas",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.sp,
                            color = JagooTextSecondary
                        )
                    }
                    Switch(
                        checked = isAvailable,
                        onCheckedChange = { onToggleAvailable() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF00AF57)
                        )
                    )
                }
            }

            // Zona base de operación (en mapa con pin al centro)
            Card(
                onClick = { showBaseZonePicker = true },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7EAE8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color(0xFF00AF57))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Zona base en el mapa",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = JagooTextPrimary
                            )
                            Text(
                                text = baseZoneLabel.ifBlank { "Toca para elegir tu zona base en Loja" },
                                fontFamily = HelveticaFontFamily,
                                fontSize = 12.sp,
                                color = Color(0xFF5A5A5A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        "Elegir",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFF00AF57)
                    )
                }
            }

            // Resumen de hoy
            Card(
                onClick = onOpenGanancias,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7EAE8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Payments, null, tint = Color(0xFF00AF57))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Resumen de hoy", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = JagooTextPrimary)
                            Text(
                                "$hoyEntregas entregas · $activasCount activas",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 12.sp,
                                color = JagooTextSecondary
                            )
                        }
                    }
                    Text(
                        "$${String.format(Locale.US, "%.2f", hoyGanado).replace('.', ',')}",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Color(0xFF00AF57)
                    )
                }
            }

            // Tarjeta "Mi vehículo" con foto de la moto + placa editable
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7EAE8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Área superior de foto de la moto
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                            .background(Color(0xFFE7EFE9))
                    ) {
                        if (vehicleVersion > 0 && vehicleFile.exists()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(vehicleFile)
                                    .memoryCacheKey("driver_vehicle_$vehicleVersion")
                                    .diskCacheKey("driver_vehicle_$vehicleVersion")
                                    .build(),
                                contentDescription = "Foto de mi moto",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            // Ilustración limpia de moto por defecto
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    Icons.Rounded.TwoWheeler,
                                    contentDescription = null,
                                    tint = Color(0xFF00AF57),
                                    modifier = Modifier.size(92.dp)
                                )
                            }
                        }

                        // Botón flotante blanco "Cambiar foto"
                        Surface(
                            onClick = { vehiclePicker.launch("image/*") },
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = Color(0xFF00AF57),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Cambiar foto",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF00AF57)
                                )
                            }
                        }
                    }

                    // Pie con datos de la moto + placa editable
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showEditVehicleDialog = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Mi vehículo",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = JagooTextPrimary
                            )
                            Text(
                                "Moto · $vehicleModel · $vehicleColor",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 12.sp,
                                color = JagooTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "PLACA",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp,
                                color = JagooTextSecondary
                            )
                            Spacer(Modifier.height(3.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(1.5.dp, Color(0xFF1F2937))
                            ) {
                                Text(
                                    text = vehiclePlate.uppercase(),
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    letterSpacing = 1.6.sp,
                                    color = Color(0xFF111827),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            OutlinedButton(
                onClick = onLogout,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFE53935).copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFFC62828)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Cerrar sesión",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showEditVehicleDialog) {
        var modelInput by remember { mutableStateOf(vehicleModel) }
        var colorInput by remember { mutableStateOf(vehicleColor) }
        var plateInput by remember { mutableStateOf(vehiclePlate) }

        AlertDialog(
            onDismissRequest = { showEditVehicleDialog = false },
            title = {
                Text("Datos de mi vehículo", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Marca y modelo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = colorInput,
                        onValueChange = { colorInput = it },
                        label = { Text("Color") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = plateInput,
                        onValueChange = { plateInput = it.uppercase().take(10) },
                        label = { Text("Placa (ej. ABC-1234)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vehicleModel = modelInput.trim().ifBlank { "Moto" }
                        vehicleColor = colorInput.trim().ifBlank { "Negro" }
                        vehiclePlate = plateInput.trim().uppercase().ifBlank { "ABC-1234" }
                        prefs.edit()
                            .putString("vehicle_model", vehicleModel)
                            .putString("vehicle_color", vehicleColor)
                            .putString("vehicle_plate", vehiclePlate)
                            .apply()
                        onSavePlateToSupabase(vehiclePlate)
                        showEditVehicleDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00AF57))
                ) {
                    Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditVehicleDialog = false }) {
                    Text("Cancelar", color = JagooTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            title,
            fontFamily = PoppinsFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = JagooTextPrimary,
            modifier = Modifier.semantics { heading() }
        )
    }
}

@Composable
private fun NuevaOfertaModal(
    pedido: DriverOrderDto,
    isAccepting: Boolean,
    onAceptar: () -> Unit,
    onRechazar: () -> Unit
) {
    var timeLeft by remember(pedido.id) { mutableIntStateOf(30) }

    LaunchedEffect(pedido.id, isAccepting) {
        if (isAccepting) return@LaunchedEffect
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft--
        }
        onRechazar()
    }

    Dialog(onDismissRequest = { if (!isAccepting) onRechazar() }) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Cabecera amarilla con ícono de moto
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(JagooRiderHeroBrush)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(JagooGreen)
                        ) {
                            Icon(Icons.Rounded.TwoWheeler, null, tint = Color(0xFF111815), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Nuevo pedido listo", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                            Text("Toca aceptar para tomarlo", fontFamily = HelveticaFontFamily, fontSize = 11.sp, color = JagooTextOnDark.copy(alpha = 0.8f))
                        }
                    }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                        Text(
                            "${timeLeft}s",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = JagooGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Recoger en", fontFamily = HelveticaFontFamily, fontSize = 11.sp, color = JagooTextSecondary)
                            Text(pedido.restaurantName, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = JagooTextPrimary)
                        }
                        Surface(shape = CircleShape, color = JagooGreenLight) {
                            Text(
                                gananciaTexto(pedido),
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = JagooGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    pedido.zoneName?.let {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Zona: $it", fontFamily = HelveticaFontFamily, fontSize = 13.sp, color = JagooTextSecondary)
                        }
                    }

                    Text(
                        "La dirección exacta y el contacto se muestran al aceptar.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 11.sp,
                        color = JagooTextMuted
                    )

                    LinearProgressIndicator(
                        progress = { timeLeft / 30f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = JagooGreen,
                        trackColor = Color(0xFFEAECEF)
                    )

                    Spacer(Modifier.height(2.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onRechazar,
                            enabled = !isAccepting,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Ignorar", fontFamily = HelveticaFontFamily, color = JagooTextMuted, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onAceptar,
                            enabled = !isAccepting,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                            modifier = Modifier.weight(1.4f).height(48.dp)
                        ) {
                            if (isAccepting) {
                                CircularProgressIndicator(color = Color(0xFF111815), modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Aceptando...", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, color = Color(0xFF111815))
                            } else {
                                Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF111815), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Aceptar", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, color = Color(0xFF111815))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverPedidoCard(pedido: DriverOrderDto, isMyOrder: Boolean, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(3.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isMyOrder) JagooInkBlack else Color(0xFFF2F2EF))
            ) {
                Icon(
                    imageVector = if (isMyOrder) Icons.Rounded.TwoWheeler else Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = if (isMyOrder) JagooGreen else JagooInkBlack,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    pedido.restaurantName,
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = JagooTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    businessTypeLabel(pedido.businessType),
                    fontFamily = HelveticaFontFamily,
                    fontSize = 11.sp,
                    color = JagooTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                (if (isMyOrder) pedido.deliveryAddress else pedido.zoneName?.let { "Zona: $it" })?.let {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, null, tint = JagooTextSecondary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(it, fontFamily = HelveticaFontFamily, fontSize = 11.sp, color = JagooTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isMyOrder) JagooInkBlack else JagooYellow)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isMyOrder) statusLabel(pedido.status) else "Listo para recoger",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (isMyOrder) Color.White else JagooInkBlack
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Surface(shape = RoundedCornerShape(999.dp), color = JagooGreen) {
                    Text(
                        if (isMyOrder) "$${String.format(Locale.US, "%.2f", pedido.total).replace('.', ',')}" else gananciaTexto(pedido).removePrefix("Ganas "),
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Icon(Icons.Rounded.ChevronRight, null, tint = JagooTextMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DriverDetalleScreen(
    pedido: DriverOrderDto,
    isMyOrder: Boolean,
    isAccepting: Boolean = false,
    onAceptar: () -> Unit,
    onRechazar: () -> Unit = {},
    onCambiarEstado: (String) -> Unit,
    onConfirmarEdad: ((Boolean) -> Unit) -> Unit = {},
    onSoltarPedido: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current

    fun abrirMapa(direccion: String) {
        try {
            // Navegación giro a giro directa en Google Maps (ideal para moto)
            val navUri = Uri.parse("google.navigation:q=${Uri.encode(direccion)}&mode=d")
            val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                setPackage("com.google.android.apps.maps")
            }
            if (navIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(navIntent)
            } else {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(direccion)}")))
            }
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(direccion)}")))
        }
    }

    fun abrirWhatsApp(numero: String) {
        val digits = numero.filter { it.isDigit() }
        if (digits.length < 7) return
        val e164 = when {
            digits.startsWith("593") -> digits
            digits.startsWith("0") && digits.length == 10 -> "593" + digits.drop(1)
            else -> digits
        }
        val msg = Uri.encode("Hola, soy tu repartidor de Jagoo. Voy con tu pedido #${pedido.id.take(8).uppercase()}.")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$e164?text=$msg")))
        } catch (_: Exception) {}
    }

    fun llamarTelefono(numero: String) {
        val dial = PhoneRules.dialable(numero) ?: return
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dial")))
        } catch (_: Exception) {}
    }

    Column(modifier = Modifier.fillMaxSize().background(JagooBackground)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HeaderBottomShape)
                .background(JagooRiderHeroBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = JagooInkBlack, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Pedido #${pedido.id.take(8).uppercase()}",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    statusLabel(pedido.status),
                    fontFamily = HelveticaFontFamily,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            Surface(shape = RoundedCornerShape(999.dp), color = JagooYellow) {
                Text(
                    if (isMyOrder) "$${String.format(Locale.US, "%.2f", pedido.total).replace('.', ',')}" else gananciaTexto(pedido).removePrefix("Ganas "),
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = JagooInkBlack,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (isMyOrder) {
                item {
                    DeliveryStepper(status = pedido.status)
                }
                if (pedido.status.lowercase() in setOf("pending", "accepted", "preparing", "ready")) {
                    item {
                        DriverPickupPinCard(
                            pin = pedido.pickupPin,
                            locked = pedido.pickupPinLocked,
                            compact = false
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFECEEF2)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            InfoRow(Icons.Rounded.Storefront, "Recoger en", pedido.restaurantName, Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = {
                                        openGoogleMapsDirections(
                                            context = context,
                                            lat = pedido.restaurantLat,
                                            lng = pedido.restaurantLng,
                                            fallbackQuery = "${pedido.restaurantName}, Loja, Ecuador"
                                        )
                                    },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, JagooGreen),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Navigation, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ir", fontFamily = HelveticaFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = JagooGreen)
                                }
                                PhoneRules.dialable(pedido.restaurantPhone)?.let { phone ->
                                    IconButton(onClick = { llamarTelefono(phone) }, modifier = Modifier.size(48.dp).clip(CircleShape).background(JagooGreenLight)) {
                                        Icon(Icons.Rounded.Phone, "Llamar negocio", tint = JagooGreen, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }

                        if (isMyOrder) {
                            HorizontalDivider(color = Color(0xFFECEEF2))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                InfoRow(Icons.Rounded.Person, "Cliente", pedido.customerName?.takeIf { it.isNotBlank() } ?: "Cliente", Modifier.weight(1f))
                                PhoneRules.dialable(pedido.customerPhone)?.let { phone ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        IconButton(onClick = { abrirWhatsApp(phone) }, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF25D366).copy(alpha = 0.16f))) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, "WhatsApp cliente", tint = Color(0xFF128C7E), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { llamarTelefono(phone) }, modifier = Modifier.size(44.dp).clip(CircleShape).background(JagooGreenLight)) {
                                            Icon(Icons.Rounded.Phone, "Llamar cliente", tint = JagooGreen, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        pedido.deliveryAddress?.let { address ->
                            HorizontalDivider(color = Color(0xFFECEEF2))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                InfoRow(Icons.Rounded.LocationOn, "Entregar en", address, Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        openGoogleMapsDirections(
                                            context = context,
                                            lat = pedido.deliveryLat,
                                            lng = pedido.deliveryLng,
                                            fallbackQuery = "$address, Loja, Ecuador"
                                        )
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Navigation, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ir", fontFamily = HelveticaFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        } ?: pedido.zoneName?.let { zone ->
                            HorizontalDivider(color = Color(0xFFECEEF2))
                            InfoRow(Icons.Rounded.LocationOn, "Zona de entrega", zone)
                        }

                        if (pedido.items.isNotEmpty()) {
                            HorizontalDivider(color = Color(0xFFECEEF2))
                            Text("Productos (${pedido.items.sumOf { it.quantity }})", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = JagooTextSecondary)
                            pedido.items.forEach { it2 ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = JagooInkBlack) {
                                        Text(
                                            "${it2.quantity}x",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(it2.dishName, fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = JagooTextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (!isMyOrder) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                    ) {
                        OutlinedButton(
                            onClick = onRechazar,
                            enabled = !isAccepting,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFFFF5F5)),
                            border = BorderStroke(1.2.dp, Color(0xFFD32F2F)),
                            modifier = Modifier.weight(0.42f).height(54.dp)
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rechazar", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFC62828))
                        }
                        Button(
                            onClick = onAceptar,
                            enabled = !isAccepting,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                            modifier = Modifier.weight(0.58f).height(54.dp)
                        ) {
                            if (isAccepting) {
                                CircularProgressIndicator(color = Color(0xFF111815), modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Aceptando...", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF111815))
                            } else {
                                Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF111815), modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Aceptar", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF111815))
                            }
                        }
                    }
                } else if (isMyOrder) {
                    val isFinalized = pedido.status.lowercase() in setOf("delivered", "cancelled")
                    if (pedido.ageCheckRequired && !isFinalized) {
                        val verified = pedido.ageVerifiedAt != null
                        var confirmingAge by remember(pedido.id) { mutableStateOf(false) }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = if (verified) JagooGreenLight else Color(0xFFFFF8E1)),
                            border = BorderStroke(1.dp, if (verified) JagooGreen.copy(alpha = 0.35f) else JagooYellow),
                            modifier = Modifier.fillMaxWidth().semantics {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = if (verified) {
                                    "Confirmado: quien recibe es mayor de edad"
                                } else {
                                    "Pedido de licorería: confirma que quien recibe es mayor de edad"
                                }
                            }
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (verified) Icons.Rounded.VerifiedUser else Icons.Rounded.Badge,
                                        contentDescription = null,
                                        tint = if (verified) JagooGreen else Color(0xFFE65100),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (verified) "Entrega +18 confirmada ✓" else "Entrega de licorería (+18)",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = JagooTextPrimary
                                    )
                                }
                                Text(
                                    "No pidas ni fotografíes la cédula. Solo confirma visualmente que quien recibe es mayor de edad.",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooTextSecondary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .clickable(enabled = !verified && !confirmingAge) {
                                            confirmingAge = true
                                            onConfirmarEdad { ok -> if (!ok) confirmingAge = false }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Checkbox(
                                        checked = verified || confirmingAge,
                                        onCheckedChange = { checked ->
                                            if (checked && !verified && !confirmingAge) {
                                                confirmingAge = true
                                                onConfirmarEdad { ok -> if (!ok) confirmingAge = false }
                                            }
                                        },
                                        enabled = !verified && !confirmingAge,
                                        colors = CheckboxDefaults.colors(checkedColor = JagooGreen),
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    )
                                    Text(
                                        text = "Verifiqué que quien recibe es mayor de edad",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = JagooTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (pedido.paymentMethod == "cash" && !isFinalized) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                                Icon(Icons.Rounded.Payments, null, tint = JagooGreen, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Cobrar en efectivo: $${String.format(Locale.US, "%.2f", pedido.total)}",
                                        fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = JagooInkBlack
                                    )
                                    pedido.changeDue?.let {
                                        Text(
                                            "Cambio a devolver: $${String.format(Locale.US, "%.2f", it)}",
                                            fontFamily = HelveticaFontFamily, fontSize = 12.sp, color = JagooTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    val (nextStatus, nextLabel) = nextAction(pedido.status)
                    val isCashOrder = pedido.paymentMethod.equals("cash", ignoreCase = true)
                    val effectiveLabel = if (nextStatus == "delivered") {
                        if (isCashOrder) "Entregar · PIN y cobro" else "Entregar · Validar PIN"
                    } else {
                        nextLabel
                    }
                    if (!isFinalized) {
                        if (nextStatus != null) {
                            Button(
                                onClick = { onCambiarEstado(nextStatus) },
                                enabled = !(nextStatus == "delivered" && pedido.ageCheckRequired && pedido.ageVerifiedAt == null),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = JagooYellow, contentColor = JagooInkBlack),
                                modifier = Modifier.fillMaxWidth().height(54.dp)
                            ) {
                                Icon(Icons.Rounded.TwoWheeler, null, tint = JagooInkBlack, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(effectiveLabel, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = JagooInkBlack)
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFF1F3F2),
                                border = BorderStroke(1.dp, Color(0xFFD9DFDB)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, null, tint = JagooTextSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Dicta tu PIN de recogida al negocio para habilitar «En camino al cliente»",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = JagooTextSecondary
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onSoltarPedido,
                            shape = CircleShape,
                            border = BorderStroke(1.5.dp, JagooRed.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = JagooRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rechazar envío", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = JagooRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverPickupPinCard(
    pin: String?,
    locked: Boolean,
    compact: Boolean
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, if (locked) JagooRed.copy(alpha = 0.45f) else Color(0xFFE5E5E0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 14.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (locked) JagooRed else JagooInkBlack)
                ) {
                    Icon(
                        imageVector = if (locked) Icons.Rounded.Lock else Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = if (locked) Color.White else JagooYellow,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (locked) "PIN de recogida bloqueado" else "PIN de recogida",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (locked) JagooRed else JagooInkBlack
                    )
                    Text(
                        text = if (locked) {
                            "Máximo de 3 intentos alcanzado · Administrador notificado"
                        } else {
                            "Dile este código al negocio al recoger el pedido"
                        },
                        fontFamily = HelveticaFontFamily,
                        fontSize = 11.5.sp,
                        color = JagooTextSecondary
                    )
                }
            }

            if (!locked) {
                val digits = if (!pin.isNullOrBlank() && pin.length == 4) {
                    pin.map { it.toString() }
                } else {
                    listOf("•", "•", "•", "•")
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    digits.forEach { d ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(width = if (compact) 46.dp else 52.dp, height = if (compact) 48.dp else 54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(JagooInkBlack)
                        ) {
                            Text(
                                text = d,
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (compact) 20.sp else 22.sp,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

