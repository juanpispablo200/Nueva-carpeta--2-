package com.jagoo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jagoo.app.data.ActiveOrder
import com.jagoo.app.data.OrderStatusStep
import com.jagoo.app.data.OrderTimelineItem
import com.jagoo.app.data.remote.OrderDto
import com.jagoo.app.data.remote.SupabaseClient
import com.jagoo.app.data.remote.buildTimeline
import com.jagoo.app.ui.components.CourierCard
import com.jagoo.app.ui.components.JagooHeader
import com.jagoo.app.ui.components.OrderStatusBanner
import com.jagoo.app.ui.components.OrderTimeline
import com.jagoo.app.ui.screens.MapaTrackingScreen
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.JagooYellowBadge
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.CartViewModel
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.Locale

/** Respuesta de la RPC get_order_contact (solo los campos que usa el cliente). */
@Serializable
private data class OrderContactDto(
    @SerialName("courier_name")    val courierName: String? = null,
    @SerialName("courier_vehicle") val courierVehicle: String? = null,
    @SerialName("courier_plate")   val courierPlate: String? = null
)

@Composable
fun OrderTrackingScreen(
    cartViewModel: CartViewModel,
    onExploreRestaurants: () -> Unit = {},
    onOrderDelivered: (orderId: String, restaurantName: String, courierName: String?) -> Unit = { _, _, _ -> }
) {
    val activeOrder by cartViewModel.activeOrder.collectAsState()

    // ── Sincronización en vivo: Realtime + consulta inmediata + respaldo cada 5 s ──
    var liveOrder by remember(activeOrder?.id) { mutableStateOf<ActiveOrder?>(null) }
    var deliveredNotified by remember(activeOrder?.id) { mutableStateOf(false) }

    LaunchedEffect(activeOrder?.id) {
        val orderId = activeOrder?.id ?: return@LaunchedEffect
        val supabase = SupabaseClient.client

        suspend fun applyStatusUpdate(
            newStatus: String,
            hasCourier: Boolean,
            paymentStatus: String?,
            prescriptionStatus: String?,
            cancelReason: String?
        ) {
            val current = liveOrder ?: activeOrder ?: return
            val newStep = when (newStatus) {
                "pending", "accepted" -> OrderStatusStep.CONFIRMED
                "preparing"           -> OrderStatusStep.PREPARING
                "ready"               -> OrderStatusStep.READY
                "picked_up",
                "on_the_way"          -> OrderStatusStep.IN_TRANSIT
                "delivered"           -> OrderStatusStep.DELIVERED
                else                  -> current.statusStep
            }

            var courierInfo = current.courier
            if (hasCourier && courierInfo == null && newStatus != "cancelled") {
                try {
                    val rows = supabase.postgrest
                        .rpc("get_order_contact", kotlinx.serialization.json.buildJsonObject {
                            put("p_order_id", kotlinx.serialization.json.JsonPrimitive(orderId))
                        })
                        .decodeList<OrderContactDto>()
                    val c = rows.firstOrNull()
                    if (c != null && !c.courierName.isNullOrBlank()) {
                        courierInfo = com.jagoo.app.data.CourierInfo(
                            name    = c.courierName,
                            vehicle = c.courierVehicle.orEmpty(),
                            plate   = c.courierPlate.orEmpty()
                        )
                    }
                } catch (_: Exception) {}
                if (courierInfo == null && newStatus == "delivered") {
                    courierInfo = com.jagoo.app.data.CourierInfo(
                        name    = "Repartidor Jagoo",
                        vehicle = "",
                        plate   = ""
                    )
                }
            }

            val updatedOrder = current.copy(
                statusStep         = newStep,
                timelineItems      = buildTimeline(newStatus),
                courier            = courierInfo,
                rawStatus          = newStatus,
                paymentStatus      = paymentStatus ?: current.paymentStatus,
                prescriptionStatus = prescriptionStatus ?: current.prescriptionStatus,
                cancelReason       = cancelReason ?: current.cancelReason
            )
            liveOrder = updatedOrder

            if (newStatus == "cancelled" || newStatus == "rejected") {
                cartViewModel.onOrderCancelledDetected(updatedOrder)
                return
            }

            if (newStep == OrderStatusStep.DELIVERED && !deliveredNotified && !cartViewModel.isOrderRated(orderId)) {
                deliveredNotified = true
                cartViewModel.consumePendingRatingOrder()
                cartViewModel.refreshOrderHistory()
                onOrderDelivered(orderId, current.restaurantName, courierInfo?.name ?: if (hasCourier) "Repartidor Jagoo" else null)
            }
        }

        // 1. Escucha en tiempo real (WebSocket)
        val channel = supabase.realtime.channel("order-$orderId")
        val realtimeJob = launch {
            try {
                channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
                    table = "orders"
                }.onEach { update ->
                    val recordId = update.record["id"]?.toString()?.trim('"') ?: return@onEach
                    if (recordId != orderId) return@onEach
                    val newStatus = update.record["status"]?.toString()?.trim('"') ?: return@onEach
                    val hasCourier = update.record["courier_id"]?.toString()?.trim('"')
                        ?.let { it.isNotBlank() && it != "null" } == true
                    fun field(name: String) = update.record[name]?.toString()?.trim('"')?.takeIf { it != "null" }
                    applyStatusUpdate(
                        newStatus = newStatus,
                        hasCourier = hasCourier,
                        paymentStatus = field("payment_status"),
                        prescriptionStatus = field("prescription_status"),
                        cancelReason = field("cancel_reason")
                    )
                }.launchIn(this)
                channel.subscribe()
            } catch (_: Exception) {}
        }

        // 2. Consulta inmediata + respaldo automático cada 5 segundos (por si el WebSocket se desconecta)
        try {
            while (true) {
                try {
                    val row = supabase.from("orders")
                        .select { filter { eq("id", orderId) } }
                        .decodeSingleOrNull<OrderDto>()
                    if (row != null) {
                        applyStatusUpdate(
                            newStatus = row.status,
                            hasCourier = !row.courierId.isNullOrBlank(),
                            paymentStatus = row.paymentStatus,
                            prescriptionStatus = row.prescriptionStatus,
                            cancelReason = row.cancelReason
                        )
                        if (row.status == "delivered" || row.status == "cancelled") break
                    }
                } catch (_: Exception) {}
                kotlinx.coroutines.delay(5_000L)
            }
        } finally {
            realtimeJob.cancel()
            try { channel.unsubscribe() } catch (_: Exception) {}
        }
    }

    // Usar liveOrder si existe (tiene el status más reciente), si no usar activeOrder
    val displayOrder = liveOrder ?: activeOrder

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        JagooHeader(
            showAddressPill = false,
            showGreeting = false
        )

        // Banner animado de cambio de estado
        OrderStatusBanner(statusStep = displayOrder?.statusStep)

        if (displayOrder == null) {
            // ── Estado vacío: sin pedido activo ──────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(JagooSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(JagooYellow.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = JagooGreen,
                        modifier = Modifier.size(50.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "No tienes ningún pedido activo",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = JagooTextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Cuando realices un pedido, podrás seguir su estado en tiempo real aquí.",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 13.sp,
                    color = JagooTextMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onExploreRestaurants,
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = "Ver negocios",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = JagooGreen
                    )
                }
            }
        } else {
            val order = displayOrder

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = JagooSpacing.md, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── Tarjeta Hero Unificada (Tiempo 25 min + Estado + Negocio) ──
                val statusLabel = com.jagoo.app.data.OrderStatusText.label(order)
                val statusDesc  = com.jagoo.app.data.OrderStatusText.description(order)
                val heroBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(Color(0xFF0A4A23), Color(0xFF136B36))
                )

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Bloque amarillo de tiempo estimado
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(82.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(JagooYellow)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${order.estimatedMinutes}",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 30.sp,
                                        color = Color(0xFF0A4A23),
                                        lineHeight = 30.sp
                                    )
                                    Text(
                                        text = "min",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color(0xFF0A4A23)
                                    )
                                }
                            }

                            // Píldora de estado + titular + llegada aprox
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.TwoWheeler,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(JagooYellowBadge)
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color(0xFF0A4A23)
                                        )
                                    }
                                }
                                Text(
                                    text = statusDesc,
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    lineHeight = 19.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "Llegada aprox. ~${order.estimatedMinutes} min",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }
                        }

                        // Fila inferior del negocio dentro del mismo Hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(JagooYellow)
                                    .padding(2.dp)
                            ) {
                                AsyncImage(
                                    model = order.restaurantLogoUrl,
                                    contentDescription = order.restaurantName,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = order.restaurantName,
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                                val itemCountText = if (order.items.isNotEmpty()) {
                                    "${order.items.sumOf { it.quantity }} productos"
                                } else {
                                    "Pedido activo"
                                }
                                Text(
                                    text = "Pedido ${com.jagoo.app.data.orderNumber(order.id)} · $itemCountText",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                // ── Timeline ──────────────────────────────────────────────────
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        OrderTimeline(items = order.timelineItems)
                    }
                }

                // ── Mapa en tiempo real (solo cuando está en camino) ──────────
                if (order.statusStep == OrderStatusStep.IN_TRANSIT) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MapaTrackingScreen(
                            cartViewModel = cartViewModel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // ── Repartidor ────────────────────────────────────────────────
                if (order.courier != null) {
                    CourierCard(
                        name        = order.courier.name.ifBlank { "Repartidor asignado" },
                        vehicleInfo = listOfNotNull(
                            order.courier.vehicle.ifBlank { null },
                            order.courier.plate.ifBlank { null }
                        ).joinToString(" · ").ifBlank { "Jagoo Delivery" }
                    )
                }

                // ── Resumen del pedido (ahora clickeable para ver el detalle completo) ──
                var showOrderDetail by remember(order.id) { mutableStateOf(false) }
                Card(
                    onClick = { showOrderDetail = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ShoppingBag,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(JagooSpacing.sm))
                            val qtyLabel = if (order.items.isNotEmpty()) "${order.items.sumOf { it.quantity }} productos" else "Pedido"
                            Text(
                                text = "$qtyLabel · $${
                                    String.format(Locale.US, "%.2f", order.total).replace('.', ',')
                                } · ${if (order.paymentMethod == "transfer") "Transferencia" else "Efectivo"}",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = JagooTextPrimary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Ver detalle",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = JagooGreen
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (showOrderDetail) {
                    AlertDialog(
                        onDismissRequest = { showOrderDetail = false },
                        title = {
                            Text(
                                text = "Detalle del pedido",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = JagooGreen
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${order.restaurantName} · ${com.jagoo.app.data.orderNumber(order.id)}",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = JagooTextPrimary
                                )
                                Text(
                                    text = "Pago: ${if (order.paymentMethod == "transfer") "Transferencia bancaria" else "Efectivo"}",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooTextMuted
                                )
                                if (order.items.isNotEmpty()) {
                                    HorizontalDivider()
                                    order.items.forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${item.quantity}× ${item.dish.name}",
                                                fontFamily = HelveticaFontFamily,
                                                fontSize = 13.sp,
                                                color = JagooTextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "$${String.format(Locale.US, "%.2f", item.totalPrice)}",
                                                fontFamily = HelveticaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                color = JagooTextPrimary
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Total",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = JagooGreen
                                    )
                                    Text(
                                        text = "$${String.format(Locale.US, "%.2f", order.total)}",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = JagooGreen
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showOrderDetail = false }) {
                                Text("Cerrar", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, color = JagooGreen)
                            }
                        }
                    )
                }

                // ── Botón visible para calificar cuando el pedido ya fue entregado ──
                if (order.statusStep == OrderStatusStep.DELIVERED) {
                    Button(
                        onClick = {
                            onOrderDelivered(
                                order.id,
                                order.restaurantName,
                                order.courier?.name
                            )
                        },
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Calificar pedido y repartidor",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = JagooGreen
                        )
                    }
                }
            }
        }
    }
}
