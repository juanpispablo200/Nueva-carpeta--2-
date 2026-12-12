package com.jagoo.driver.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jagoo.driver.R
import com.jagoo.driver.ui.theme.*
import com.jagoo.driver.viewmodel.DriverAuthState
import com.jagoo.driver.viewmodel.DriverAuthViewModel

private val DriverHeroDarkTop = Color(0xFF0F1A14)
private val DriverHeroDarkEnd = Color(0xFF0D2619)
private val DriverInkBlack    = Color(0xFF0F1A14)
private val DriverAccentGreen = Color(0xFF00B05A)
private val DriverAccentGold  = Color(0xFFFFD600)
private val DriverFieldBg     = Color(0xFFF7F7F5)

@Composable
fun DriverLoginScreen(
    authViewModel: DriverAuthViewModel,
    onLoginSuccess: () -> Unit
) {
    val state    by authViewModel.state.collectAsState()
    val email    by authViewModel.email.collectAsState()
    val password by authViewModel.password.collectAsState()

    var isRegisterMode  by remember { mutableStateOf(false) }
    var fullName        by remember { mutableStateOf("") }
    var phone           by remember { mutableStateOf("") }
    var vehicleType     by remember { mutableStateOf("moto") }
    var plate           by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state is DriverAuthState.Repartidor) onLoginSuccess()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DriverHeroDarkTop, DriverHeroDarkTop, DriverHeroDarkEnd)
                )
            )
    ) {
        val viewportHeight = maxHeight
        // Cuadrícula tenue + ruta curva punteada en la cabecera oscura
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            val w = size.width
            val h = size.height

            val gridColor = Color.White.copy(alpha = 0.05f)
            for (i in 1..4) {
                val x = w * (i / 5f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.5f)
            }
            for (j in 1..4) {
                val y = h * (j / 5f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
            }

            val node1 = Offset(w * 0.56f, h * 0.44f)
            val node2 = Offset(w * 0.93f, h * 0.30f)
            val path = Path().apply {
                moveTo(0f, h * 0.52f)
                cubicTo(w * 0.18f, h * 0.44f, w * 0.36f, h * 0.55f, node1.x, node1.y)
                cubicTo(w * 0.70f, h * 0.30f, w * 0.80f, h * 0.22f, node2.x, node2.y)
            }
            drawPath(
                path = path,
                color = DriverAccentGold.copy(alpha = 0.75f),
                style = Stroke(
                    width = 5f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 18f), 0f)
                )
            )

            drawCircle(DriverAccentGold.copy(alpha = 0.24f), radius = 26f, center = node1)
            drawCircle(DriverAccentGold, radius = 15f, center = node1)
            drawCircle(DriverInkBlack, radius = 6f, center = node1)

            drawCircle(DriverAccentGold.copy(alpha = 0.24f), radius = 22f, center = node2)
            drawCircle(DriverAccentGold, radius = 10f, center = node2)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            // Cabecera Hero oscura #0F1A14 -> verde muy oscuro con logo blanco centrado y >=24dp aire
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        top = if (isRegisterMode) 16.dp else 24.dp,
                        bottom = if (isRegisterMode) 16.dp else 32.dp
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.jagoo_logo_white),
                        contentDescription = "Jagoo Rider",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(42.dp)
                            .semantics { heading() }
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = DriverAccentGreen
                    ) {
                        Text(
                            text = "RIDER",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(if (isRegisterMode) 16.dp else 24.dp))

                Text(
                    text = if (isRegisterMode) "Únete al equipo." else "Reparte fácil.",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isRegisterMode) 26.sp else 32.sp,
                    lineHeight = if (isRegisterMode) 30.sp else 36.sp,
                    letterSpacing = (-0.8).sp,
                    color = Color.White
                )
                Text(
                    text = if (isRegisterMode) "Gana a tu ritmo." else "Gana rápido.",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isRegisterMode) 26.sp else 32.sp,
                    lineHeight = if (isRegisterMode) 30.sp else 36.sp,
                    letterSpacing = (-0.8).sp,
                    color = DriverAccentGreen
                )

                if (!isRegisterMode) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Conéctate en tu ciudad y recibe entregas al instante.",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }

            val sheetMinHeight = (viewportHeight - if (isRegisterMode) 165.dp else 270.dp).coerceAtLeast(460.dp)

            // Hoja blanca inferior que llena toda la pantalla y distribuye el espacio sin huecos
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color.White,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = sheetMinHeight)
            ) {
                Column(
                    verticalArrangement = if (isRegisterMode) Arrangement.Top else Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sheetMinHeight)
                        .navigationBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD5DBD7))
                        )

                        Spacer(Modifier.height(16.dp))

                        // Selector Iniciar sesión / Crear cuenta (pestaña activa negra)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(DriverFieldBg)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(false to "Iniciar sesión", true to "Crear cuenta").forEach { (regTab, label) ->
                                val selected = isRegisterMode == regTab
                                Surface(
                                    onClick = {
                                        isRegisterMode = regTab
                                        if (state is DriverAuthState.Error) authViewModel.clearError()
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (selected) DriverInkBlack else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                        Text(
                                            text = label,
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (selected) Color.White else Color(0xFF4B5563)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Text(
                            text = if (isRegisterMode) "Registro de repartidor" else "Inicia sesión",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 23.sp,
                            color = DriverInkBlack,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = if (isRegisterMode) "Crea tu cuenta y sube tus documentos para empezar"
                            else "Bienvenido de vuelta",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 13.5.sp,
                            color = JagooTextSecondary
                        )

                        Spacer(Modifier.height(18.dp))

                    if (isRegisterMode) {
                        Text(
                            text = "NOMBRE COMPLETO",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = Color(0xFF3E4842)
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            placeholder = {
                                Text("Ej. Carlos Mendoza", fontFamily = HelveticaFontFamily, fontSize = 14.sp, color = Color(0xFF8C9690))
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = Color(0xFF3E4842), modifier = Modifier.size(20.dp))
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = driverSoftFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = "CELULAR",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = Color(0xFF3E4842)
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            placeholder = {
                                Text("0991234567", fontFamily = HelveticaFontFamily, fontSize = 14.sp, color = Color(0xFF8C9690))
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.Phone, contentDescription = null, tint = Color(0xFF3E4842), modifier = Modifier.size(20.dp))
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = driverSoftFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = "VEHÍCULO Y PLACA",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = Color(0xFF3E4842)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("moto" to "Moto", "carro" to "Auto").forEach { (key, label) ->
                                val active = vehicleType == key
                                Surface(
                                    onClick = { vehicleType = key },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) DriverInkBlack else DriverFieldBg,
                                    border = if (active) null else BorderStroke(1.dp, Color(0xFFDDE3DF)),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (key == "moto") Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar,
                                            contentDescription = null,
                                            tint = if (active) DriverAccentGold else Color(0xFF3E4842),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            fontFamily = HelveticaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (active) Color.White else Color(0xFF121A15)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = plate,
                            onValueChange = { plate = it.uppercase().take(10) },
                            placeholder = {
                                Text("Placa (ej. LBA-1234, opcional)", fontFamily = HelveticaFontFamily, fontSize = 14.sp, color = Color(0xFF8C9690))
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.Badge, contentDescription = null, tint = Color(0xFF3E4842), modifier = Modifier.size(20.dp))
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = driverSoftFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(12.dp))
                    }

                    Text(
                        text = "CORREO ELECTRÓNICO",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.7.sp,
                        color = Color(0xFF3E4842)
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = authViewModel::onEmailChange,
                        placeholder = {
                            Text(
                                "tucorreo@ejemplo.com",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 14.sp,
                                color = Color(0xFF8C9690)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Email,
                                contentDescription = null,
                                tint = Color(0xFF3E4842),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = driverSoftFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "CONTRASEÑA",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.7.sp,
                        color = Color(0xFF3E4842)
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = authViewModel::onPasswordChange,
                        placeholder = {
                            Text(
                                if (isRegisterMode) "Mínimo 6 caracteres" else "Tu contraseña",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 14.sp,
                                color = Color(0xFF8C9690)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = Color(0xFF3E4842),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Ocultar" else "Mostrar",
                                    tint = Color(0xFF3E4842)
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = driverSoftFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isRegisterMode) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "¿Olvidaste tu contraseña?",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = Color(0xFF121A15),
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clickable { showResetDialog = true }
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }

                        Spacer(Modifier.height(16.dp))
                    } // Fin del bloque superior del formulario

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (state is DriverAuthState.Error) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFFEE2E2))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = (state as DriverAuthState.Error).message,
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = Color(0xFF7F1D1D),
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { liveRegion = LiveRegionMode.Assertive }
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        // Botón principal amarillo
                        Button(
                            onClick = {
                                if (state is DriverAuthState.Error) authViewModel.clearError()
                                if (isRegisterMode) {
                                    authViewModel.registerDriver(
                                        fullName = fullName,
                                        phone = phone,
                                        vehicleType = vehicleType,
                                        plate = plate
                                    )
                                } else {
                                    authViewModel.login()
                                }
                            },
                            enabled = state !is DriverAuthState.Loading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DriverAccentGold,
                                contentColor = DriverInkBlack,
                                disabledContainerColor = DriverAccentGold.copy(alpha = 0.55f),
                                disabledContentColor = DriverInkBlack.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            if (state is DriverAuthState.Loading) {
                                CircularProgressIndicator(
                                    color = DriverInkBlack,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text(
                                    text = if (isRegisterMode) "Crear cuenta de repartidor" else "Ingresar",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = {
                                isRegisterMode = !isRegisterMode
                                if (state is DriverAuthState.Error) authViewModel.clearError()
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, DriverInkBlack.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = if (isRegisterMode) "¿Ya tienes cuenta? Inicia sesión"
                                else "¿Aún no tienes cuenta? Regístrate como repartidor",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DriverInkBlack,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        if (showResetDialog) {
            DriverResetPasswordDialog(
                initialEmail = email,
                onDismiss = { showResetDialog = false },
                onConfirm = { emailToReset ->
                    authViewModel.resetPassword(
                        emailAddress = emailToReset,
                        onSuccess = { showResetDialog = false },
                        onError = { }
                    )
                }
            )
        }
    }
}

@Composable
private fun driverSoftFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor   = DriverFieldBg,
    unfocusedContainerColor = DriverFieldBg,
    focusedBorderColor      = DriverHeroDarkTop,
    unfocusedBorderColor    = Color.Transparent,
    cursorColor             = DriverHeroDarkTop
)

@Composable
private fun DriverResetPasswordDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var emailInput by remember { mutableStateOf(initialEmail) }
    var sent by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Recuperar contraseña",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = DriverHeroDarkTop
                )
                Spacer(Modifier.height(12.dp))
                if (sent) {
                    Text(
                        text = "Revisa tu correo — te enviamos un enlace para restablecer tu contraseña.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 14.sp,
                        color = JagooTextPrimary
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DriverHeroDarkTop),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Entendido", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Ingresa tu correo y te enviaremos un enlace de recuperación.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 13.sp,
                        color = JagooTextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        placeholder = { Text("tucorreo@ejemplo.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = driverSoftFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = onDismiss) { Text("Cancelar", color = JagooTextSecondary) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                sent = true
                                onConfirm(emailInput)
                            },
                            enabled = emailInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DriverHeroDarkTop)
                        ) {
                            Text("Enviar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
