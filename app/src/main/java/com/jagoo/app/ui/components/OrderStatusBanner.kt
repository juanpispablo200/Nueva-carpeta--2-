package com.jagoo.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.data.OrderStatusStep
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import kotlinx.coroutines.delay

private data class BannerContent(
    val text: String,
    val icon: ImageVector,
    val bgColor: Color,
    val iconTint: Color
)

private fun bannerForStep(step: OrderStatusStep): BannerContent = when (step) {
    OrderStatusStep.CONFIRMED  -> BannerContent("¡Pedido confirmado!",        Icons.Default.CheckCircle,   JagooInkBlack, JagooGreen)
    OrderStatusStep.PREPARING  -> BannerContent("El negocio está preparando", Icons.Default.Restaurant,    JagooInkBlack, JagooYellow)
    OrderStatusStep.READY      -> BannerContent("¡Listo para recoger!",       Icons.Default.LocalShipping, JagooInkBlack, JagooYellow)
    OrderStatusStep.IN_TRANSIT -> BannerContent("Repartidor en camino 🛵",    Icons.Default.TwoWheeler,    JagooInkBlack, JagooGreen)
    OrderStatusStep.DELIVERED  -> BannerContent("¡Pedido entregado!",          Icons.Default.CheckCircle,   JagooInkBlack, JagooGreen)
}

/**
 * Banner animado que aparece 3.5 s cuando cambia el estado del pedido.
 * Icono que rebota y texto en Poppins Bold.
 */
@Composable
fun OrderStatusBanner(
    statusStep: OrderStatusStep?,
    modifier: Modifier = Modifier
) {
    var visible     by remember { mutableStateOf(false) }
    var lastStep    by remember { mutableStateOf<OrderStatusStep?>(null) }
    var content     by remember { mutableStateOf<BannerContent?>(null) }

    LaunchedEffect(statusStep) {
        if (statusStep != null && statusStep != lastStep) {
            if (lastStep != null) {
                content = bannerForStep(statusStep)
                visible = true
                delay(3_500)
                visible = false
            }
            lastStep = statusStep
        }
    }

    // Animación de rebote del ícono
    val infinite = rememberInfiniteTransition(label = "banner_icon")
    val iconScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue  = if (visible) 1.2f else 1f,
        animationSpec = infiniteRepeatable(
            tween(400, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "icon_bounce"
    )

    Box(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = visible,
            enter   = fadeIn(tween(250)) + slideInVertically(tween(300)) { -it },
            exit    = fadeOut(tween(250)) + slideOutVertically(tween(300)) { -it }
        ) {
            val c = content ?: return@AnimatedVisibility
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.bgColor)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector    = c.icon,
                    contentDescription = "Estado del pedido",
                    tint           = c.iconTint,
                    modifier       = Modifier
                        .size(22.dp)
                        .scale(iconScale)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text       = c.text,
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 14.sp,
                    color      = Color.White
                )
            }
        }
    }
}
