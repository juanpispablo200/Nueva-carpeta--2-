package com.jagoo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jagoo.app.data.OrderStatusStep
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooTextSecondary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.JagooHeaderBrush
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.CartViewModel
import java.util.Locale

@Composable
fun OrderHistoryScreen(
    cartViewModel: CartViewModel,
    onBackClick: () -> Unit,
    onReorder: (restaurantId: String) -> Unit = {},
    onRateOrder: (orderId: String, restaurantName: String, courierName: String?) -> Unit = { _, _, _ -> }
) {
    val history        by cartViewModel.orderHistory.collectAsState()
    val historyLoading by cartViewModel.historyLoading.collectAsState()
    val historyError   by cartViewModel.historyError.collectAsState()
    val ratedIds       by cartViewModel.ratedOrderIdsFlow.collectAsState()

    LaunchedEffect(Unit) {
        cartViewModel.refreshOrderHistory()
        cartViewModel.loadRatedOrderIds()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        // Header oscuro (#0F1A14 -> #0D2619)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(JagooHeaderBrush)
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Regresar",
                    tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Default.History, contentDescription = null,
                tint = JagooGreen, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text("Historial de Pedidos",
                fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold,
                fontSize = 18.sp, color = Color.White,
                modifier = Modifier.semantics { heading() })
        }

        // Estado de carga
        if (historyLoading) {
            Box(
                Modifier.fillMaxSize().semantics { contentDescription = "Cargando historial de pedidos" },
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = JagooGreen)
            }
            return@Column
        }

        // Estado de error con retry
        if (historyError != null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(JagooSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("⚠️", fontSize = 40.sp, modifier = Modifier.clearAndSetSemantics {})
                Spacer(Modifier.height(12.dp))
                Text(historyError!!, fontFamily = HelveticaFontFamily,
                    fontSize = 15.sp, color = JagooTextMuted, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { cartViewModel.refreshOrderHistory() },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Reintentar", color = Color.White,
                        fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold)
                }
            }
            return@Column
        }

        // Estado vacío
        if (history.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(JagooSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(100.dp).clip(CircleShape)
                        .background(Color.White)
                ) {
                    Icon(Icons.Default.Restaurant, contentDescription = null,
                        tint = JagooGreen, modifier = Modifier.size(50.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Aún no tienes pedidos anteriores",
                    fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold,
                    fontSize = 18.sp, color = JagooTextPrimary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Los pedidos realizados aparecerán aquí.",
                    fontFamily = HelveticaFontFamily, fontSize = 13.sp,
                    color = JagooTextMuted, textAlign = TextAlign.Center)
            }
            return@Column
        }

        // Lista de pedidos
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(history, key = { it.id }) { order ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = order.restaurantLogoUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(order.restaurantName,
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp, color = JagooTextPrimary)
                                    Text("Pedido ${com.jagoo.app.data.orderNumber(order.id)}",
                                        fontFamily = HelveticaFontFamily,
                                        fontSize = 11.sp, color = JagooTextSecondary)
                                }
                            }

                            // Badge con estado real del pedido
                            val (badgeText, badgeColor) = if (order.rawStatus == "cancelled" || order.rawStatus == "rejected") {
                                "Cancelado" to JagooRed
                            } else {
                                when (order.statusStep) {
                                    OrderStatusStep.CONFIRMED  -> "Confirmado" to JagooGreen
                                    OrderStatusStep.PREPARING  -> "En cocina" to Color(0xFFBF360C)
                                    OrderStatusStep.READY      -> "Listo" to Color(0xFF7B1FA2)
                                    OrderStatusStep.IN_TRANSIT -> "En camino" to Color(0xFF1565C0)
                                    OrderStatusStep.DELIVERED  -> "Entregado" to JagooGreen
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(badgeColor.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(badgeText,
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp, color = badgeColor)
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Total: $${String.format(Locale.US, "%.2f", order.total).replace('.', ',')}",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp, color = JagooGreen
                                )
                                Text(
                                    "${order.items.size} plato${if (order.items.size != 1) "s" else ""}",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.sp, color = JagooTextMuted
                                )
                            }

                            // "Calificar" (si no ha sido calificado aún) + "Volver a Pedir"
                            if (order.statusStep == OrderStatusStep.DELIVERED && order.rawStatus == "delivered") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (order.id !in ratedIds) {
                                        Button(
                                            onClick = {
                                                cartViewModel.resolveOrderForRating(order) { id, rest, courier ->
                                                    onRateOrder(id, rest, courier)
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = JagooInkBlack),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Calificar",
                                                fontFamily = HelveticaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp, color = Color.White)
                                        }
                                    }
                                    Button(
                                        onClick = { onReorder(order.restaurantId) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Volver a Pedir",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp, color = JagooInkBlack)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
