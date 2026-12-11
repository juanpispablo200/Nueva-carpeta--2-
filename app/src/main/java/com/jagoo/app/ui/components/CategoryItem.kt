package com.jagoo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalPizza
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.OutdoorGrill
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.jagoo.app.data.Category
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily

private fun categoryVisual(category: Category): Pair<ImageVector, String> {
    val key = category.iconName.ifBlank { category.name.lowercase() }
    return when {
        key.contains("burger") || key.contains("hamburguesa") ->
            Icons.Rounded.LunchDining to "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=300&q=80"
        key.contains("pizza") || key.contains("pasta") ->
            Icons.Rounded.LocalPizza to "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=300&q=80"
        key.contains("coffee") || key.contains("caf") || key.contains("postre") ->
            Icons.Rounded.LocalCafe to "https://images.unsplash.com/photo-1509042239860-f550ce710b93?w=300&q=80"
        key.contains("tipica") || key.contains("típica") ->
            Icons.Rounded.DinnerDining to "https://images.unsplash.com/photo-1555939594-58d7cb561ad1?w=300&q=80"
        key.contains("sushi") || key.contains("ramen") ->
            Icons.Rounded.SetMeal to "https://images.unsplash.com/photo-1579871494447-9811cf80d66c?w=300&q=80"
        key.contains("chicken") || key.contains("pollo") || key.contains("parrilla") ->
            Icons.Rounded.OutdoorGrill to "https://images.unsplash.com/photo-1532550907401-a500c9a57435?w=300&q=80"
        key.contains("healthy") || key.contains("saludable") ->
            Icons.Rounded.Eco to "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?w=300&q=80"
        else ->
            Icons.Rounded.RestaurantMenu to "https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=300&q=80"
    }
}

/**
 * Tarjeta premium oscura con foto circular con borde dorado sobresaliendo arriba
 * y texto blanco nítido abajo (fiel al mockup de referencia).
 */
@Composable
fun CategoryItem(
    category: Category,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    val (fallbackIcon, imageUrl) = categoryVisual(category)
    var imageState by remember(imageUrl) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .width(96.dp)
            .height(106.dp)
            .clickable(role = Role.Button, onClickLabel = "Ver ${category.name}") { onClick() }
            .semantics { selected = isSelected }
    ) {
        // Base oscura degradada inferior
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = if (isSelected) {
                            listOf(Color(0xFF0E6431), Color(0xFF08351B))
                        } else {
                            listOf(Color(0xFF5A3B28), Color(0xFF1F1611))
                        }
                    )
                )
                .padding(horizontal = 6.dp, vertical = 9.dp)
        ) {
            Text(
                text = category.name,
                fontFamily = HelveticaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        // Foto circular con aro dorado en la parte superior
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .shadow(4.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .border(
                    width = 2.5.dp,
                    color = if (isSelected) JagooYellow else Color(0xFFE7D3A3),
                    shape = CircleShape
                )
                .background(Color(0xFF2B211B))
        ) {
            if (imageState is AsyncImagePainter.State.Error || imageState is AsyncImagePainter.State.Loading) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = JagooYellow,
                    modifier = Modifier.size(26.dp)
                )
            }
            AsyncImage(
                model = imageUrl,
                contentDescription = category.name,
                contentScale = ContentScale.Crop,
                onState = { imageState = it },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
