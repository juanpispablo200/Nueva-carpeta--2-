package com.jagoo.driver.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.jagoo.driver.data.IdAgeResult
import com.jagoo.driver.data.IdAgeVerifier
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.jagoo.driver.ui.theme.*
import com.jagoo.driver.util.PhoneRules
import com.jagoo.driver.viewmodel.DriverRepartidorViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DriverRepartidorScreen(
    repartidorViewModel: DriverRepartidorViewModel,
    onNavigateToGanancias: () -> Unit,
    onLogout: () -> Unit
) {
    val isAvailable        by repartidorViewModel.isAvailable.collectAsState()
    val disponibles        by repartidorViewModel.pedidosDisponibles.collectAsState()
    val misPedidos         by repartidorViewModel.misPedidos.collectAsState()
    val earningsToday      by repartidorViewModel.earnings.collectAsState()
    val loading            by repartidorViewModel.loading.collectAsState()
    val error              by repartidorViewModel.error.collectAsState()
    val pendingOpenOrderId by repartidorViewModel.pendingOpenOrderId.collectAsState()

    LaunchedEffect(Unit) {
        repartidorViewModel.cargarGanancias("today")
    }

    var pedidoOferta    by remember { mutableStateOf<DriverOrderDto?>(null) }
    var pedidoDetalleId by remember { mutableStateOf<String?>(null) }
    var isAccepting     by remember { mutableStateOf(false) }
    var errorDialog     by remember { mutableStateOf<String?>(null) }

    val pedidoDetalle = remember(pedidoDetalleId, misPedidos, disponibles) {
        pedidoDetalleId?.let { id ->
            misPedidos.firstOrNull { it.id == id } ?: disponibles.firstOrNull { it.id == id }
        }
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
            pedidoOferta = null
            pedidoDetalleId = found.id
            repartidorViewModel.consumePendingOrderId()
        }
    }

    // Modal de Nueva Oferta con contador de 30s (solo si no está aceptando ni viendo un detalle)
    LaunchedEffect(disponibles, isAvailable, misPedidos, pedidoDetalleId, isAccepting) {
        if (isAvailable && disponibles.isNotEmpty() && misPedidos.isEmpty() && pedidoDetalleId == null && !isAccepting) {
            pedidoOferta = disponibles.first()
        } else if (disponibles.isEmpty() && !isAccepting) {
            pedidoOferta = null
        }
    }

    errorDialog?.let { msg ->
        AlertDialog(
            onDismissRequest = { errorDialog = null },
            title = { Text("Aviso de Entrega", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold) },
            text  = { Text(msg, fontFamily = PoppinsFontFamily) },
            confirmButton = { TextButton(onClick = { errorDialog = null }) { Text("OK", color = JagooGreen) } }
        )
    }

    // Modal Nueva Oferta estilo Rider moderno
    pedidoOferta?.let { oferta ->
        NuevaOfertaModal(
            pedido = oferta,
            isAccepting = isAccepting,
            onAceptar = {
                if (isAccepting) return@NuevaOfertaModal
                isAccepting = true
                repartidorViewModel.aceptarPedido(
                    orderId = oferta.id,
                    onSuccess = {
                        isAccepting = false
                        pedidoOferta = null
                        pedidoDetalleId = oferta.id
                    },
                    onError = { msg ->
                        isAccepting = false
                        pedidoOferta = null
                        errorDialog = msg
                    }
                )
            },
            onRechazar = {
                if (!isAccepting) pedidoOferta = null
            }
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
            onCambiarEstado = { nuevoStatus ->
                repartidorViewModel.cambiarEstado(pedido.id, nuevoStatus)
                if (nuevoStatus == "delivered") {
                    pedidoDetalleId = null
                }
            },
            onConfirmarEdad = {
                repartidorViewModel.confirmarEdad(pedido.id)
            },
            onBack = { pedidoDetalleId = null }
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF2F3F5))
    ) {
        // ── Header premium oscuro estilo profesional ───────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HeaderBottomShape)
                .background(JagooRiderHeroBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(JagooYellow)
                        ) {
                            Icon(Icons.Rounded.TwoWheeler, contentDescription = null, tint = JagooGreenDark, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Jagoo Rider", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White, modifier = Modifier.semantics { heading() })
                            Text("Panel de entregas", fontFamily = PoppinsFontFamily, fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(onClick = onNavigateToGanancias, shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.12f), modifier = Modifier.heightIn(min = 38.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Icon(Icons.Rounded.Payments, "Ganancias", tint = JagooYellow, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Ganancias", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color.White)
                            }
                        }
                        IconButton(onClick = onLogout, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.12f))) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, "Cerrar sesión", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = if (isAvailable) 0.08f else 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = isAvailable, role = Role.Switch, onValueChange = { repartidorViewModel.toggleDisponible() })
                        .semantics { contentDescription = if (isAvailable) "Estado: En línea" else "Estado: Desconectado" }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(if (isAvailable) JagooOnline else JagooOffline))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isAvailable) "En línea" else "Desconectado",
                                    fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                                    color = if (isAvailable) JagooYellow else Color.White.copy(alpha = 0.55f)
                                )
                                Text(
                                    text = if (isAvailable) "Recibiendo pedidos cercanos" else "Actívate para recibir entregas",
                                    fontFamily = PoppinsFontFamily, fontSize = 11.sp, color = Color.White.copy(alpha = 0.4f)
                                )
                            }
                        }
                        Switch(
                            checked = isAvailable, onCheckedChange = null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = JagooGreenDark, checkedTrackColor = JagooYellow,
                                uncheckedThumbColor = Color.White.copy(alpha = 0.4f), uncheckedTrackColor = Color.White.copy(alpha = 0.18f)
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // ── Barra KPI en vivo de la jornada del repartidor ────────────
                val hoyEntregas = earningsToday?.totalDeliveries ?: 0L
                val hoyGanado = earningsToday?.totalEarnings ?: 0.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onNavigateToGanancias,
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text("Ganado hoy", fontFamily = PoppinsFontFamily, fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
                            Text(
                                "$${String.format(Locale.US, "%.2f", hoyGanado).replace('.', ',')}",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = JagooYellow
                            )
                        }
                    }
                    Surface(
                        onClick = onNavigateToGanancias,
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text("Entregas hoy", fontFamily = PoppinsFontFamily, fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
                            Text(
                                "$hoyEntregas",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text("Activas", fontFamily = PoppinsFontFamily, fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
                            Text(
                                "${misPedidos.size}",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (misPedidos.isNotEmpty()) JagooOnline else Color.White
                            )
                        }
                    }
                }
            }
        }

        if (loading && misPedidos.isEmpty() && disponibles.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = JagooGreen)
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (misPedidos.isNotEmpty()) {
                item {
                    SectionHeader(
                        icon = Icons.Rounded.TwoWheeler,
                        title = "Entregas activas (${misPedidos.size})"
                    )
                }
                items(misPedidos, key = { it.id }) { pedido ->
                    DriverPedidoCard(pedido = pedido, isMyOrder = true, onClick = { pedidoDetalleId = pedido.id })
                }
                item { Spacer(Modifier.height(4.dp)) }
            }

            item {
                SectionHeader(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Ofertas disponibles (${disponibles.size})"
                )
            }

            if (disponibles.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFECEEF2)),
                        elevation = CardDefaults.cardElevation(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(JagooGreenLight)
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(JagooGreen)
                                ) {
                                    Icon(Icons.Rounded.TwoWheeler, null, tint = JagooYellow, modifier = Modifier.size(28.dp))
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                if (isAvailable) "Todo tranquilo por aqui" else "Estas desconectado",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = JagooTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (isAvailable) "No hay pedidos en tu zona. Te avisamos al llegar uno." else "Activa el switch de arriba para empezar.",
                                fontFamily = PoppinsFontFamily,
                                fontSize = 12.sp,
                                color = JagooTextMuted,
                                textAlign = TextAlign.Center
                            )
                            if (isAvailable) {
                                Spacer(Modifier.height(16.dp))
                                Surface(shape = CircleShape, color = JagooOnline.copy(alpha = 0.12f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
                                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(JagooOnline))
                                        Spacer(Modifier.width(7.dp))
                                        Text("En linea - Esperando pedidos", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = JagooOnline)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(disponibles, key = { it.id }) { pedido ->
                    DriverPedidoCard(pedido = pedido, isMyOrder = false, onClick = { pedidoDetalleId = pedido.id })
                }
            }

            item {
                TextButton(
                    onClick = { repartidorViewModel.cargarPedidos() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Actualizar lista", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, color = JagooGreen, fontSize = 13.sp)
                }
            }
        }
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
                            Icon(Icons.Rounded.TwoWheeler, null, tint = JagooYellow, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Nuevo pedido listo", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                            Text("Toca aceptar para tomarlo", fontFamily = PoppinsFontFamily, fontSize = 11.sp, color = JagooTextOnDark.copy(alpha = 0.8f))
                        }
                    }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                        Text(
                            "${timeLeft}s",
                            fontFamily = PoppinsFontFamily,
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
                            Text("Recoger en", fontFamily = PoppinsFontFamily, fontSize = 11.sp, color = JagooTextSecondary)
                            Text(pedido.restaurantName, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = JagooTextPrimary)
                        }
                        Surface(shape = CircleShape, color = JagooGreenLight) {
                            Text(
                                gananciaTexto(pedido),
                                fontFamily = PoppinsFontFamily,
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
                            Text("Zona: $it", fontFamily = PoppinsFontFamily, fontSize = 13.sp, color = JagooTextSecondary)
                        }
                    }

                    Text(
                        "La dirección exacta y el contacto se muestran al aceptar.",
                        fontFamily = PoppinsFontFamily,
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
                            Text("Ignorar", fontFamily = PoppinsFontFamily, color = JagooTextMuted, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onAceptar,
                            enabled = !isAccepting,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                            modifier = Modifier.weight(1.4f).height(48.dp)
                        ) {
                            if (isAccepting) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Aceptando...", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.CheckCircle, null, tint = JagooYellow, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Aceptar", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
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
        elevation = CardDefaults.cardElevation(2.dp),
        border = BorderStroke(1.dp, if (isMyOrder) JagooGreen.copy(alpha = 0.25f) else Color(0xFFECEEF2)),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isMyOrder) JagooGreen else JagooYellow.copy(alpha = 0.35f))
            ) {
                Icon(
                    imageVector = if (isMyOrder) Icons.Rounded.TwoWheeler else Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = if (isMyOrder) JagooYellow else JagooGreen,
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
                    fontFamily = PoppinsFontFamily,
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
                        Text(it, fontFamily = PoppinsFontFamily, fontSize = 11.sp, color = JagooTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isMyOrder) JagooGreenLight else JagooYellow.copy(alpha = 0.45f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isMyOrder) statusLabel(pedido.status) else "Listo para recoger",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (isMyOrder) JagooGreen else JagooTextPrimary
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Surface(shape = CircleShape, color = JagooGreenLight) {
                    Text(
                        if (isMyOrder) "$${String.format(Locale.US, "%.2f", pedido.total).replace('.', ',')}" else gananciaTexto(pedido).removePrefix("Ganas "),
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = JagooGreen,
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
    onCambiarEstado: (String) -> Unit,
    onConfirmarEdad: () -> Unit = {},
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

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF2F3F5))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HeaderBottomShape)
                .background(JagooRiderHeroBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = JagooGreen, modifier = Modifier.size(20.dp))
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
                    fontFamily = PoppinsFontFamily,
                    fontSize = 11.sp,
                    color = JagooTextOnDark.copy(alpha = 0.8f)
                )
            }
            Surface(shape = CircleShape, color = JagooGreen) {
                Text(
                    if (isMyOrder) "$${String.format(Locale.US, "%.2f", pedido.total).replace('.', ',')}" else gananciaTexto(pedido).removePrefix("Ganas "),
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = JagooYellow,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isMyOrder) {
                item {
                    DeliveryStepper(status = pedido.status)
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
                            PhoneRules.dialable(pedido.restaurantPhone)?.let { phone ->
                                IconButton(onClick = { llamarTelefono(phone) }, modifier = Modifier.size(44.dp).clip(CircleShape).background(JagooGreenLight)) {
                                    Icon(Icons.Rounded.Phone, "Llamar negocio", tint = JagooGreen, modifier = Modifier.size(18.dp))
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
                                            Icon(Icons.Rounded.Chat, "WhatsApp cliente", tint = Color(0xFF128C7E), modifier = Modifier.size(18.dp))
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
                                    onClick = { abrirMapa(address) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Rounded.Navigation, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ir", fontFamily = PoppinsFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        } ?: pedido.zoneName?.let { zone ->
                            HorizontalDivider(color = Color(0xFFECEEF2))
                            InfoRow(Icons.Rounded.LocationOn, "Zona de entrega", zone)
                        }

                        if (pedido.items.isNotEmpty()) {
                            HorizontalDivider(color = Color(0xFFECEEF2))
                            Text("Productos (${pedido.items.sumOf { it.quantity }})", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = JagooTextSecondary)
                            pedido.items.forEach { it2 ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = JagooYellow.copy(alpha = 0.45f)) {
                                        Text(
                                            "${it2.quantity}x",
                                            fontFamily = PoppinsFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = JagooGreen,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(it2.dishName, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = JagooTextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (!isMyOrder && pedido.status == "ready") {
                    Button(
                        onClick = onAceptar,
                        enabled = !isAccepting,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(54.dp)
                    ) {
                        if (isAccepting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Aceptando pedido...", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.CheckCircle, null, tint = JagooYellow, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Aceptar pedido", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                        }
                    }
                } else if (isMyOrder) {
                    if (pedido.ageCheckRequired) {
                        val verified = pedido.ageVerifiedAt != null
                        var idScanLoading by remember(pedido.id) { mutableStateOf(false) }
                        var idScanError by remember(pedido.id) { mutableStateOf<String?>(null) }
                        val idScope = rememberCoroutineScope()

                        fun handleDriverIdScan(res: IdAgeResult) {
                            idScanLoading = false
                            when (res) {
                                is IdAgeResult.Adult -> {
                                    idScanError = null
                                    onConfirmarEdad()
                                }
                                is IdAgeResult.Minor -> {
                                    idScanError = "Menor de edad (${res.age} años). No entregar el pedido."
                                }
                                is IdAgeResult.Unreadable -> {
                                    idScanError = res.reason
                                }
                            }
                        }

                        val idCameraLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.TakePicturePreview()
                        ) { bitmap ->
                            if (bitmap != null) {
                                idScanLoading = true
                                idScanError = null
                                idScope.launch { handleDriverIdScan(IdAgeVerifier.verifyFromBitmap(bitmap)) }
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = if (verified) JagooGreenLight else Color(0xFFFFF8E1)),
                            border = BorderStroke(1.dp, if (verified) JagooGreen.copy(alpha = 0.3f) else JagooYellow),
                            modifier = Modifier.fillMaxWidth().semantics {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = if (verified) "Edad verificada" else "Alerta: verificar la cédula del cliente al entregar"
                            }
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (verified) Icons.Rounded.VerifiedUser else Icons.Rounded.Badge,
                                        contentDescription = null,
                                        tint = if (verified) JagooGreen else Color(0xFFE65100),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (verified) "Cédula verificada (+18)" else "Escanear cédula al entregar (+18)",
                                        fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = JagooTextPrimary
                                    )
                                }
                                if (!verified) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Toma una foto de la cédula del cliente para validar automáticamente que es mayor de 18 años.",
                                        fontFamily = PoppinsFontFamily, fontSize = 12.sp, color = JagooTextSecondary
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    if (idScanLoading) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = JagooGreen, strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Validando cédula…", fontFamily = PoppinsFontFamily, fontSize = 12.sp, color = JagooGreen)
                                        }
                                    } else {
                                        Button(
                                            onClick = { idCameraLauncher.launch(null) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.CameraAlt, null, tint = JagooYellow, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Escanear cédula (+18)", color = Color.White, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (idScanError != null) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(idScanError!!, fontFamily = PoppinsFontFamily, fontSize = 12.sp, color = JagooRed)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (pedido.paymentMethod == "cash") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = JagooGreenLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                                Icon(Icons.Rounded.Payments, null, tint = JagooGreen, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Cobrar en efectivo: $${String.format(Locale.US, "%.2f", pedido.total)}",
                                        fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = JagooGreen
                                    )
                                    pedido.changeDue?.let {
                                        Text(
                                            "Cambio a devolver: $${String.format(Locale.US, "%.2f", it)}",
                                            fontFamily = PoppinsFontFamily, fontSize = 12.sp, color = JagooTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    val (nextStatus, nextLabel) = nextAction(pedido.status)
                    if (nextStatus != null) {
                        Button(
                            onClick = { onCambiarEstado(nextStatus) },
                            enabled = !(nextStatus == "delivered" && pedido.ageCheckRequired && pedido.ageVerifiedAt == null),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                            modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(54.dp)
                        ) {
                            Icon(Icons.Rounded.TwoWheeler, null, tint = JagooYellow, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(nextLabel, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryStepper(status: String) {
    val steps = listOf(
        "picked_up" to "Recogido",
        "on_the_way" to "En camino",
        "delivered" to "Entregado"
    )
    val currentIdx = when (status) {
        "ready" -> -1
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
                        fontFamily = PoppinsFontFamily,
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
private fun InfoRow(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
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
            Text(label, fontFamily = PoppinsFontFamily, fontSize = 10.sp, color = JagooTextSecondary)
            Text(value, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = JagooTextPrimary)
        }
    }
}

private fun gananciaTexto(p: DriverOrderDto): String =
    p.driverAmount?.let { "Ganas $" + String.format(Locale.US, "%.2f", it).replace('.', ',') } ?: "Ganancia por definir"

private fun statusLabel(status: String) = when (status) {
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
private fun businessTypeLabel(type: String) = when (type) {
    "tienda"    -> "🛒 Tienda"
    "farmacia"  -> "💊 Medicamentos"
    "licoreria" -> "🍷 Licorería"
    else        -> "🍽️ Restaurante"
}

private fun nextAction(status: String): Pair<String?, String> = when (status) {
    "ready"      -> "picked_up"  to "Marcar como recogido"
    "picked_up"  -> "on_the_way" to "Marcar en camino"
    "on_the_way" -> "delivered"  to "Marcar como entregado"
    else         -> null to ""
}


