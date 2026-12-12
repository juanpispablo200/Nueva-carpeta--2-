package com.jagoo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.data.remote.SupabaseClient
import com.jagoo.app.data.remote.parseIsoMillis
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.ProductViewModel
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Locale

@Serializable
private data class ChatMsgRow(
    val id: String = "",
    @SerialName("conversacion_id") val conversacionId: String = "",
    @SerialName("autor_id") val autorId: String = "",
    val tipo: String = "texto",
    val contenido: JsonObject = JsonObject(emptyMap()),
    @SerialName("creado_en") val creadoEn: String = ""
)

@Serializable
private data class ChatMsgInsert(
    @SerialName("conversacion_id") val conversacionId: String,
    @SerialName("autor_id") val autorId: String,
    val tipo: String,
    val contenido: JsonObject
)

@Serializable
private data class ChatPropuestaRow(
    val id: String = "",
    @SerialName("conversacion_id") val conversacionId: String = "",
    val version: Int = 1,
    val items: JsonElement = JsonArray(emptyList()),
    val subtotal: Double = 0.0,
    val envio: Double = 0.0,
    val total: Double = 0.0,
    @SerialName("acepta_cliente") val aceptaCliente: Boolean = false,
    @SerialName("acepta_negocio") val aceptaNegocio: Boolean = false,
    val estado: String = "activa",
    @SerialName("expira_en") val expiraEn: String = ""
)

@Composable
fun PharmacyChatScreen(
    restaurantId: String,
    restaurantName: String,
    productViewModel: ProductViewModel,
    onBackClick: () -> Unit
) {
    val supabase = SupabaseClient.client
    val scope = rememberCoroutineScope()
    val addresses by productViewModel.addresses.collectAsState()
    val primaryAddress = addresses.find { it.isPrimary }
    val myUid = supabase.auth.currentUserOrNull()?.id

    var convId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<ChatMsgRow>>(emptyList()) }
    var propuestas by remember { mutableStateOf<List<ChatPropuestaRow>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmPropuesta by remember { mutableStateOf<ChatPropuestaRow?>(null) }
    var selectedPayMethod by remember { mutableStateOf("cash") }
    var accepting by remember { mutableStateOf(false) }

    // Reloj para contador de expiración de 10 minutos
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    suspend fun loadThread(id: String) {
        try {
            messages = supabase.from("mensajes")
                .select { filter { eq("conversacion_id", id) } }
                .decodeList<ChatMsgRow>()
                .sortedBy { it.creadoEn }
            propuestas = supabase.from("propuestas")
                .select { filter { eq("conversacion_id", id) } }
                .decodeList<ChatPropuestaRow>()
                .sortedByDescending { it.version }
        } catch (_: Exception) {}
    }

    LaunchedEffect(restaurantId) {
        loading = true
        errorMsg = null
        try {
            // Refrescar sesión automáticamente si expiró el token
            if (supabase.auth.currentUserOrNull() == null) {
                runCatching { supabase.auth.refreshCurrentSession() }
            }
            if (supabase.auth.currentUserOrNull() == null) {
                loading = false
                errorMsg = "Inicia sesión en tu cuenta para chatear con la farmacia."
                return@LaunchedEffect
            }
            val id = kotlinx.coroutines.withTimeout(15_000L) {
                supabase.postgrest
                    .rpc("iniciar_chat_farmacia", buildJsonObject { put("p_negocio_id", restaurantId) })
                    .decodeAs<String>()
            }
            convId = id
            loadThread(id)
            // Realtime para mensajes y propuestas
            try {
                val ch = supabase.realtime.channel("pharma-chat-$id")
                ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "mensajes" }
                    .onEach { loadThread(id) }
                    .launchIn(this)
                ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "propuestas" }
                    .onEach { loadThread(id) }
                    .launchIn(this)
                ch.subscribe()
            } catch (_: Exception) {}
            loading = false
            // Respaldo cada 8s para internet lento
            while (true) {
                delay(8_000L)
                loadThread(id)
            }
        } catch (e: Exception) {
            loading = false
            val raw = e.message.orEmpty()
            errorMsg = if (raw.contains("NO_AUTENTICADO", ignoreCase = true)) {
                "Tu sesión expiró. Cierra sesión y vuelve a iniciar sesión para chatear."
            } else {
                "No se pudo abrir el chat con la farmacia. Intenta tocar el botón de actualizar arriba."
            }
        }
    }

    fun sendClientMessage(tipo: String, text: String) {
        val id = convId ?: return
        val uid = myUid ?: return
        val clean = text.trim()
        if (clean.isBlank()) return
        sending = true
        errorMsg = null
        scope.launch {
            try {
                kotlinx.coroutines.withTimeout(15_000L) {
                    supabase.from("mensajes").insert(
                        ChatMsgInsert(
                            conversacionId = id,
                            autorId = uid,
                            tipo = tipo,
                            contenido = buildJsonObject { put("texto", clean) }
                        )
                    )
                }
                inputText = ""
                loadThread(id)
            } catch (_: Exception) {
                errorMsg = "No se pudo enviar el mensaje. Intenta de nuevo."
            } finally {
                sending = false
            }
        }
    }

    val propuestasById = remember(propuestas) { propuestas.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
            .imePadding()
            .navigationBarsPadding()
    ) {
        // Header verde institucional
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(JagooGreen)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = restaurantName,
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Chat de pedido personalizado",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
            IconButton(
                onClick = { convId?.let { scope.launch { loadThread(it) } } },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Actualizar chat", tint = JagooYellow)
            }
        }

        if (loading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = JagooGreen)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.autorId == myUid
                    when (msg.tipo) {
                        "sistema" -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFE6F9EE),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = msg.contenido["texto"]?.jsonPrimitive?.contentOrNull ?: "",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooGreen,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        "propuesta" -> {
                            val propId = msg.contenido["propuesta_id"]?.jsonPrimitive?.contentOrNull
                            val prop = propId?.let { propuestasById[it] }
                            if (prop != null) {
                                val expMs = parseIsoMillis(prop.expiraEn) ?: 0L
                                val remSec = ((expMs - nowMs) / 1000L).coerceAtLeast(0L)
                                val expired = prop.estado == "expirada" || (prop.estado == "activa" && expMs > 0L && remSec == 0L)
                                val isActive = prop.estado == "activa" && !expired

                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (prop.estado == "aceptada") Color(0xFFE6F9EE) else JagooCardWhite
                                    ),
                                    border = BorderStroke(
                                        1.5.dp,
                                        when {
                                            prop.estado == "aceptada" -> JagooGreen
                                            isActive -> JagooYellow
                                            else -> Color(0xFFDDE2DF)
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Propuesta v${prop.version}",
                                                fontFamily = PoppinsFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = JagooGreen
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                border = BorderStroke(1.dp, com.jagoo.app.ui.theme.JagooInkBlack),
                                                color = when {
                                                    prop.estado == "aceptada" -> JagooGreen
                                                    prop.estado == "reemplazada" -> Color(0xFFECEFF1)
                                                    expired -> Color(0xFFFFEBEE)
                                                    else -> JagooYellow
                                                }
                                            ) {
                                                Text(
                                                    text = when {
                                                        prop.estado == "aceptada" -> "Aceptada ✓"
                                                        prop.estado == "reemplazada" -> "Reemplazada"
                                                        expired -> "Expirada"
                                                        else -> "Expira en ${remSec / 60}:${String.format(Locale.US, "%02d", remSec % 60)}"
                                                    },
                                                    fontFamily = HelveticaFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = when {
                                                        prop.estado == "aceptada" -> com.jagoo.app.ui.theme.JagooInkBlack
                                                        expired -> JagooRed
                                                        else -> com.jagoo.app.ui.theme.JagooInkBlack
                                                    },
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        // Ítems de la propuesta
                                        val arr = prop.items as? JsonArray ?: JsonArray(emptyList())
                                        arr.forEach { el ->
                                            val obj = el.jsonObject
                                            val nombre = obj["nombre"]?.jsonPrimitive?.contentOrNull ?: "Producto"
                                            val cant = obj["cantidad"]?.jsonPrimitive?.intOrNull ?: 1
                                            val precio = obj["precio_unitario"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                                            val disp = obj["disponible"]?.jsonPrimitive?.booleanOrNull ?: true
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${cant}x $nombre" + if (!disp) " (No disponible)" else "",
                                                    fontFamily = HelveticaFontFamily,
                                                    fontSize = 12.5.sp,
                                                    color = if (disp) JagooTextPrimary else JagooRed,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = if (disp) "$${String.format(Locale.US, "%.2f", precio * cant)}" else "—",
                                                    fontFamily = HelveticaFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                    color = JagooTextPrimary
                                                )
                                            }
                                        }

                                        Text(
                                            text = "Subtotal: $${String.format(Locale.US, "%.2f", prop.subtotal)} · Envío: $${String.format(Locale.US, "%.2f", prop.envio)}",
                                            fontFamily = HelveticaFontFamily,
                                            fontSize = 12.sp,
                                            color = JagooTextMuted
                                        )
                                        Text(
                                            text = "Total: $${String.format(Locale.US, "%.2f", prop.total)}",
                                            fontFamily = PoppinsFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp,
                                            color = JagooGreen
                                        )
                                        Text(
                                            text = "Farmacia: ${if (prop.aceptaNegocio) "De acuerdo ✓" else "Pendiente"} · Tú: ${if (prop.aceptaCliente) "De acuerdo ✓" else "Pendiente"}",
                                            fontFamily = HelveticaFontFamily,
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF5A5A5A)
                                        )

                                        if (isActive && !prop.aceptaCliente) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        inputText = "Por favor, necesito un cambio en la propuesta v${prop.version}: "
                                                    },
                                                    shape = PillShape,
                                                    border = BorderStroke(1.dp, JagooGreen),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Text("Pedir cambios", color = JagooGreen, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                                }
                                                Button(
                                                    onClick = { confirmPropuesta = prop },
                                                    shape = PillShape,
                                                    colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("De acuerdo", color = JagooGreen, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isMine) JagooGreen else Color.White,
                                    border = if (isMine) null else BorderStroke(1.dp, Color(0xFFE0E4E2)),
                                    modifier = Modifier.fillMaxWidth(0.84f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        if (msg.tipo == "lista_cliente") {
                                            Text(
                                                text = "Lista solicitada",
                                                fontFamily = HelveticaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = if (isMine) JagooYellow else JagooGreen
                                            )
                                        }
                                        Text(
                                            text = msg.contenido["texto"]?.jsonPrimitive?.contentOrNull ?: "",
                                            fontFamily = HelveticaFontFamily,
                                            fontSize = 13.sp,
                                            color = if (isMine) Color.White else JagooTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                fontFamily = HelveticaFontFamily,
                fontSize = 12.sp,
                color = JagooRed,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        // Barra inferior de envío
        Surface(color = Color.White, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ej. 1 caja Paracetamol 500mg, 1 Azitromicina...", fontSize = 12.5.sp) },
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val tipo = if (messages.none { it.tipo == "lista_cliente" }) "lista_cliente" else "texto"
                        sendClientMessage(tipo, inputText)
                    },
                    enabled = !sending && inputText.isNotBlank() && convId != null,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar mensaje", tint = JagooYellow, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    // Diálogo de método de pago (solo Efectivo o Transferencia) al pulsar "De acuerdo"
    confirmPropuesta?.let { prop ->
        AlertDialog(
            onDismissRequest = { if (!accepting) confirmPropuesta = null },
            title = {
                Text(
                    "Confirmar pedido ($${String.format(Locale.US, "%.2f", prop.total)})",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = JagooGreen
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Elige tu método de pago para despachar a Jagoo Rider:",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 13.sp,
                        color = Color(0xFF5A5A5A)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("cash" to "Efectivo", "transfer" to "Transferencia").forEach { (key, label) ->
                            val sel = selectedPayMethod == key
                            OutlinedButton(
                                onClick = { selectedPayMethod = key },
                                shape = PillShape,
                                border = BorderStroke(if (sel) 2.dp else 1.2.dp, com.jagoo.app.ui.theme.JagooInkBlack),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (sel) JagooYellow else Color.White
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(label, color = com.jagoo.app.ui.theme.JagooInkBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !accepting,
                    onClick = {
                        accepting = true
                        scope.launch {
                            try {
                                supabase.postgrest.rpc(
                                    "aceptar_propuesta",
                                    buildJsonObject {
                                        put("p_propuesta_id", prop.id)
                                        put("p_payment_method", selectedPayMethod)
                                        primaryAddress?.fullAddress?.let { put("p_delivery_address", it) }
                                        primaryAddress?.lat?.let { put("p_delivery_lat", it) }
                                        primaryAddress?.lng?.let { put("p_delivery_lng", it) }
                                        primaryAddress?.reference?.takeIf { it.isNotBlank() }?.let { put("p_delivery_reference", it) }
                                    }
                                )
                                confirmPropuesta = null
                                convId?.let { loadThread(it) }
                            } catch (e: Exception) {
                                errorMsg = e.message ?: "No se pudo confirmar la propuesta."
                                confirmPropuesta = null
                            } finally {
                                accepting = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JagooYellow)
                ) {
                    Text("Confirmar", color = JagooGreen, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(enabled = !accepting, onClick = { confirmPropuesta = null }) {
                    Text("Cancelar", color = Color(0xFF5A5A5A))
                }
            }
        )
    }
}
