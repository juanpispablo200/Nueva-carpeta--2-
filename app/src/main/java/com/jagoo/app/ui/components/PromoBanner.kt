package com.jagoo.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Hero Banner editorial full-bleed con fotografía real a pantalla completa,
 * degradado cinematográfico lateral, badge de descuento limpio y CTA "Pedir ahora".
 */
@Composable
fun PromoBanner(
    promotions: List<PromotionDto>,
    onClick: (restaurantId: String) -> Unit
) {
    if (promotions.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { promotions.size })

    LaunchedEffect(promotions.size) {
        if (promotions.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4_500)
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
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val promo = promotions[page]
            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction

            // Limpiar porcentajes duplicados del título (ej. "-15%" o "15% OFF") para que solo luzca el badge
            val cleanTitle = promo.title
                .replace(Regex("\\s*-?\\d+%\\s*(OFF|off)?"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { promo.title }

            val imageUrl = promo.coverUrl?.takeIf { it.isNotBlank() }
                ?: promo.logoUrl?.takeIf { it.isNotBlank() }
                ?: "https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=900&q=85"

            val descripcion = "Promoción de ${promo.restaurantName}: $cleanTitle, " +
                "${promo.discountPercent} por ciento de descuento. Toca para ver el negocio."

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF102A1A)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .graphicsLayer {
                        val scale = 1f - (abs(pageOffset).coerceIn(0f, 1f) * 0.03f)
                        scaleX = scale
                        scaleY = scale
                    }
                    .clickable(role = Role.Button) { onClick(promo.restaurantId) }
                    .semantics { contentDescription = descripcion }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Fotografía editorial full-bleed
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Scrim cinematográfico izquierda -> derecha para máxima legibilidad
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color(0xEB0A1F13),
                                    0.52f to Color(0xC20A1F13),
                                    0.82f to Color(0x3D0A1F13),
                                    1.0f to Color.Transparent
                                )
                            )
                    )

                    // Contenido tipográfico limpio sobre el lado izquierdo
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        // Fila superior: badge amarillo de descuento + nombre del negocio
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = JagooYellow
                            ) {
                                Text(
                                    text = "${promo.discountPercent}% OFF",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    color = JagooTextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = promo.restaurantName,
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }

                        // Titular principal nítido
                        Text(
                            text = cleanTitle,
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(0.74f)
                        )

                        // CTA limpio tipo píldora blanca
                        Surface(
                            shape = CircleShape,
                            color = Color.White
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Pedir ahora",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = JagooGreen
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = JagooGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Indicadores minimalistas tipo píldora expansible
        if (promotions.size > 1) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(promotions.size) { idx ->
                    val active = pagerState.currentPage == idx
                    val width by animateDpAsState(
                        targetValue = if (active) 20.dp else 6.dp,
                        animationSpec = tween(240),
                        label = "promo_dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (active) JagooGreen else Color(0xFFD1D5DB))
                    )
                }
            }
        }
    }
}
