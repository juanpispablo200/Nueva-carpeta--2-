package com.jagoo.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.Liquor
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jagoo.app.data.BusinessType
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily

private fun businessTypeVisual(key: String): Triple<ImageVector, String, String> = when (key) {
    "restaurante" -> Triple(
        Icons.Rounded.Restaurant,
        "https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=400&q=80",
        "Comida rápida y platos"
    )
    "tienda" -> Triple(
        Icons.Rounded.Storefront,
        "https://images.unsplash.com/photo-1542838132-92c53300491e?w=400&q=80",
        "Mercado y snacks"
    )
    "farmacia" -> Triple(
        Icons.Rounded.LocalPharmacy,
        "https://images.unsplash.com/photo-1587854692152-cbe660dbde88?w=400&q=80",
        "Salud y bienestar"
    )
    "licoreria" -> Triple(
        Icons.Rounded.Liquor,
        "https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?w=400&q=80",
        "Bebidas (+18)"
    )
    else -> Triple(
        Icons.Rounded.Storefront,
        "https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=400&q=80",
        "Explorar"
    )
}

/**
 * Tarjetas visuales estilo PedidosYa con fotografía real e ícono vectorial premium.
 * Tocar una filtra la lista; tocarla otra vez quita el filtro.
 */
@Composable
fun BusinessTypeTiles(
    selectedType: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JagooSpacing.md),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BusinessType.entries.chunked(2).forEach { rowTypes ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowTypes.forEach { type ->
                    BusinessTypeTile(
                        type = type,
                        selected = selectedType == type.key,
                        onClick = { onSelect(type.key) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BusinessTypeTile(
    type: BusinessType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, imageUrl, subtitle) = businessTypeVisual(type.key)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) JagooGreenLight else JagooCardWhite
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 4.dp else 2.dp),
        border = if (selected) {
            BorderStroke(2.dp, JagooGreen)
        } else {
            BorderStroke(1.dp, Color(0xFFEAECEF))
        },
        modifier = modifier
            .height(92.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.Button)
            .semantics {
                contentDescription = "${type.label}, filtrar negocios"
                stateDescription = if (selected) "Filtro activo" else "Filtro inactivo"
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Foto real a la derecha con degradado suave estilo PedidosYa
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(86.dp)
                    .height(92.dp)
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to if (selected) JagooGreenLight else JagooCardWhite,
                            0.55f to if (selected) JagooGreenLight.copy(alpha = 0.96f) else JagooCardWhite.copy(alpha = 0.96f),
                            1.0f to Color.Transparent
                        )
                    )
            )

            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (selected) JagooGreen else JagooYellow.copy(alpha = 0.85f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) Color.White else JagooGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column {
                    Text(
                        text = type.label,
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (selected) JagooGreen else JagooTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontFamily = PoppinsFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xFF666666),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
