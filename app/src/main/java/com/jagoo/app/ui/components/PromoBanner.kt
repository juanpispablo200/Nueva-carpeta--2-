package com.jagoo.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import kotlin.math.abs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jagoo.app.data.remote.PromotionDto
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.JagooYellowBadge
import com.jagoo.app.ui.theme.PoppinsFontFamily
import kotlinx.coroutines.delay

/**
 * Banner del home con auto-scroll entre las promociones reales y vigentes.
 * Indicadores de puntos abajo. Sin promociones no se dibuja nada.
 */
@Composable
fun PromoBanner(
    promotions: List<PromotionDto>,
    onClick: (restaurantId: String) -> Unit
) {
    if (promotions.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { promotions.size })

    // Auto-scroll cada 4 segundos
    LaunchedEffect(promotions.size) {
        while (true) {
            delay(4_000)
            val next = (pagerState.currentPage + 1) % promotions.size
            pagerState.animateScrollToPage(next)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val promo = promotions[page]
            val vence = formatEndDate(promo.endsAt)
            val descripcion = "Promoción de ${promo.restaurantName}: ${promo.title}, " +
                "${promo.discountPercent} por ciento de descuento" +
                (vence?.let { ", vence el $it" } ?: "") + ". Toca para ver el negocio."

            // Efecto de escala: la página central es 1f, las laterales se reducen
            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = JagooGreen),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 130.dp)
                    .graphicsLayer {
                        val scale = 1f - 0.05f * kotlin.math.abs(pageOffset)
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.7f + 0.3f * (1f - kotlin.math.abs(pageOffset))
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button, onClickLabel = "Ver ${promo.restaurantName}") {
                        onClick(promo.restaurantId)
                    }
                    .semantics(mergeDescendants = true) { contentDescription = descripcion }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = JagooSpacing.md, vertical = JagooSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = promo.title,
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = Color.White
                        )
                        Text(
                            text = "-${promo.discountPercent}%",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                            color = JagooYellow,
                            lineHeight = 36.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(JagooYellowBadge)
                                .padding(horizontal = JagooSpacing.sm + JagooSpacing.xs, vertical = 4.dp)
                        ) {
                            Text(
                                text = buildString {
                                    append(promo.restaurantName)
                                    vence?.let { append(" · hasta el ").append(it) }
                                },
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = JagooGreen
                            )
                        }
                    }
                    val imagen = promo.coverUrl?.takeIf { it.isNotBlank() } ?: promo.logoUrl?.takeIf { it.isNotBlank() }
                    if (imagen != null) {
                        Spacer(modifier = Modifier.width(JagooSpacing.sm))
                        AsyncImage(
                            model = imagen,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(100.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                }
            }
        }

        // Indicadores de página (puntos)
        if (promotions.size > 1) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(promotions.size) { index ->
                    val isSelected = index == pagerState.currentPage
                    val infinite = rememberInfiniteTransition(label = "dot_$index")
                    val dotAlpha by infinite.animateFloat(
                        initialValue = if (isSelected) 1f else 0.4f,
                        targetValue = if (isSelected) 0.7f else 0.4f,
                        animationSpec = infiniteRepeatable(
                            tween(800, easing = FastOutSlowInEasing),
                            RepeatMode.Reverse
                        ),
                        label = "dot_alpha_$index"
                    )
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 8.dp else 5.dp)
                            .clip(CircleShape)
                            .background(JagooGreen.copy(alpha = dotAlpha))
                    )
                }
            }
        }
    }
}

/** "dd/MM" a partir de un instante ISO-8601; null si no se puede leer. */
internal fun formatEndDate(iso: String): String? = try {
    val d = java.time.OffsetDateTime.parse(iso).atZoneSameInstant(java.time.ZoneId.of("America/Guayaquil"))
    "%02d/%02d".format(d.dayOfMonth, d.monthValue)
} catch (_: Exception) { null }
