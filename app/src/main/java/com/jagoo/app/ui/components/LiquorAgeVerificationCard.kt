package com.jagoo.app.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.data.EcuadorCedulaValidator
import com.jagoo.app.data.ImageCompressor
import com.jagoo.app.data.remote.SupabaseClient
import com.jagoo.app.ui.theme.*
import com.jagoo.app.data.IdAgeResult
import com.jagoo.app.data.IdAgeVerifier
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
private data class CustomerAgeProfileDto(
    val cedula: String? = null,
    @SerialName("birth_date") val birthDate: String? = null,
    @SerialName("es_mayor_de_edad") val esMayorDeEdad: Boolean = false,
    @SerialName("age_verification_status") val status: String = "sin_enviar",
    @SerialName("age_verification_photo_path") val photoPath: String? = null,
    @SerialName("age_verification_reason") val reason: String? = null
)

/**
 * Tarjeta de verificación única de edad (+18) para compras en licorerías.
 * Si el cliente ya subió su cédula en el registro o antes y es +18 (no rechazado), muestra confirmación.
 * Si es menor de 18, bloquea la compra. Si falta foto o fue rechazado, permite subirla aquí con consentimiento.
 */
@Composable
fun LiquorAgeVerificationCard(
    onEligibilityChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val supabase = SupabaseClient.client

    var loadingProfile by remember { mutableStateOf(true) }
    var profile by remember { mutableStateOf<CustomerAgeProfileDto?>(null) }

    var cedula by remember { mutableStateOf("") }
    var birthDateText by remember { mutableStateOf("") }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var consentAccepted by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var scanHint by remember { mutableStateOf<String?>(null) }

    fun parseDdMmYyyy(input: String): LocalDate? {
        val clean = input.trim()
        return runCatching {
            LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US))
        }.getOrNull()
    }

    fun isAdultIso(iso: String?): Boolean? {
        if (iso.isNullOrBlank()) return null
        val d = runCatching { LocalDate.parse(iso.take(10)) }.getOrNull() ?: return null
        return Period.between(d, LocalDate.now()).years >= 18
    }

    suspend fun loadAgeProfile() {
        loadingProfile = true
        val uid = supabase.auth.currentUserOrNull()?.id
        if (uid == null) {
            loadingProfile = false
            onEligibilityChanged(false)
            return
        }
        val fetched = runCatching {
            supabase.from("profiles")
                .select { filter { eq("id", uid) } }
                .decodeSingleOrNull<CustomerAgeProfileDto>()
        }.getOrNull()
        profile = fetched
        if (fetched != null) {
            if (cedula.isBlank() && !fetched.cedula.isNullOrBlank()) cedula = fetched.cedula
            if (birthDateText.isBlank() && !fetched.birthDate.isNullOrBlank()) {
                runCatching {
                    val d = LocalDate.parse(fetched.birthDate.take(10))
                    birthDateText = d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US))
                }
            }
        }
        val adult = isAdultIso(fetched?.birthDate)
        val hasPhoto = !fetched?.photoPath.isNullOrBlank() || fetched?.status == "aprobado"
        val rejected = fetched?.status == "rechazado"
        onEligibilityChanged(adult == true && hasPhoto && !rejected)
        loadingProfile = false
    }

    LaunchedEffect(Unit) { loadAgeProfile() }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                        out.toByteArray()
                    }.getOrNull()
                }
                photoBytes = bytes
                when (val res = IdAgeVerifier.verifyFromBitmap(bitmap)) {
                    is IdAgeResult.Adult -> {
                        birthDateText = res.birthDate
                        scanHint = "Foto lista · Fecha detectada: ${res.birthDate}"
                    }
                    is IdAgeResult.Minor -> {
                        birthDateText = res.birthDate
                        scanHint = "Fecha detectada: ${res.birthDate} (menor de 18 años)"
                    }
                    is IdAgeResult.Unreadable -> {
                        scanHint = "Foto capturada. Verifica tu cédula y fecha de nacimiento."
                    }
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { ImageCompressor.compressToJpeg(context, uri) }.getOrNull()
                }
                photoBytes = bytes
                when (val res = IdAgeVerifier.verifyFromUri(context, uri)) {
                    is IdAgeResult.Adult -> {
                        birthDateText = res.birthDate
                        scanHint = "Foto lista · Fecha detectada: ${res.birthDate}"
                    }
                    is IdAgeResult.Minor -> {
                        birthDateText = res.birthDate
                        scanHint = "Fecha detectada: ${res.birthDate} (menor de 18 años)"
                    }
                    is IdAgeResult.Unreadable -> {
                        scanHint = "Foto seleccionada. Verifica tu cédula y fecha de nacimiento."
                    }
                }
            }
        }
    }

    if (loadingProfile) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = JagooGreen, strokeWidth = 2.dp)
                Text("Verificando elegibilidad +18…", fontFamily = HelveticaFontFamily, fontSize = 13.sp, color = JagooTextSecondary)
            }
        }
        return
    }

    val adultFromProfile = isAdultIso(profile?.birthDate)
    val alreadyVerified = adultFromProfile == true &&
        (!profile?.photoPath.isNullOrBlank() || profile?.status == "aprobado") &&
        profile?.status != "rechazado"

    // Caso 1: Menor de 18 años registrado -> bloqueo absoluto
    if (adultFromProfile == false) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
            border = BorderStroke(1.dp, Color(0xFFEF9A9A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Warning, null, tint = Color(0xFFC62828), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "Compra bloqueada — Menor de 18 años",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFFB71C1C)
                    )
                    Text(
                        "La venta de bebidas alcohólicas está prohibida para menores de edad.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 12.sp,
                        color = Color(0xFF7F1D1D)
                    )
                }
            }
        }
        return
    }

    // Caso 2: Ya tiene verificación enviada o aprobada
    if (alreadyVerified) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEBF7F0)),
            border = BorderStroke(1.dp, JagooGreen.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VerifiedUser, null, tint = JagooGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        if (profile?.status == "aprobado") "Edad verificada (+18) ✓" else "Verificación de edad enviada (+18)",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = JagooGreen
                    )
                    Text(
                        "El repartidor solo confirmará visualmente que quien recibe es mayor de edad, sin pedirte ni fotografiar tu cédula.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 11.5.sp,
                        color = JagooTextSecondary
                    )
                }
            }
        }
        return
    }

    // Caso 3: Primera compra en licorería sin foto subida (o verificación rechazada)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, JagooGreen),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Badge, null, tint = JagooGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Verificación única de edad (+18)",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = JagooGreen,
                    modifier = Modifier.semantics { heading() }
                )
            }

            if (profile?.status == "rechazado") {
                Surface(color = Color(0xFFFFEBEE), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Tu verificación anterior fue rechazada${profile?.reason?.let { ": $it" } ?: ""}. Vuelve a subir una foto clara de tu cédula.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 12.sp,
                        color = Color(0xFFB71C1C),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                Text(
                    "Solo se solicita una vez para comprar en licorerías. Tu foto se guarda de forma privada y solo el administrador la revisa.",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 12.sp,
                    color = JagooTextSecondary
                )
            }

            OutlinedTextField(
                value = cedula,
                onValueChange = { cedula = it.filter { c -> c.isDigit() }.take(10) },
                label = { Text("Número de cédula (10 dígitos)", fontFamily = HelveticaFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = birthDateText,
                onValueChange = { raw ->
                    val d = raw.filter { it.isDigit() }.take(8)
                    birthDateText = buildString {
                        d.forEachIndexed { idx, ch ->
                            append(ch)
                            if ((idx == 1 || idx == 3) && idx != d.lastIndex) append('/')
                        }
                    }
                },
                label = { Text("Fecha de nacimiento (DD/MM/AAAA)", fontFamily = HelveticaFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { cameraLauncher.launch(null) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (photoBytes != null) "Retomar" else "Foto cédula",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
                OutlinedButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, JagooGreen),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Galería", fontFamily = HelveticaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = JagooGreen)
                }
            }

            if (photoBytes != null || scanHint != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        scanHint ?: "Foto de cédula lista para subir.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 11.5.sp,
                        color = JagooGreen
                    )
                }
            }

            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                Checkbox(
                    checked = consentAccepted,
                    onCheckedChange = { consentAccepted = it },
                    colors = CheckboxDefaults.colors(checkedColor = JagooGreen),
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                )
                Text(
                    "Autorizo a Jagoo a almacenar y verificar mi cédula de forma confidencial únicamente para confirmar que soy mayor de 18 años (Ley Orgánica de Protección de Datos Personales).",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 11.5.sp,
                    color = JagooTextPrimary,
                    modifier = Modifier.weight(1f).padding(top = 8.dp)
                )
            }

            if (errorMsg != null) {
                Text(errorMsg!!, fontFamily = HelveticaFontFamily, fontSize = 12.sp, color = Color(0xFFC62828), fontWeight = FontWeight.Medium)
            }

            Button(
                onClick = {
                    errorMsg = null
                    if (!EcuadorCedulaValidator.isValidEcuadorCedula(cedula)) {
                        errorMsg = "Número de cédula ecuatoriana inválido (verifica el dígito verificador)."
                        return@Button
                    }
                    val parsed = parseDdMmYyyy(birthDateText)
                    if (parsed == null) {
                        errorMsg = "Ingresa una fecha válida en formato DD/MM/AAAA."
                        return@Button
                    }
                    val age = Period.between(parsed, LocalDate.now()).years
                    if (age < 18) {
                        errorMsg = "Lo sentimos, debes ser mayor de 18 años para comprar en licorerías."
                        return@Button
                    }
                    val bytes = photoBytes
                    if (bytes == null || bytes.isEmpty()) {
                        errorMsg = "Toma o selecciona una foto de tu cédula."
                        return@Button
                    }
                    if (!consentAccepted) {
                        errorMsg = "Debes aceptar el consentimiento de tratamiento de datos personales."
                        return@Button
                    }

                    submitting = true
                    scope.launch {
                        try {
                            val uid = supabase.auth.currentUserOrNull()?.id
                                ?: throw IllegalStateException("Sesión no iniciada")
                            val path = "$uid/cedula.jpg"
                            supabase.storage.from("customer-id-verifications").upload(
                                path = path,
                                data = bytes
                            ) { upsert = true }
                            val isoDate = parsed.format(DateTimeFormatter.ISO_LOCAL_DATE)
                            supabase.postgrest.rpc(
                                function = "submit_customer_age_verification",
                                parameters = buildJsonObject {
                                    put("p_cedula", JsonPrimitive(cedula))
                                    put("p_birth_date", JsonPrimitive(isoDate))
                                    put("p_photo_path", JsonPrimitive(path))
                                    put("p_consent_accepted", JsonPrimitive(true))
                                }
                            )
                            loadAgeProfile()
                        } catch (_: Exception) {
                            errorMsg = "No se pudo guardar la foto de tu cédula. Revisa tu conexión e intenta de nuevo."
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (submitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = JagooGreen, strokeWidth = 2.dp)
                } else {
                    Text(
                        "Enviar verificación (+18)",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = JagooGreen
                    )
                }
            }
        }
    }
}
