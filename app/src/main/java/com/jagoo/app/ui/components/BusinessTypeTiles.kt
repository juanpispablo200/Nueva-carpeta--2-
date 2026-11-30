package com.jagoo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jagoo.app.data.BusinessType
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooTextSecondary
import com.jagoo.app.ui.theme.PoppinsFontFamily

private fun categoryVisual(key: String): Pair<String, String> = when (key) {
    "restaurante" -> "Comida"   to "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=240&q=80"
    "tienda"      -> "Tiendas"  to "https://images.unsplash.com/photo-1542838132-92c53300491e?w=240&q=80"
    "farmacia"    -> "Farmacia" to "https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=240&q=80"
    "licoreria"   -> "Licores"  to "https://images.unsplash.com/photo-1510812431401-41d2bd2722f3?w=240&q=80"
    else          -> "Locales"  to "https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=240&q=80"
}

/**
 * Fila limpia y minimalista de 4 accesos con fotografías circulares pequeñas,
 * sin recuadros ni fondos artificiales.
 */
@Composable
fun BusinessTypeTiles(
    selectedType: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JagooSpacing.md, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BusinessType.entries.forEach { type ->
            val selected = selectedType == type.key
            val (label, photoUrl) = categoryVisual(type.key)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .selectable(
                        selected = selected,
                        onClick = { onSelect(type.key) },
                        role = Role.Button
                    )
                    .semantics {
                        contentDescription = "$label, filtrar negocios"
                        stateDescription = if (selected) "Filtro activo" else "Filtro inactivo"
                    }
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) JagooGreen else Color(0xFFE5E7EB),
                            shape = CircleShape
                        )
                        .padding(if (selected) 3.dp else 0.dp)
                ) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFFF3F4F6))
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = label,
                    fontFamily = PoppinsFontFamily,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                    color = if (selected) JagooGreen else JagooTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
