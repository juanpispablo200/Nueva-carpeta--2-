package com.jagoo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jagoo.app.data.remote.PromotionDto
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

private val FlashGradients = listOf(
    listOf(Color(0xFF0F1A14), Color(0xFF0D2619), Color(0xFF123624)),
    listOf(Color(0xFFC81E1E), Color(0xFFEA580C), Color(0xFFF97316)),
    listOf(Color(0xFFD97706), Color(0xFFF59E0B), Color(0xFFFACC15))
)

/**
 * Sección "Super Ofertas Flash" con contador regresivo rojo en vivo
 * y carrusel vibrante con vista previa de la siguiente tarjeta.
 */
@Composable
fun PromoBanner(
    promotions: List<PromotionDto>,
    onClick: (restaurantId: String) -> Unit
) {
    if (promotions.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { promotions.size })
    var secondsLeft by remember { mutableIntStateOf(12 * 60 + 45) }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
    }

    LaunchedEffect(promotions.size) {
        if (promotions.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4_500)
            val next = (pagerState.currentPage + 1) % promotions.size
            pagerState.animateScrollToPage(next)
        }
    }

    val mins = secondsLeft / 60
    val secs = secondsLeft % 60
    val countdownText = String.format(Locale.US, "Termina en %02d:%02d", mins, secs)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Cabecera: Super Ofertas Flash ⚡ + píldora roja de tiempo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = JagooSpacing.screenHorizontal),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Ofertas de hoy",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = JagooTextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(20.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFFC62828)
            ) {
                Text(
                    text = countdownText,
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(start = JagooSpacing.screenHorizontal, end = 40.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val promo = promotions[page]
            val gradient = FlashGradients[page % FlashGradients.size]
            val isLightBg = page % FlashGradients.size == 2
            val textColor = if (isLightBg) Color(0xFF0F1A14) else Color.White

            val imageUrl = promo.coverUrl?.takeIf { it.isNotBlank() }
                ?: promo.logoUrl?.takeIf { it.isNotBlank() }
                ?: "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=500&q=85"

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = gradient.first()),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clickable(role = Role.Button) { onClick(promo.restaurantId) }
                    .semantics {
                        contentDescription = if (promo.promoType == "free_delivery") {
                            "Oferta Envío gratis en ${promo.restaurantName}"
                        } else {
                            "Oferta ${promo.discountPercent}% OFF en ${promo.restaurantName}"
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(gradient))
                ) {
                    // Foto del producto/negocio a la derecha con degradado suave
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxWidth(0.52f)
                            .fillMaxHeight()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to gradient[0],
                                    0.48f to gradient[1].copy(alpha = 0.96f),
                                    0.78f to gradient[2].copy(alpha = 0.25f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )

                    // Logo circular del negocio arriba a la derecha
                    if (!promo.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = promo.logoUrl,
                            contentDescription = promo.restaurantName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(2.dp, Color.White, CircleShape)
                                .background(Color.White)
                        )
                    }

                    // Contenido izquierdo + fila inferior con CTA "Pedir ya →"
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Column {
                            val isFreeDelivery = promo.promoType == "free_delivery"
                            Text(
                                text = if (isFreeDelivery) "ENVÍO GRATIS" else "${promo.discountPercent}% OFF",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isFreeDelivery) 24.sp else 32.sp,
                                lineHeight = if (isFreeDelivery) 28.sp else 34.sp,
                                color = textColor
                            )
                            Text(
                                text = "en ${promo.restaurantName}",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = textColor.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(0.68f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = JagooYellow
                            ) {
                                Text(
                                    text = if (promo.minOrder > 0.0) {
                                        "Desde $${String.format(Locale.US, "%.0f", promo.minOrder)}"
                                    } else {
                                        "¡Solo hoy!"
                                    },
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFF1F1611),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccessTime,
                                    contentDescription = null,
                                    tint = textColor.copy(alpha = 0.9f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "15-25 min ·",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.sp,
                                    color = textColor.copy(alpha = 0.9f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.TwoWheeler,
                                    contentDescription = null,
                                    tint = textColor.copy(alpha = 0.9f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Envío rápido",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.sp,
                                    color = textColor.copy(alpha = 0.9f)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Pedir ya",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFF111827)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF111827),
                                        modifier = Modifier.size(13.dp)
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
