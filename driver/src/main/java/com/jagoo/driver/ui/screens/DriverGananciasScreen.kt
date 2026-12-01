package com.jagoo.driver.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.driver.data.remote.DriverOrderDto
import com.jagoo.driver.ui.theme.*
import com.jagoo.driver.viewmodel.DriverRepartidorViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private val GananciasGreenDark = Color(0xFF0B4624)
private val GananciasBg        = Color(0xFFF6F7F6)

@Composable
fun DriverGananciasScreen(
    repartidorViewModel: DriverRepartidorViewModel,
    onBackClick: () -> Unit,
    showTopBackButton: Boolean = true
) {
    val entregas by repartidorViewModel.historialEntregas.collectAsState()
    val earnings by repartidorViewModel.earnings.collectAsState()
    val loading  by repartidorViewModel.loading.collectAsState()

    var selectedPeriod by remember { mutableStateOf("all") }
    val periods = listOf("today" to "Hoy", "week" to "Semana", "month" to "Mes", "all" to "Total")

    LaunchedEffect(selectedPeriod) {
        repartidorViewModel.cargarGanancias(selectedPeriod)
    }

    val tarifaEntrega = earnings?.feePerDelivery ?: 1.50
    val totalEntregas = earnings?.totalDeliveries ?: entregas.size.toLong()
    val gananciaTotal = earnings?.totalEarnings ?: (entregas.size * tarifaEntrega)

    // Separación de ingresos entre Efectivo y Transferencia (sin bonos)
    val totalEfectivo = remember(entregas, tarifaEntrega) {
        entregas.filter { it.paymentMethod.equals("cash", ignoreCase = true) }
            .sumOf { it.driverAmount ?: tarifaEntrega }
    }
    val totalTransferencia = remember(entregas, tarifaEntrega) {
        entregas.filter { !it.paymentMethod.equals("cash", ignoreCase = true) }
            .sumOf { it.driverAmount ?: tarifaEntrega }
    }

    // Datos reales para la gráfica de los últimos 7 días
    val last7Days = remember(entregas, tarifaEntrega) {
        buildLast7DaysStats(entregas, tarifaEntrega)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GananciasBg)
    ) {
        // Cabecera blanca limpia con flecha atrás + título + refrescar
        Surface(color = Color.White, shadowElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showTopBackButton) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = JagooTextPrimary
                        )
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    "Ganancias",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = JagooTextPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(20.dp),
                        color = GananciasGreenDark,
                        strokeWidth = 2.dp
                    )
                } else {
                    IconButton(
                        onClick = {
                            repartidorViewModel.cargarGanancias(selectedPeriod)
                            repartidorViewModel.cargarPedidos()
                        }
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Actualizar",
                            tint = JagooTextPrimary
                        )
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Selector segmentado: Hoy | Semana | Mes | Total
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFECEFED),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        periods.forEach { (value, label) ->
                            val isSelected = selectedPeriod == value
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) GananciasGreenDark else Color.Transparent)
                                    .clickable { selectedPeriod = value }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else JagooTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Tarjeta verde bosque principal con Entregas | Efectivo | Transferencia
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = GananciasGreenDark),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp)
                    ) {
                        Text(
                            "GANANCIAS TOTALES",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            formatMoney(gananciaTotal),
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 40.sp,
                            color = Color.White
                        )
                        Text(
                            if (totalEntregas == 1L) "1 entrega completada" else "$totalEntregas entregas completadas",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                        Spacer(Modifier.height(18.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeroMetricCol(
                                value = "$totalEntregas",
                                label = "Entregas",
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .width(1.dp)
                                    .background(Color.White.copy(alpha = 0.16f))
                            )
                            HeroMetricCol(
                                value = formatMoney(totalEfectivo),
                                label = "Efectivo",
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .width(1.dp)
                                    .background(Color.White.copy(alpha = 0.16f))
                            )
                            HeroMetricCol(
                                value = formatMoney(totalTransferencia),
                                label = "Transferencia",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Gráfica de barras: Últimos 7 días (Hoy resaltado en amarillo)
            item {
                Last7DaysBarChartCard(days = last7Days)
            }

            // Cabecera de Historial
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Historial",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = JagooTextPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        "${entregas.size} ${if (entregas.size == 1) "entrega" else "entregas"}",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = GananciasGreenDark
                    )
                }
            }

            if (entregas.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFECEEF2)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = GananciasGreenDark.copy(alpha = 0.3f),
                                modifier = Modifier.size(44.dp)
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
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE7EAE8)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            entregas.forEachIndexed { idx, pedido ->
                                val isCash = pedido.paymentMethod.equals("cash", ignoreCase = true)
                                val gananciaPedido = pedido.driverAmount ?: tarifaEntrega
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEBF5EE))
                                    ) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = GananciasGreenDark,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            pedido.restaurantName,
                                            fontFamily = PoppinsFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = JagooTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${relativeDayLabel(pedido.createdAt)} · #${pedido.id.take(6).uppercase()}",
                                            fontFamily = PoppinsFontFamily,
                                            fontSize = 12.sp,
                                            color = JagooTextSecondary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "+${formatMoney(gananciaPedido)}",
                                            fontFamily = PoppinsFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = JagooTextPrimary
                                        )
                                        Text(
                                            if (isCash) "Efectivo" else "Transferencia",
                                            fontFamily = PoppinsFontFamily,
                                            fontSize = 11.sp,
                                            color = JagooTextSecondary
                                        )
                                    }
                                }
                                if (idx < entregas.lastIndex) {
                                    HorizontalDivider(
                                        color = Color(0xFFF0F2F0),
                                        modifier = Modifier.padding(horizontal = 14.dp)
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

@Composable
private fun HeroMetricCol(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier.padding(horizontal = 6.dp)
    ) {
        Text(
            value,
            fontFamily = PoppinsFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = Color.White,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontFamily = PoppinsFontFamily,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.65f),
            maxLines = 1
        )
    }
}

private data class DayBarStat(
    val label: String,
    val amount: Double,
    val isToday: Boolean
)

private fun buildLast7DaysStats(entregas: List<DriverOrderDto>, defaultFee: Double): List<DayBarStat> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val sumsByDate = mutableMapOf<LocalDate, Double>()

    entregas.forEach { order ->
        val date = runCatching {
            Instant.parse(order.createdAt).atZone(zone).toLocalDate()
        }.getOrNull() ?: today
        sumsByDate[date] = (sumsByDate[date] ?: 0.0) + (order.driverAmount ?: defaultFee)
    }

    val dayLetters = mapOf(
        1 to "L", 2 to "M", 3 to "X", 4 to "J", 5 to "V", 6 to "S", 7 to "D"
    )

    return (6 downTo 0).map { daysAgo ->
        val d = today.minusDays(daysAgo.toLong())
        val isToday = daysAgo == 0
        DayBarStat(
            label = if (isToday) "Hoy" else (dayLetters[d.dayOfWeek.value] ?: "D"),
            amount = sumsByDate[d] ?: 0.0,
            isToday = isToday
        )
    }
}

@Composable
private fun Last7DaysBarChartCard(days: List<DayBarStat>) {
    val maxVal = (days.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(4.0)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE7EAE8)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Últimos 7 días",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = JagooTextPrimary
                )
                Text(
                    "USD",
                    fontFamily = PoppinsFontFamily,
                    fontSize = 12.sp,
                    color = JagooTextSecondary
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEach { stat ->
                    val ratio = (stat.amount / maxVal).toFloat().coerceIn(0f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (stat.isToday && stat.amount > 0.0) {
                            Text(
                                formatMoney(stat.amount),
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = JagooTextPrimary,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height((86.dp * ratio).coerceAtLeast(4.dp))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    when {
                                        stat.isToday -> JagooYellow
                                        stat.amount > 0.0 -> GananciasGreenDark
                                        else -> Color(0xFFE6EAE7)
                                    }
                                )
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stat.label,
                            fontFamily = PoppinsFontFamily,
                            fontSize = 11.sp,
                            fontWeight = if (stat.isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (stat.isToday) JagooTextPrimary else JagooTextSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun formatMoney(amount: Double): String =
    "$${String.format(Locale.US, "%.2f", amount).replace('.', ',')}"

private fun relativeDayLabel(createdAt: String): String {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val date = runCatching {
        Instant.parse(createdAt).atZone(zone).toLocalDate()
    }.getOrNull() ?: return "Reciente"
    return when (date) {
        today -> "Hoy"
        today.minusDays(1) -> "Ayer"
        else -> "${date.dayOfMonth}/${date.monthValue}"
    }
}
