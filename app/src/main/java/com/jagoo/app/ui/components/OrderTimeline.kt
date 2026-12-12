package com.jagoo.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.data.OrderTimelineItem
import com.jagoo.app.data.RestaurantData
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily

private data class TimelineStep(
    val icon: ImageVector,
    val label: String,
    val done: Boolean,
    val active: Boolean
)

@Composable
fun OrderTimeline(
    items: List<OrderTimelineItem> = RestaurantData.sampleTimelineItems
) {
    val doneCount = items.count { it.isCompleted }

    val steps = listOf(
        TimelineStep(Icons.Default.Store,     "Cocina/Tienda", done = doneCount >= 1, active = doneCount == 0),
        TimelineStep(Icons.Default.TwoWheeler,"Repartidor",    done = doneCount >= 2, active = doneCount == 1),
        TimelineStep(Icons.Default.Home,      "Tu puerta",     done = doneCount >= 3, active = doneCount == 2)
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, step ->
                TimelineNode(step = step)
                if (index < steps.lastIndex) {
                    TimelineConnector(
                        filled = step.done,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (item.isCurrent) JagooGreen else if (item.isCompleted) JagooGreen.copy(alpha = 0.4f) else Color(0xFFD0D0D0))
                        ) {
                            if (item.isCompleted) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(7.dp)
                                )
                            }
                        }
                        if (index < items.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(28.dp)
                                    .background(Color(0xFFEAECEF))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Row {
                            Text(
                                text = item.title,
                                fontFamily = HelveticaFontFamily,
                                fontWeight = if (item.isCurrent) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp,
                                color = when {
                                    item.isCurrent   -> JagooGreen
                                    item.isCompleted -> JagooTextPrimary
                                    else             -> JagooTextMuted
                                }
                            )
                            Text(
                                text = " · ${item.time}",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = if (item.isCurrent) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp,
                                color = if (item.isCurrent) JagooTextPrimary else JagooTextMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineNode(step: TimelineStep) {
    val pulse = rememberInfiniteTransition(label = "pulse_${step.label}")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue  = if (step.active) 1.25f else 1f,
        animationSpec = infiniteRepeatable(
            tween(700, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "pulse_scale_${step.label}"
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            step.done   -> JagooGreen
            step.active -> JagooYellow
            else        -> Color(0xFFEAECEF)
        },
        animationSpec = tween(400),
        label = "node_color_${step.label}"
    )

    val iconTint by animateColorAsState(
        targetValue = when {
            step.done   -> Color.White
            step.active -> JagooInkBlack
            else        -> JagooTextMuted
        },
        animationSpec = tween(400),
        label = "icon_tint_${step.label}"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .scale(pulseScale)
                .size(38.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(
                    width = if (step.done || step.active) 1.2.dp else 1.dp,
                    color = if (step.done || step.active) JagooInkBlack else Color(0xFFD0D5D2),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = if (step.done) Icons.Default.Check else step.icon,
                contentDescription = step.label,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = step.label,
            fontFamily = HelveticaFontFamily,
            fontWeight = if (step.active || step.done) FontWeight.Bold else FontWeight.Normal,
            fontSize = 10.sp,
            color = if (step.active || step.done) JagooInkBlack else JagooTextMuted
        )
    }
}

@Composable
private fun TimelineConnector(filled: Boolean, modifier: Modifier = Modifier) {
    val fillFraction by animateFloatAsState(
        targetValue = if (filled) 1f else 0f,
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "connector_fill"
    )
    Box(
        modifier = modifier
            .height(3.dp)
            .padding(horizontal = 4.dp)
            .clip(CircleShape)
            .background(Color(0xFFEAECEF))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fillFraction)
                .height(3.dp)
                .background(JagooGreen)
        )
    }
}
