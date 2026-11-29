package com.jagoo.driver.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.driver.ui.theme.*
import com.jagoo.driver.viewmodel.DriverRepartidorViewModel
import java.util.Locale

@Composable
fun DriverGananciasScreen(
    repartidorViewModel: DriverRepartidorViewModel,
    onBackClick: () -> Unit
) {
    val entregas  by repartidorViewModel.historialEntregas.collectAsState()
    val earnings  by repartidorViewModel.earnings.collectAsState()
    val loading   by repartidorViewModel.loading.collectAsState()

    var selectedPeriod by remember { mutableStateOf("all") }
    val periods = listOf("today" to "Hoy", "week" to "Semana", "month" to "Mes", "all" to "Total")

    LaunchedEffect(selectedPeriod) {
        repartidorViewModel.cargarGanancias(selectedPeriod)
    }

    val totalEntregas  = earnings?.totalDeliveries ?: entregas.size.toLong()
    val tarifaEntrega  = earnings?.feePerDelivery  ?: 1.50
    val gananciaTotal  = earnings?.totalEarnings   ?: (entregas.size * 1.50)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        // Hero oscuro unificado con DriverRepartidorScreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HeaderBottomShape)
                .background(JagooRiderHeroBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Default.Payments, null, tint = JagooYellow, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Ganancias e Historial",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color.White,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = JagooYellow,
                    strokeWidth = 2.dp
                )
            } else {
                IconButton(
                    onClick = {
                        repartidorViewModel.cargarGanancias(selectedPeriod)
                        repartidorViewModel.cargarPedidos()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(Icons.Default.Refresh, "Actualizar", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Selector de período
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    periods.forEach { (value, label) ->
                        val isSelected = selectedPeriod == value
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedPeriod = value },
                            label = {
                                Text(
                                    label,
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = JagooGreen,
                                selectedLabelColor = Color.White,
                                containerColor = Color.White,
                                labelColor = JagooTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = Color(0xFFE0E4E2),
                                selectedBorderColor = JagooGreen
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                        )
                    }
                }
            }

            // Tarjeta resumen oscura premium con métricas
            item {
                Card(
                    shape = CardShape,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(JagooRiderHeroBrush)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Chip de período
                            Surface(
                                shape = CircleShape,
                                color = JagooYellow.copy(alpha = 0.18f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Payments,
                                        contentDescription = null,
                                        tint = JagooYellow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        "BALANCE DEL PERÍODO",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.2.sp,
                                        color = JagooYellow
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            // Monto grande con fondo decorativo
                            Text(
                                "$${String.format(Locale.US, "%.2f", gananciaTotal).replace('.', ',')}",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 42.sp,
                                color = JagooYellow
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Ganancias totales",
                                fontFamily = PoppinsFontFamily,
                                fontSize = 12.sp,
                                color = JagooTextOnDark.copy(alpha = 0.5f)
                            )
                            Spacer(Modifier.height(20.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                            Spacer(Modifier.height(18.dp))
                            // Métricas en 2 columnas con separador vertical
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "$totalEntregas",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "Entregas",
                                        fontFamily = PoppinsFontFamily,
                                        fontSize = 11.sp,
                                        color = JagooTextOnDark.copy(alpha = 0.6f)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .width(1.dp)
                                        .background(Color.White.copy(alpha = 0.12f))
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "$${String.format(Locale.US, "%.2f", tarifaEntrega).replace('.', ',')}",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "Por entrega",
                                        fontFamily = PoppinsFontFamily,
                                        fontSize = 11.sp,
                                        color = JagooTextOnDark.copy(alpha = 0.6f)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .width(1.dp)
                                        .background(Color.White.copy(alpha = 0.12f))
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        if (totalEntregas > 0) "$${String.format(Locale.US, "%.2f", gananciaTotal / totalEntregas).replace('.', ',')}" else "—",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "Promedio",
                                        fontFamily = PoppinsFontFamily,
                                        fontSize = 11.sp,
                                        color = JagooTextOnDark.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "HISTORIAL DE ENTREGAS (${entregas.size})",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = JagooTextSecondary,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .semantics { heading() }
                )
            }

            if (entregas.isEmpty()) {
                item {
                    Card(
                        shape = CardShape,
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFECEEF2)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                null,
                                tint = JagooGreen.copy(alpha = 0.35f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Aún no tienes entregas completadas",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = JagooTextSecondary
                            )
                        }
                    }
                }
            } else {
                items(entregas) { pedido ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFECEEF2)),
                        elevation = CardDefaults.cardElevation(1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    pedido.restaurantName,
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = JagooTextPrimary
                                )
                                Text(
                                    "Pedido #${pedido.id.take(8).uppercase()}",
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 11.sp,
                                    color = JagooTextSecondary
                                )
                                if (!pedido.deliveryAddress.isNullOrBlank()) {
                                    Text(
                                        pedido.deliveryAddress,
                                        fontFamily = PoppinsFontFamily,
                                        fontSize = 11.sp,
                                        color = JagooTextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = JagooGreenLight
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        "+$${String.format(Locale.US, "%.2f", tarifaEntrega).replace('.', ',')}",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = JagooGreen
                                    )
                                    Text(
                                        "Comisión",
                                        fontFamily = PoppinsFontFamily,
                                        fontSize = 10.sp,
                                        color = JagooTextSecondary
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
