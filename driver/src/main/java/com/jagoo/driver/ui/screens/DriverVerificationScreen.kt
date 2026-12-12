package com.jagoo.driver.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.driver.ui.theme.JagooYellow
import com.jagoo.driver.ui.theme.PoppinsFontFamily
import com.jagoo.driver.ui.theme.HelveticaFontFamily
import com.jagoo.driver.viewmodel.DriverDocumentDto
import com.jagoo.driver.viewmodel.VerificationMessageDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private val JagooDriverGreen = Color(0xFF00AF57)

private data class DocSpec(
    val tipo: String,
    val titulo: String,
    val subtitulo: String,
    val icon: ImageVector
)

@Composable
fun DriverVerificationScreen(
    driverName: String,
    vehicleType: String = "moto",
    estadoVerificacion: String,
    motivoVerificacion: String?,
    documentos: List<DriverDocumentDto>,
    mensajes: List<VerificationMessageDto>,
    onUploadDocument: (tipo: String, jpegBytes: ByteArray, onResult: (String?) -> Unit) -> Unit,
    onSendResubmitNotice: (documentoTipo: String?, onResult: (String?) -> Unit) -> Unit,
    onSendMessageToAdmin: (texto: String, onResult: (String?) -> Unit) -> Unit = { _, cb -> cb(null) },
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeUploadTipo by remember { mutableStateOf<String?>(null) }
    var uploadingTipo by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var sendingNotice by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var sendingReply by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onRefresh() }

    fun handleCompressedUpload(tipo: String, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) {
            errorMessage = "No se pudo leer la imagen seleccionada."
            return
        }
        uploadingTipo = tipo
        errorMessage = null
        statusMessage = null
        onUploadDocument(tipo, bytes) { err ->
            uploadingTipo = null
            if (err != null) {
                errorMessage = err
            } else {
                statusMessage = "Documento subido correctamente."
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        val tipo = activeUploadTipo ?: return@rememberLauncherForActivityResult
        if (bitmap != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) { compressBitmapToJpeg(bitmap) }
                handleCompressedUpload(tipo, bytes)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val tipo = activeUploadTipo ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val bmp = BitmapFactory.decodeStream(input)
                            bmp?.let { compressBitmapToJpeg(it) }
                        }
                    }.getOrNull()
                }
                handleCompressedUpload(tipo, bytes)
            }
        }
    }

    val isAuto = vehicleType.equals("carro", ignoreCase = true) || vehicleType.equals("auto", ignoreCase = true)
    val vehicleLabel = if (isAuto) "auto" else "moto"
    val specs = remember(isAuto) {
        listOf(
            DocSpec("cedula", "1. Sube aquí tu Cédula", "Foto clara del frente de tu cédula de identidad", Icons.Rounded.Badge),
            DocSpec(
                "licencia",
                if (isAuto) "2. Sube aquí tu Licencia de Auto" else "2. Sube aquí tu Licencia de Moto",
                if (isAuto) "Licencia vigente tipo B o profesional" else "Licencia vigente tipo A o B",
                Icons.Rounded.DirectionsCar
            ),
            DocSpec(
                "matricula",
                if (isAuto) "3. Sube aquí la Matrícula del Auto" else "3. Sube aquí la Matrícula de la Moto",
                "Documento vigente de tu $vehicleLabel (debe verse clara la placa)",
                if (isAuto) Icons.Rounded.DirectionsCar else Icons.Rounded.TwoWheeler
            )
        )
    }

    val docsByTipo = remember(documentos) { documentos.associateBy { it.tipo } }
    val canUpload = estadoVerificacion in setOf("pendiente", "en_revision", "correccion")
    val hasAnyUploaded = documentos.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F7F5))
            .navigationBarsPadding()
    ) {
        // Cabecera oscura (#0F1A14 -> #0D2619)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color(0xFF0F1A14), Color(0xFF0D2619))
                    )
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Verificación de Repartidor",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Color.White,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Hola, $driverName",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
                TextButton(
                    onClick = onRefresh,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar estado", tint = JagooYellow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Actualizar", color = JagooYellow, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Banner de estado global (color + texto)
            val (bannerBg, bannerFg, bannerTitle, bannerBody) = when (estadoVerificacion) {
                "en_revision" -> Quad(
                    Color(0xFFFFFFFF), Color(0xFF0F1A14),
                    "Documentos en revisión",
                    "Ya recibimos tus 3 documentos. El administrador los está revisando y te notificaremos apenas quedes activo."
                )
                "correccion" -> Quad(
                    Color(0xFFFFF3E0), Color(0xFFBF360C),
                    "Se requiere corrección",
                    "Revisa el documento marcado en naranja, vuelve a subir una foto clara y pulsa \"Ya lo subí, revise\"."
                )
                "rechazado" -> Quad(
                    Color(0xFFFFEBEE), Color(0xFFB71C1C),
                    "Solicitud rechazada",
                    motivoVerificacion?.takeIf { it.isNotBlank() } ?: "Tu solicitud no fue aprobada por el administrador."
                )
                "suspendido" -> Quad(
                    Color(0xFFFFEBEE), Color(0xFF8E0000),
                    "Cuenta suspendida",
                    motivoVerificacion?.takeIf { it.isNotBlank() } ?: "Tu acceso como repartidor fue suspendido temporalmente."
                )
                else -> Quad(
                    Color(0xFFFFFFFF), JagooDriverGreen,
                    "Sube tus 3 documentos",
                    "Para poder conectarte y recibir ofertas, sube fotos claras de tu Cédula, Licencia y Matrícula de la moto."
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bannerBg,
                border = BorderStroke(1.dp, bannerFg.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = bannerFg, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = bannerTitle,
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = bannerFg
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = bannerBody,
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.5.sp,
                            color = Color(0xFF3E4842)
                        )
                    }
                }
            }

            if (statusMessage != null) {
                Text(
                    text = "✓ $statusMessage",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = JagooDriverGreen
                )
            }
            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = Color(0xFFB71C1C)
                )
            }

            // 3 Tarjetas de documentos (Cédula, Licencia, Matrícula)
            if (canUpload) {
                specs.forEach { spec ->
                    val doc = docsByTipo[spec.tipo]
                    val docEstado = doc?.estado ?: "pendiente"
                    val isUploadingThis = uploadingTipo == spec.tipo
                    val (pillBg, pillFg, pillText) = when (docEstado) {
                        "aprobado" -> Triple(Color(0xFF00B05A), Color.White, "Aprobado")
                        "correccion" -> Triple(Color(0xFFFFF3E0), Color(0xFFBF360C), "Corregir")
                        "subido" -> Triple(Color(0xFF0F1A14), Color.White, "Subido")
                        else -> Triple(Color(0xFFF2F2EF), Color(0xFF3F4A44), "Pendiente")
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(
                            1.dp,
                            if (docEstado == "correccion") Color(0xFFE65100) else Color(0xFFE0E4E2)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(spec.icon, contentDescription = null, tint = JagooDriverGreen, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = spec.titulo,
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.5.sp,
                                            color = Color(0xFF1C211E)
                                        )
                                        Text(
                                            text = spec.subtitulo,
                                            fontFamily = HelveticaFontFamily,
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF5A5A5A)
                                        )
                                    }
                                }
                                Surface(shape = CircleShape, color = pillBg) {
                                    Text(
                                        text = pillText,
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = pillFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (!doc?.mensajeAdmin.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFFF3E0),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Mensaje del admin: ${doc!!.mensajeAdmin}",
                                        fontFamily = HelveticaFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFBF360C),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (docEstado == "aprobado") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF00AF57), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Documento verificado y aprobado",
                                        fontFamily = HelveticaFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF00AF57)
                                    )
                                }
                            } else if (isUploadingThis) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = JagooDriverGreen, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Comprimiendo y subiendo...", fontFamily = HelveticaFontFamily, fontSize = 12.5.sp, color = JagooDriverGreen)
                                }
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = {
                                            activeUploadTipo = spec.tipo
                                            cameraLauncher.launch(null)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = JagooDriverGreen),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (doc != null) "Repetir foto" else "Cámara",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = Color.White
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            activeUploadTipo = spec.tipo
                                            galleryLauncher.launch("image/*")
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, JagooDriverGreen),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PhotoLibrary, null, tint = JagooDriverGreen, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Galería",
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = JagooDriverGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Único botón fijo del repartidor (sin texto libre): "Ya lo subí, revise"
                if (hasAnyUploaded) {
                    Button(
                        onClick = {
                            sendingNotice = true
                            errorMessage = null
                            statusMessage = null
                            val docInFix = documentos.firstOrNull { it.estado == "correccion" }?.tipo
                            onSendResubmitNotice(docInFix) { err ->
                                sendingNotice = false
                                if (err != null) errorMessage = err
                                else statusMessage = "Aviso enviado al administrador: \"Ya lo subí, revise\"."
                            }
                        },
                        enabled = !sendingNotice && uploadingTipo == null,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        if (sendingNotice) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = JagooDriverGreen, strokeWidth = 2.dp)
                        } else {
                            Text(
                                text = "Ya lo subí, revise",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = JagooDriverGreen
                            )
                        }
                    }
                }
            }

            // Hilo de mensajes con el administrador (lectura y respuesta)
            Text(
                text = "Mensajes con el Administrador",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF1C211E),
                modifier = Modifier.semantics { heading() }
            )
            if (mensajes.isEmpty()) {
                Text(
                    text = "Aquí aparecerán los mensajes del administrador. También puedes escribirle si tienes alguna duda.",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 12.sp,
                    color = Color(0xFF5A5A5A)
                )
            } else {
                mensajes.forEach { msg ->
                    val isAdmin = msg.autor == "admin"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAdmin) Color.White else Color(0xFFE6F9EE),
                        border = BorderStroke(1.dp, Color(0xFFE0E4E2)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isAdmin) {
                                    "Administrador" + (msg.documentoTipo?.let { " · ${it.uppercase()}" } ?: "")
                                } else {
                                    "Tú"
                                },
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = if (isAdmin) JagooDriverGreen else Color(0xFF00AF57)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = msg.contenido,
                                fontFamily = HelveticaFontFamily,
                                fontSize = 13.sp,
                                color = Color(0xFF1C211E)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    placeholder = { Text("Responder al administrador...", fontSize = 12.5.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val txt = replyText.trim()
                        if (txt.isBlank()) return@Button
                        sendingReply = true
                        errorMessage = null
                        onSendMessageToAdmin(txt) { err ->
                            sendingReply = false
                            if (err != null) errorMessage = err
                            else {
                                replyText = ""
                                statusMessage = "Mensaje enviado al administrador."
                            }
                        }
                    },
                    enabled = !sendingReply && replyText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JagooDriverGreen),
                    modifier = Modifier.height(52.dp)
                ) {
                    if (sendingReply) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Send, contentDescription = "Enviar", tint = JagooYellow, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = onLogout,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color(0xFFB71C1C)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, tint = Color(0xFFB71C1C), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cerrar sesión", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C))
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun compressBitmapToJpeg(bitmap: Bitmap): ByteArray {
    val maxDim = 1280
    val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
        Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1), (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
    } else {
        bitmap
    }
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
    return out.toByteArray()
}
