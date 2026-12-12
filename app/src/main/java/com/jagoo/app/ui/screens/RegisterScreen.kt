package com.jagoo.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.jagoo.app.R
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.data.EcuadorCedulaValidator
import com.jagoo.app.data.IdAgeResult
import com.jagoo.app.data.IdAgeVerifier
import com.jagoo.app.ui.components.LegalLinks
import kotlinx.coroutines.launch
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.AuthState
import com.jagoo.app.viewmodel.AuthViewModel

private val ErrorRed = Color(0xFFB71C1C)
private val WarningBg = Color(0xFFF3F5F4)
private val WarningText = Color(0xFF111815)
private val VerifiedGreenBg = Color(0xFFE6F9EE)

@Composable
fun RegisterScreen(
    authViewModel: AuthViewModel,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    val state            by authViewModel.state.collectAsState()
    val email            by authViewModel.email.collectAsState()
    val password         by authViewModel.password.collectAsState()
    val fullName         by authViewModel.fullName.collectAsState()
    val phone            by authViewModel.phone.collectAsState()
    val cedula           by authViewModel.cedula.collectAsState()
    val birthDate        by authViewModel.birthDate.collectAsState()
    val termsAccepted    by authViewModel.termsAccepted.collectAsState()
    val phoneOtpSent     by authViewModel.phoneOtpSent.collectAsState()
    val phoneOtpVerified by authViewModel.phoneOtpVerified.collectAsState()
    val otpLoading       by authViewModel.otpLoading.collectAsState()
    val otpMessage       by authViewModel.otpMessage.collectAsState()

    var passwordVisible by remember { mutableStateOf(false) }
    var otpCode         by remember { mutableStateOf("") }
    var submitAttempted by remember { mutableStateOf(false) }
    var cedulaPhotoCaptured by remember { mutableStateOf(false) }
    var cedulaScanLoading by remember { mutableStateOf(false) }
    var cedulaScanNotice by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scanScope = rememberCoroutineScope()

    fun handleCedulaScan(res: IdAgeResult) {
        cedulaScanLoading = false
        cedulaPhotoCaptured = true
        when (res) {
            is IdAgeResult.Adult -> {
                authViewModel.onBirthDateChange(res.birthDate)
                cedulaScanNotice = "Foto capturada · Fecha detectada: ${res.birthDate} (${res.age} años)"
            }
            is IdAgeResult.Minor -> {
                authViewModel.onBirthDateChange(res.birthDate)
                cedulaScanNotice = "Foto capturada · Fecha detectada: ${res.birthDate} (${res.age} años)"
            }
            is IdAgeResult.Unreadable -> {
                cedulaScanNotice = "Foto de cédula capturada. Verifica que tu número y fecha estén correctos."
            }
        }
    }

    val cedulaCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            cedulaScanLoading = true
            cedulaScanNotice = null
            scanScope.launch {
                val jpegBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val out = java.io.ByteArrayOutputStream()
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
                        out.toByteArray()
                    }.getOrNull()
                }
                authViewModel.onCedulaPhotoChange(jpegBytes)
                handleCedulaScan(IdAgeVerifier.verifyFromBitmap(bitmap))
            }
        }
    }

    val cedulaGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            cedulaScanLoading = true
            cedulaScanNotice = null
            scanScope.launch {
                val jpegBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        com.jagoo.app.data.ImageCompressor.compressToJpeg(context, uri)
                    }.getOrNull()
                }
                authViewModel.onCedulaPhotoChange(jpegBytes)
                handleCedulaScan(IdAgeVerifier.verifyFromUri(context, uri))
            }
        }
    }

    // Validaciones en vivo por campo (mensajes claros debajo de cada campo)
    val nameError = remember(fullName, submitAttempted) {
        if (!submitAttempted && fullName.isEmpty()) null
        else if (fullName.trim().length < 3 || !fullName.trim().contains(" "))
            "Ingresa tus nombres y apellidos completos."
        else null
    }
    val phoneDigits = phone.filter { it.isDigit() }
    val phoneValid = (phoneDigits.length == 10 && phoneDigits.startsWith("09")) ||
        (phoneDigits.length == 12 && phoneDigits.startsWith("5939"))
    val phoneError = remember(phone, submitAttempted) {
        if (!submitAttempted && phone.isEmpty()) null
        else if (!phoneValid) "Ingresa un celular ecuatoriano válido (ej. 0991234567)."
        else null
    }
    val cedulaError = remember(cedula, submitAttempted) {
        if (!submitAttempted && cedula.isEmpty()) null
        else if (cedula.length < 10) "La cédula debe tener 10 dígitos."
        else if (!EcuadorCedulaValidator.isValidEcuadorCedula(cedula))
            "Cédula ecuatoriana inválida. Verifica provincia y dígito verificador."
        else null
    }
    val parsedBirth = remember(birthDate) { authViewModel.parseBirthDate(birthDate) }
    val computedAge = remember(parsedBirth) { parsedBirth?.let { authViewModel.calculateAge(it) } }
    val birthError = remember(birthDate, parsedBirth, submitAttempted) {
        if (!submitAttempted && birthDate.isEmpty()) null
        else if (parsedBirth == null) "Usa el formato DD/MM/AAAA (ej. 15/08/2000)."
        else null
    }
    val emailError = remember(email, submitAttempted) {
        val clean = email.trim()
        if (!submitAttempted && clean.isEmpty()) null
        else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(clean).matches())
            "Ingresa un correo electrónico válido."
        else null
    }
    val passwordError = remember(password, submitAttempted) {
        if (!submitAttempted && password.isEmpty()) null
        else if (password.length < 8 || !password.any { it.isLetter() } || !password.any { it.isDigit() })
            "Mínimo 8 caracteres incluyendo letras y números."
        else null
    }

    LaunchedEffect(state) {
        if (state is AuthState.Customer) onRegisterSuccess()
    }

    if (state is AuthState.ConfirmEmail) {
        ConfirmEmailNotice(
            email = (state as AuthState.ConfirmEmail).email,
            onGoToLogin = { authViewModel.clearError(); onNavigateToLogin() }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            // ── Header con botón atrás (48 dp) + logo oficial centrado con >=24dp aire ──
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                IconButton(
                    onClick = { authViewModel.clearError(); onNavigateToLogin() },
                    modifier = Modifier.align(Alignment.CenterStart).size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver a iniciar sesión",
                        tint = Color(0xFF0F1A14)
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.jagoo_logo_black),
                    contentDescription = "Jagoo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .height(38.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Crear cuenta en Jagoo",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = JagooTextPrimary,
                modifier = Modifier.fillMaxWidth().semantics { heading() }
            )

            Text(
                text = "Valida tu identidad con tu cédula una sola vez",
                fontFamily = HelveticaFontFamily,
                fontSize = 13.5.sp,
                color = JagooTextMuted,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(JagooSpacing.md))

            // ── 1. Nombres y apellidos ────────────────────────────────────
            OutlinedTextField(
                value = fullName,
                onValueChange = { authViewModel.onFullNameChange(it) },
                label = { Text("Nombres y apellidos", fontFamily = HelveticaFontFamily) },
                placeholder = { Text("Ej. María Fernanda López", fontFamily = HelveticaFontFamily) },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = JagooGreen) },
                isError = nameError != null,
                supportingText = nameError?.let { msg -> { FieldErrorText(msg) } },
                singleLine = true,
                colors = textFieldColorsRegister(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            // ── 2. Teléfono celular ───────────────────────────────────────
            OutlinedTextField(
                value = phone,
                onValueChange = { authViewModel.onPhoneChange(it.filter { ch -> ch.isDigit() || ch == '+' }.take(13)) },
                label = { Text("Teléfono celular", fontFamily = HelveticaFontFamily) },
                placeholder = { Text("Ej. 0991234567", fontFamily = HelveticaFontFamily) },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = JagooGreen) },
                isError = phoneError != null,
                supportingText = phoneError?.let { msg -> { FieldErrorText(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                colors = textFieldColorsRegister(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            // ── 3. Número de cédula ecuatoriana (sin escaneo) ─────────────
            OutlinedTextField(
                value = cedula,
                onValueChange = { authViewModel.onCedulaChange(it) },
                label = { Text("Número de cédula ecuatoriana", fontFamily = HelveticaFontFamily) },
                placeholder = { Text("10 dígitos (ej. 1104567890)", fontFamily = HelveticaFontFamily) },
                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = JagooGreen) },
                isError = cedulaError != null,
                supportingText = cedulaError?.let { msg -> { FieldErrorText(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = textFieldColorsRegister(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            // ── 4. Fecha de nacimiento (DD/MM/AAAA) ───────────────────────
            OutlinedTextField(
                value = birthDate,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(8)
                    val formatted = buildString {
                        digits.forEachIndexed { idx, c ->
                            append(c)
                            if ((idx == 1 || idx == 3) && idx != digits.lastIndex) append('/')
                        }
                    }
                    authViewModel.onBirthDateChange(formatted)
                },
                label = { Text("Fecha de nacimiento (DD/MM/AAAA)", fontFamily = HelveticaFontFamily) },
                placeholder = { Text("Ej. 15/08/2000", fontFamily = HelveticaFontFamily) },
                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = JagooGreen) },
                isError = birthError != null,
                supportingText = birthError?.let { msg -> { FieldErrorText(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = textFieldColorsRegister(),
                modifier = Modifier.fillMaxWidth()
            )

            // ── Captura de foto de cédula (dentro del registro) ───────────
            Surface(
                color = if (cedulaPhotoCaptured) VerifiedGreenBg else Color.White,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (cedulaPhotoCaptured) JagooGreen.copy(alpha = 0.45f) else Color(0xFFDDE2DF)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (cedulaPhotoCaptured) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = JagooGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (cedulaPhotoCaptured) "Foto de cédula capturada" else "Capturar foto de tu cédula",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = JagooTextPrimary
                        )
                    }
                    Text(
                        text = cedulaScanNotice
                            ?: "Toma una foto o sube una imagen de tu cédula. Se guarda de forma privada y solo el administrador autorizado puede revisarla para verificar tu edad (+18) conforme a la Ley de Protección de Datos Personales.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 11.5.sp,
                        color = if (cedulaPhotoCaptured) JagooGreen else JagooTextMuted
                    )
                    if (cedulaScanLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = JagooGreen,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Analizando cédula…",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 12.sp,
                                color = JagooGreen
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { cedulaCameraLauncher.launch(null) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (cedulaPhotoCaptured) "Retomar foto" else "Tomar foto",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                            OutlinedButton(
                                onClick = { cedulaGalleryLauncher.launch("image/*") },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, JagooGreen.copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, null, tint = JagooGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Galería",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = JagooGreen
                                )
                            }
                        }
                    }
                }
            }

            // Aviso informativo si es menor de 18 años (sí permite registrarse)
            if (computedAge != null && computedAge < 18) {
                Surface(
                    color = WarningBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = WarningText, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Tienes $computedAge años. Puedes registrarte normalmente, pero los pedidos en licorerías estarán bloqueados hasta cumplir 18 años.",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.sp,
                            color = WarningText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // ── 5. Correo electrónico ─────────────────────────────────────
            OutlinedTextField(
                value = email,
                onValueChange = { authViewModel.onEmailChange(it.trim()) },
                label = { Text("Correo electrónico", fontFamily = HelveticaFontFamily) },
                placeholder = { Text("tu@correo.com", fontFamily = HelveticaFontFamily) },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = JagooGreen) },
                isError = emailError != null,
                supportingText = emailError?.let { msg -> { FieldErrorText(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                colors = textFieldColorsRegister(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            // ── 6. Contraseña segura ──────────────────────────────────────
            OutlinedTextField(
                value = password,
                onValueChange = { authViewModel.onPasswordChange(it) },
                label = { Text("Contraseña (mín. 8 caracteres, letras y números)", fontFamily = HelveticaFontFamily) },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = JagooGreen) },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                            tint = JagooTextMuted
                        )
                    }
                },
                isError = passwordError != null,
                supportingText = passwordError?.let { msg -> { FieldErrorText(msg) } },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                colors = textFieldColorsRegister(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(JagooSpacing.sm))

            // ── Casilla obligatoria de Términos y Política de Privacidad ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = termsAccepted,
                    onCheckedChange = { authViewModel.onTermsAcceptedChange(it) },
                    colors = CheckboxDefaults.colors(
                        checkedColor = JagooGreen,
                        checkmarkColor = Color.White
                    ),
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Acepto los términos y la política de privacidad" }
                )
                Text(
                    text = "Acepto los términos y la política de privacidad (v${AuthViewModel.POLICY_VERSION})",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 13.sp,
                    color = JagooTextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            LegalLinks()

            Spacer(modifier = Modifier.height(JagooSpacing.sm))

            // ── Error general del servidor ────────────────────────────────
            if (state is AuthState.Error) {
                Text(
                    text = (state as AuthState.Error).message,
                    fontFamily = HelveticaFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = ErrorRed,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                )
                Spacer(modifier = Modifier.height(JagooSpacing.sm))
            }

            // ── Botón Registrarme (desactivado hasta aceptar términos) ────
            Button(
                onClick = {
                    submitAttempted = true
                    if (state is AuthState.Error) authViewModel.clearError()
                    if (nameError != null || phoneError != null || cedulaError != null ||
                        birthError != null || emailError != null || passwordError != null
                    ) {
                        authViewModel.setValidationError("Revisa los campos marcados en rojo antes de continuar.")
                        return@Button
                    }
                    authViewModel.register()
                },
                enabled = termsAccepted && state !is AuthState.Loading,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = JagooYellow,
                    disabledContainerColor = JagooYellow.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                if (state is AuthState.Loading) {
                    CircularProgressIndicator(
                        color = JagooGreen,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Registrarme",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = JagooGreen
                    )
                }
            }

            Spacer(modifier = Modifier.height(JagooSpacing.sm))

            TextButton(
                onClick = { authViewModel.clearError(); onNavigateToLogin() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "¿Ya tienes cuenta? Inicia sesión",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 14.sp,
                    color = JagooGreen
                )
            }
        }
    }
}

@Composable
private fun FieldErrorText(message: String) {
    Text(
        text = message,
        fontFamily = HelveticaFontFamily,
        fontSize = 12.sp,
        color = ErrorRed,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Composable
private fun ConfirmEmailNotice(email: String, onGoToLogin: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(JagooBackground).padding(JagooSpacing.xl),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Email,
                contentDescription = null,
                tint = JagooGreen,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(JagooSpacing.md))
            Text(
                text = "Revisa tu correo",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = JagooTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(JagooSpacing.sm))
            Text(
                text = "Enviamos un enlace de confirmación a $email.\nÁbrelo y luego vuelve aquí para iniciar sesión.",
                fontFamily = HelveticaFontFamily,
                fontSize = 14.sp,
                color = JagooTextMuted,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(JagooSpacing.lg))
            Button(
                onClick = onGoToLogin,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                Text(
                    text = "Ir a iniciar sesión",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = JagooGreen
                )
            }
        }
    }
}

@Composable
private fun textFieldColorsRegister() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = JagooGreen,
    unfocusedBorderColor = Color(0xFFBDBDBD),
    focusedLabelColor = JagooGreen,
    cursorColor = JagooGreen,
    errorBorderColor = ErrorRed,
    errorLabelColor = ErrorRed
)
