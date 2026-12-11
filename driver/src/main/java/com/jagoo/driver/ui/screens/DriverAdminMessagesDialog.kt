package com.jagoo.driver.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jagoo.driver.ui.theme.JagooGreen
import com.jagoo.driver.ui.theme.JagooTextPrimary
import com.jagoo.driver.ui.theme.JagooTextSecondary
import com.jagoo.driver.ui.theme.JagooYellow
import com.jagoo.driver.ui.theme.PoppinsFontFamily
import com.jagoo.driver.ui.theme.HelveticaFontFamily
import com.jagoo.driver.viewmodel.VerificationMessageDto

@Composable
internal fun DriverAdminMessagesDialog(
    mensajes: List<VerificationMessageDto>,
    onRefresh: () -> Unit,
    onSendMessage: (String, (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Mensajes del Administrador",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = JagooGreen
                    )
                    IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar", tint = JagooGreen, modifier = Modifier.size(20.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mensajes.isEmpty()) {
                        Text(
                            "Aún no tienes mensajes del administrador. Puedes escribirle aquí y te responderá en el panel.",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.5.sp,
                            color = JagooTextSecondary
                        )
                    } else {
                        mensajes.forEach { msg ->
                            val isAdmin = msg.autor == "admin"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isAdmin) Color(0xFFF3F5F4) else Color(0xFFE6F9EE),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = if (isAdmin) "Administrador" else "Tú",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (isAdmin) JagooGreen else Color(0xFF00AF57)
                                    )
                                    Text(
                                        text = msg.contenido,
                                        fontFamily = HelveticaFontFamily,
                                        fontSize = 13.sp,
                                        color = JagooTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (feedback != null) {
                    Text(
                        text = feedback!!,
                        fontFamily = HelveticaFontFamily,
                        fontSize = 11.5.sp,
                        color = JagooGreen
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Responder al admin...", fontSize = 12.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val txt = input.trim()
                            if (txt.isBlank()) return@Button
                            sending = true
                            feedback = null
                            onSendMessage(txt) { err ->
                                sending = false
                                if (err != null) feedback = err
                                else {
                                    input = ""
                                    feedback = "Mensaje enviado ✓"
                                }
                            }
                        },
                        enabled = !sending && input.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                        modifier = Modifier.height(50.dp)
                    ) {
                        if (sending) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar", tint = JagooYellow, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Cerrar", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, color = JagooTextSecondary)
                }
            }
        }
    }
}
