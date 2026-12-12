package com.jagoo.driver.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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

private val GananciasHeroDark  = Color(0xFF0F1A14)
private val GananciasGreenDark = Color(0xFF00B05A)
private val GananciasBg        = Color(0xFFF7F7F5)

@Composable
fun DriverGananciasScreen(
    repartidorViewModel: DriverRepartidorViewModel,
    onBackClick: () -> Unit,
    showTopBackButton: Boolean = true
) {
    val entregas by repartidorViewModel.historialEntregas.collectAsState()
    val earnings by repartidorViewModel.earnings.collectAsState()
    val loading  by repartidorViewModel.loading.collectAsState()

    var selectedPeriod by remember { mutableStateOf("today") }
    val periods = listOf("today" to "Hoy", "week" to "Semana", "month" to "Mes", "all" to "Total")

    LaunchedEffect(selectedPeriod) {
        repartidorViewModel.cargarGanancias(selectedPeriod)
    }

    val tarifaEntrega = earnings?.feePerDelivery ?: 1.50
    val totalEntregas = earnings?.totalDeliveries ?: entregas.size.toLong()
    val gananciaTotal = earnings?.totalEarnings ?: (entregas.size * tarifaEntrega)

    val periodTitle = when (selectedPeriod) {
        "today" -> "GANANCIAS DE HOY"
        "week"  -> "GANANCIAS DE LA SEMANA"
        "month" -> "GANANCIAS DEL MES"
        else    -> "GANANCIAS TOTALES"
    }

    // Separación de ingresos entre Efectivo y Transferencia (sin bonos)
    val totalEfectivo = remember(entregas, tarifaEntrega) {
        entregas.filter { it.paymentMethod.equals("cash", ignoreCase = true) }
            .sumOf { it.driverAmount ?: tarifaEntrega }
    }
    val totalTransferencia = remember(entregas, tarifaEntrega) {
        entregas.filter { !it.paymentMethod.equals("cash", ignoreCase = true) }
            .sumOf { it.driverAmount ?: tarifaEntrega }
    }

    val last7Days = remember(entregas, tarifaEntrega) {
        buildLast7DaysStats(entregas, tarifaEntrega)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GananciasBg)
    ) {
        // Cabecera limpia con título grande y botón circular blanco de refrescar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
            }
            Text(
                "Ganancias",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                color = JagooTextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Surface(
                onClick = {
                    repartidorViewModel.cargarGanancias(selectedPeriod)
                    repartidorViewModel.cargarPedidos()
                },
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = GananciasGreenDark,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Actualizar",
                            tint = JagooTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Selector segmentado: Hoy | Semana | Mes | Total
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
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
                                    .background(if (isSelected) GananciasHeroDark else Color.Transparent)
                                    .clickable { selectedPeriod = value }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else JagooTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Tarjeta oscura (#0F1A14 -> #0D2619) principal con Entregas | Efectivo | Transferencia
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color(0xFF0F1A14), Color(0xFF0D2619))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Text(
                            periodTitle,
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.72f)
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
                            fontFamily = HelveticaFontFamily,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Spacer(Modifier.height(16.dp))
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
                            HeroMetricCol(
                                value = formatMoney(totalEfectivo),
                                label = "Efectivo",
                                modifier = Modifier.weight(1f)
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

            // Gráfica de barras: Últimos 7 días (Hoy en amarillo)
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
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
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
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = JagooTextSecondary
                            )
                        }
                    }
                }
            } else {
                // Tarjetas individuales: [Restaurante] → [Cliente] | Efectivo/Transferencia | $X,XX
                items(entregas, key = { it.id }) { pedido ->
                    val isCash = pedido.paymentMethod.equals("cash", ignoreCase = true)
                    val gananciaPedido = pedido.driverAmount ?: tarifaEntrega
                    val clienteLabel = pedido.customerName?.takeIf { it.isNotBlank() }
                        ?: pedido.zoneName?.takeIf { it.isNotBlank() }
                        ?: "Cliente #${pedido.id.take(4).uppercase()}"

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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${pedido.restaurantName} → $clienteLabel",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = JagooTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (isCash) "Efectivo" else "Transferencia",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooTextSecondary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                formatMoney(gananciaPedido),
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = GananciasGreenDark
                            )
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
        modifier = modifier.padding(end = 6.dp)
    ) {
        Text(
            value,
            fontFamily = PoppinsFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color.White,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontFamily = HelveticaFontFamily,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.7f),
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
                    fontFamily = HelveticaFontFamily,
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
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height((96.dp * ratio).coerceAtLeast(5.dp))
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when {
                                        stat.isToday -> JagooYellow
                                        stat.amount > 0.0 -> GananciasGreenDark
                                        else -> Color(0xFFDFE3E0)
                                    }
                                )
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stat.label,
                            fontFamily = HelveticaFontFamily,
                            fontSize = 11.sp,
                            fontWeight = if (stat.isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (stat.isToday) GananciasGreenDark else JagooTextSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun formatMoney(amount: Double): String =
    "$${String.format(Locale.US, "%.2f", amount).replace('.', ',')}"
