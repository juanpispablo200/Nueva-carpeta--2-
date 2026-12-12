package com.jagoo.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooSurface2
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily

/**
 * Tarjeta de error accesible: TalkBack la anuncia sola cuando aparece (liveRegion
 * asertiva) y la lee como "Error: <mensaje>".
 */
@Composable
fun ErrorCard(message: String, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = JagooRed.copy(alpha = 0.10f)),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = "Error: $message"
            }
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = JagooRed, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                fontFamily = HelveticaFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = JagooRed
            )
        }
    }
}

/** Aviso informativo (edad, receta): se anuncia al aparecer (liveRegion cortés). */
@Composable
fun NoticeCard(message: String, modifier: Modifier = Modifier, label: String = "Aviso") {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "$label: $message"
            }
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = com.jagoo.app.ui.theme.JagooGreen, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                fontFamily = HelveticaFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = JagooInkBlack
            )
        }
    }
}
