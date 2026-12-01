package com.jagoo.driver.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import com.jagoo.driver.ui.theme.*
import com.jagoo.driver.viewmodel.DriverAuthState
import com.jagoo.driver.viewmodel.DriverAuthViewModel

private val DriverHeroDark   = Color(0xFF073E1E)
private val DriverHeroLight  = Color(0xFF0E6131)
private val DriverAccentGold = Color(0xFFFFC828)
private val DriverFieldBg    = Color(0xFFF2F4F3)

@Composable
fun DriverLoginScreen(
    authViewModel: DriverAuthViewModel,
    onLoginSuccess: () -> Unit
) {
    val state    by authViewModel.state.collectAsState()
    val email    by authViewModel.email.collectAsState()
    val password by authViewModel.password.collectAsState()

    var passwordVisible by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state is DriverAuthState.Repartidor) onLoginSuccess()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DriverHeroDark, DriverHeroLight, DriverHeroDark)
                )
            )
    ) {
        // Cuadrícula tenue + ruta curva amarilla punteada
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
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

            val node1 = Offset(w * 0.52f, h * 0.45f)
            val node2 = Offset(w * 0.94f, h * 0.34f)
            val path = Path().apply {
                moveTo(0f, h * 0.48f)
                cubicTo(w * 0.18f, h * 0.40f, w * 0.34f, h * 0.56f, node1.x, node1.y)
                cubicTo(w * 0.68f, h * 0.30f, w * 0.80f, h * 0.24f, node2.x, node2.y)
            }
            drawPath(
                path = path,
                color = DriverAccentGold.copy(alpha = 0.72f),
                style = Stroke(
                    width = 5f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 18f), 0f)
                )
            )

            drawCircle(DriverAccentGold.copy(alpha = 0.20f), radius = 26f, center = node1)
            drawCircle(DriverAccentGold, radius = 16f, center = node1)
            drawCircle(DriverHeroDark, radius = 6f, center = node1)

            drawCircle(DriverAccentGold.copy(alpha = 0.22f), radius = 22f, center = node2)
            drawCircle(DriverAccentGold, radius = 10f, center = node2)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Cabecera Hero verde bosque
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DriverAccentGold)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TwoWheeler,
                            contentDescription = null,
                            tint = DriverHeroDark,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "jagoo",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        letterSpacing = (-0.5).sp,
                        color = Color.White,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                Spacer(Modifier.height(64.dp))

                Text(
                    text = "Pide fácil.",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    letterSpacing = (-0.8).sp,
                    color = Color.White
                )
                Text(
                    text = "Llega rápido.",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    letterSpacing = (-0.8).sp,
                    color = DriverAccentGold
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Los restaurantes de tu ciudad, a un toque.\nSigue tu pedido en vivo.",
                    fontFamily = PoppinsFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )

                Spacer(Modifier.height(16.dp))
            }

            // Hoja blanca inferior (sin botón de registro, solo Ingresar)
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color.White,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD5DBD7))
                    )

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = "Inicia sesión",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        color = Color(0xFF121A15),
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Bienvenido de vuelta",
                        fontFamily = PoppinsFontFamily,
                        fontSize = 14.sp,
                        color = JagooTextSecondary
                    )

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = "CORREO ELECTRÓNICO",
                        fontFamily = PoppinsFontFamily,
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
                                fontFamily = PoppinsFontFamily,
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

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "CONTRASEÑA",
                        fontFamily = PoppinsFontFamily,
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
                                "Tu contraseña",
                                fontFamily = PoppinsFontFamily,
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

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "¿Olvidaste tu contraseña?",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color(0xFF121A15),
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier
                                .clickable { showResetDialog = true }
                                .padding(vertical = 4.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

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
                                fontFamily = PoppinsFontFamily,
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

                    // Botón principal amarillo "Ingresar"
                    Button(
                        onClick = {
                            if (state is DriverAuthState.Error) authViewModel.clearError()
                            authViewModel.login()
                        },
                        enabled = state !is DriverAuthState.Loading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DriverAccentGold,
                            contentColor = Color(0xFF121A15),
                            disabledContainerColor = DriverAccentGold.copy(alpha = 0.55f),
                            disabledContentColor = Color(0xFF121A15).copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        if (state is DriverAuthState.Loading) {
                            CircularProgressIndicator(
                                color = DriverHeroDark,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = "Ingresar",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Botón secundario con borde verde "Crear una cuenta nueva"
                    OutlinedButton(
                        onClick = {
                            if (state is DriverAuthState.Error) authViewModel.clearError()
                            authViewModel.registerDriver()
                        },
                        enabled = state !is DriverAuthState.Loading,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, DriverHeroDark.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Crear una cuenta nueva",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = DriverHeroDark
                        )
                    }

                    Spacer(Modifier.height(12.dp))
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
    focusedBorderColor      = DriverHeroDark,
    unfocusedBorderColor    = Color.Transparent,
    cursorColor             = DriverHeroDark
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
                    color = DriverHeroDark
                )
                Spacer(Modifier.height(12.dp))
                if (sent) {
                    Text(
                        text = "Revisa tu correo — te enviamos un enlace para restablecer tu contraseña.",
                        fontFamily = PoppinsFontFamily,
                        fontSize = 14.sp,
                        color = JagooTextPrimary
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DriverHeroDark),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Entendido", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Ingresa tu correo y te enviaremos un enlace de recuperación.",
                        fontFamily = PoppinsFontFamily,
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
                            colors = ButtonDefaults.buttonColors(containerColor = DriverHeroDark)
                        ) {
                            Text("Enviar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
