package com.jagoo.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily

private fun categoryVisual(key: String): Pair<String, String> = when (key) {
    "restaurante" -> "Comida"   to "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=240&q=80"
    "tienda"      -> "Tiendas"  to "https://images.unsplash.com/photo-1542838132-92c53300491e?w=240&q=80"
    "farmacia"    -> "Farmacia" to "https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=240&q=80"
    "licoreria"   -> "Licores"  to "https://images.unsplash.com/photo-1510812431401-41d2bd2722f3?w=240&q=80"
    else          -> "Locales"  to "https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=240&q=80"
}

/**
 * 4 tarjetas blancas limpias y elevadas (Comida, Tiendas, Farmacia, Licores)
 * con foto real arriba y etiqueta centrada abajo.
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
            .padding(horizontal = JagooSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BusinessType.entries.forEach { type ->
            val selected = selectedType == type.key
            val (label, photoUrl) = categoryVisual(type.key)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                shadowElevation = if (selected) 5.dp else 2.dp,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) JagooGreen else Color(0xFFF0F2F5)
                ),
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
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF5F6F8))
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = label,
                        fontFamily = HelveticaFontFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (selected) JagooGreen else JagooTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
