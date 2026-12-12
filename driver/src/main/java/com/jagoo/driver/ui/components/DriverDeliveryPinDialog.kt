package com.jagoo.driver.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jagoo.driver.data.remote.DriverOrderDto
import com.jagoo.driver.data.remote.VerifyDeliveryPinResponse
import com.jagoo.driver.ui.theme.HelveticaFontFamily
import com.jagoo.driver.ui.theme.JagooBackground
import com.jagoo.driver.ui.theme.JagooGreen
import com.jagoo.driver.ui.theme.JagooInkBlack
import com.jagoo.driver.ui.theme.JagooRed
import com.jagoo.driver.ui.theme.JagooTextMuted
import com.jagoo.driver.ui.theme.JagooTextPrimary
import com.jagoo.driver.ui.theme.JagooTextSecondary
import com.jagoo.driver.ui.theme.JagooYellow
import com.jagoo.driver.ui.theme.PoppinsFontFamily
import java.util.Locale

@Composable
fun DriverDeliveryPinDialog(
    order: DriverOrderDto,
    onVerifyPin: (
        pin: String?,
        confirmCash: Boolean,
        onResult: (VerifyDeliveryPinResponse) -> Unit
    ) -> Unit,
    onCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val isCash = order.paymentMethod.equals("cash", ignoreCase = true)
    var pinDigits by remember(order.id) { mutableStateOf("") }
    var stageCashConfirm by remember(order.id, order.deliveryPinVerifiedAt) {
        mutableStateOf(isCash && order.deliveryPinVerifiedAt != null)
    }
    var isLocked by remember(order.id, order.deliveryPinLocked) {
        mutableStateOf(order.deliveryPinLocked)
    }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun submitPin() {
        if (pinDigits.length != 4 || loading || isLocked) return
        loading = true
        errorMsg = null
        onVerifyPin(pinDigits, false) { res ->
            loading = false
            when {
                res.status == "delivered" -> onCompleted()
                res.ok && res.pinVerified && res.requiresCashConfirmation -> {
                    stageCashConfirm = true
                    errorMsg = null
                }
                res.locked -> {
                    isLocked = true
                    errorMsg = res.error ?: "Entrega bloqueada por 3 intentos fallidos. Administrador notificado."
                }
                else -> {
                    pinDigits = ""
                    errorMsg = res.error ?: "PIN incorrecto. Verifica con el cliente."
                }
            }
        }
    }

    fun submitCashConfirmation() {
        if (loading) return
        loading = true
        errorMsg = null
        onVerifyPin(null, true) { res ->
            loading = false
            if (res.ok && res.status == "delivered") {
                onCompleted()
            } else {
                errorMsg = res.error ?: "No se pudo confirmar la entrega. Intenta nuevamente."
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!loading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isLocked -> JagooRed
                                    stageCashConfirm -> JagooGreen
                                    else -> JagooInkBlack
                                }
                            )
                    ) {
                        Icon(
                            imageVector = when {
                                isLocked -> Icons.Rounded.Lock
                                stageCashConfirm -> Icons.Rounded.Payments
                                else -> Icons.Rounded.VerifiedUser
                            },
                            contentDescription = null,
                            tint = if (isLocked || stageCashConfirm) Color.White else JagooYellow,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isLocked -> "Entrega bloqueada"
                                stageCashConfirm -> "Confirmar cobro en efectivo"
                                else -> "PIN de entrega"
                            },
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = JagooTextPrimary
                        )
                        Text(
                            text = when {
                                isLocked -> "Se alcanzó el máximo de 3 intentos"
                                stageCashConfirm -> "Paso 2 de 2 · PIN validado"
                                isCash -> "Paso 1 de 2 · Valida el PIN antes de cobrar"
                                else -> "Ingresa el PIN de 4 dígitos del cliente"
                            },
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.sp,
                            color = JagooTextSecondary
                        )
                    }
                }

                if (stageCashConfirm) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = JagooBackground,
                        border = BorderStroke(1.dp, Color(0xFFE3E7E4)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = JagooGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "PIN de entrega validado en servidor",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = JagooGreen
                                )
                            }
                            Text(
                                text = "Total a cobrar: $${String.format(Locale.US, "%.2f", order.total)}",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = JagooInkBlack
                            )
                            order.changeDue?.let { change ->
                                Text(
                                    text = "Cambio a devolver: $${String.format(Locale.US, "%.2f", change)}",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = JagooTextSecondary
                                )
                            }
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Text(
                            text = errorMsg!!,
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.sp,
                            color = JagooRed
                        )
                    }

                    Button(
                        onClick = { submitCashConfirmation() },
                        enabled = !loading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JagooYellow,
                            contentColor = JagooInkBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                color = JagooInkBlack,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                "Confirmar cobro y marcar entregado",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = JagooInkBlack
                            )
                        }
                    }
                } else {
                    // 4 cajas de dígitos
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (idx in 0 until 4) {
                            val char = pinDigits.getOrNull(idx)?.toString()
                            val active = idx == pinDigits.length && !isLocked
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (char != null) JagooInkBlack else JagooBackground,
                                border = BorderStroke(
                                    width = if (active) 2.dp else 1.dp,
                                    color = when {
                                        isLocked -> JagooRed.copy(alpha = 0.5f)
                                        active -> JagooInkBlack
                                        else -> Color(0xFFD5DCD7)
                                    }
                                ),
                                modifier = Modifier.size(width = 54.dp, height = 58.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = char ?: "•",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp,
                                        color = if (char != null) Color.White else JagooTextMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JagooRed.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg!!,
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = JagooRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (isLocked) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JagooRed.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Esta entrega está bloqueada por 3 intentos fallidos. Notificamos al administrador.",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = JagooRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!isLocked) {
                        // Teclado numérico 3x4
                        val rows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf("C", "0", "DEL")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    row.forEach { key ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = JagooBackground,
                                            border = BorderStroke(1.dp, Color(0xFFE5E8E6)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(enabled = !loading) {
                                                    when (key) {
                                                        "C" -> pinDigits = ""
                                                        "DEL" -> if (pinDigits.isNotEmpty()) pinDigits = pinDigits.dropLast(1)
                                                        else -> if (pinDigits.length < 4) pinDigits += key
                                                    }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (key == "DEL") {
                                                    Icon(
                                                        Icons.AutoMirrored.Rounded.Backspace,
                                                        contentDescription = "Borrar",
                                                        tint = JagooInkBlack,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = if (key == "C") "Limpiar" else key,
                                                        fontFamily = PoppinsFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = if (key == "C") 12.sp else 18.sp,
                                                        color = JagooInkBlack
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { submitPin() },
                            enabled = pinDigits.length == 4 && !loading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JagooYellow,
                                contentColor = JagooInkBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (loading) {
                                CircularProgressIndicator(
                                    color = JagooInkBlack,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = if (isCash) "Validar PIN y continuar" else "Validar PIN y entregar",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = JagooInkBlack
                                )
                            }
                        }
                    }
                }

                TextButton(
                    onClick = { if (!loading) onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isLocked) "Cerrar" else "Cancelar",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = JagooTextSecondary
                    )
                }
            }
        }
    }
}
