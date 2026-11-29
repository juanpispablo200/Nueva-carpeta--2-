package com.jagoo.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Liquor
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.data.BusinessType
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily

private fun businessTypeIcon(key: String): ImageVector = when (key) {
    "restaurante" -> Icons.Rounded.Restaurant
    "tienda"      -> Icons.Rounded.Storefront
    "farmacia"    -> Icons.Rounded.LocalPharmacy
    "licoreria"   -> Icons.Rounded.Liquor
    else          -> Icons.Rounded.Storefront
}

/**
 * Barra limpia de 4 verticales de negocio estilo Uber Eats / Rappi:
 * ícono limpio en contenedor circular + etiqueta clara, sin recuadros recargados.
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
            val icon = businessTypeIcon(type.key)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) JagooGreen else Color.White,
                shadowElevation = if (selected) 3.dp else 1.dp,
                border = if (selected) null else BorderStroke(1.dp, Color(0xFFECEEF2)),
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = selected, onClick = { onSelect(type.key) }, role = Role.Button)
                    .semantics {
                        contentDescription = "${type.label}, filtrar negocios"
                        stateDescription = if (selected) "Filtro activo" else "Filtro inactivo"
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (selected) JagooYellow else JagooGreenLight)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = JagooGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = type.label,
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (selected) Color.White else JagooTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
