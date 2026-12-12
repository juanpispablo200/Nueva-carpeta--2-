package com.jagoo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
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
import com.jagoo.app.R
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenDark
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooTextSecondary
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.AuthState
import com.jagoo.app.viewmodel.AuthViewModel

private val LoginHeroDarkTop = Color(0xFF0F1A14)
private val LoginHeroDarkEnd = Color(0xFF0D2619)
private val LoginInkBlack    = Color(0xFF0F1A14)
private val LoginAccentGreen = Color(0xFF00B05A)
private val LoginAccentGold  = Color(0xFFFFD600)
private val LoginFieldBg     = Color(0xFFF7F7F5)

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit
) {
    val state    by authViewModel.state.collectAsState()
    val email    by authViewModel.email.collectAsState()
    val password by authViewModel.password.collectAsState()

    var passwordVisible by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state is AuthState.Customer) {
            onLoginSuccess()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(LoginHeroDarkTop, LoginHeroDarkTop, LoginHeroDarkEnd)
                )
            )
    ) {
        val viewportHeight = maxHeight
        // Fondo de cuadrícula sutil + ruta amarilla punteada en la cabecera oscura
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            val w = size.width
            val h = size.height

            // Cuadrícula tenue estilo mapa
            val gridColor = Color.White.copy(alpha = 0.05f)
            for (i in 1..4) {
                val x = w * (i / 5f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.5f)
            }
            for (j in 1..4) {
                val y = h * (j / 5f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
            }

            // Ruta curva punteada amarilla
            val node1 = Offset(w * 0.56f, h * 0.44f)
            val node2 = Offset(w * 0.93f, h * 0.30f)
            val path = Path().apply {
                moveTo(0f, h * 0.52f)
                cubicTo(w * 0.18f, h * 0.44f, w * 0.36f, h * 0.55f, node1.x, node1.y)
                cubicTo(w * 0.70f, h * 0.30f, w * 0.80f, h * 0.22f, node2.x, node2.y)
            }
            drawPath(
                path = path,
                color = LoginAccentGold.copy(alpha = 0.75f),
                style = Stroke(
                    width = 5f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 18f), 0f)
                )
            )

            // Nodo intermedio (anillo amarillo con centro negro)
            drawCircle(LoginAccentGold.copy(alpha = 0.24f), radius = 26f, center = node1)
            drawCircle(LoginAccentGold, radius = 15f, center = node1)
            drawCircle(LoginInkBlack, radius = 6f, center = node1)

            // Nodo destino derecho
            drawCircle(LoginAccentGold.copy(alpha = 0.24f), radius = 22f, center = node2)
            drawCircle(LoginAccentGold, radius = 10f, center = node2)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            // ── Cabecera Hero oscura #0F1A14 -> verde muy oscuro con logo blanco centrado y 24dp de aire ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 32.dp)
            ) {
                // Logo oficial Jagoo blanco centrado con >= 24dp de aire por lado
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.jagoo_logo_white),
                        contentDescription = "Jagoo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(44.dp)
                            .semantics { heading() }
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "Pide fácil.",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.8).sp,
                    color = Color.White
                )
                Text(
                    text = "Llega rápido.",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.8).sp,
                    color = LoginAccentGreen
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Los restaurantes de tu ciudad, a un toque.\nSigue tu pedido en vivo.",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = Color.White.copy(alpha = 0.82f)
                )
            }

            val sheetMinHeight = (viewportHeight - 270.dp).coerceAtLeast(480.dp)

            // ── Hoja blanca inferior que llena toda la pantalla sin huecos ────────
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color.White,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = sheetMinHeight)
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sheetMinHeight)
                        .navigationBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Manija superior centrada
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
                            color = LoginInkBlack,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Bienvenido de vuelta",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 14.sp,
                            color = JagooTextSecondary
                        )

                        Spacer(Modifier.height(22.dp))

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
                        onValueChange = { authViewModel.onEmailChange(it) },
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
                        colors = softFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(14.dp))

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
                        onValueChange = { authViewModel.onPasswordChange(it) },
                        placeholder = {
                            Text(
                                "Tu contraseña",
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
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff
                                    else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                                    tint = Color(0xFF3E4842)
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = softFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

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

                        Spacer(Modifier.height(16.dp))
                    } // Fin del bloque superior del formulario

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (state is AuthState.Error) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFFFEBEE))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = (state as AuthState.Error).message,
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooRed,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { liveRegion = LiveRegionMode.Assertive }
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        if (state is AuthState.WrongRole) {
                            val role = (state as AuthState.WrongRole).role
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFFFF3E0))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Tu cuenta tiene el rol \"$role\".\nEste rol solo puede acceder desde la página web.",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = Color(0xFFBF360C),
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp,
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
                                if (state is AuthState.Error) authViewModel.clearError()
                                authViewModel.login()
                            },
                            enabled = state !is AuthState.Loading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LoginAccentGold,
                                disabledContainerColor = LoginAccentGold.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            if (state is AuthState.Loading) {
                                CircularProgressIndicator(
                                    color = LoginInkBlack,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text(
                                    text = "Ingresar",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = LoginInkBlack
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Botón secundario negro "Crear una cuenta nueva"
                        OutlinedButton(
                            onClick = { authViewModel.clearError(); onNavigateToRegister() },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, LoginInkBlack.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text(
                                text = "Crear una cuenta nueva",
                                fontFamily = PoppinsFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = LoginInkBlack
                            )
                        }
                    }
                }
            }
        }

        if (showResetDialog) {
            ResetPasswordDialog(
                initialEmail = email,
                onDismiss    = { showResetDialog = false },
                onConfirm    = { emailToReset ->
                    authViewModel.resetPassword(
                        emailAddress = emailToReset,
                        onSuccess = { showResetDialog = false },
                        onError   = { }
                    )
                }
            )
        }
    }
}

@Composable
private fun softFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor   = LoginFieldBg,
    unfocusedContainerColor = LoginFieldBg,
    focusedBorderColor      = LoginInkBlack,
    unfocusedBorderColor    = Color.Transparent,
    cursorColor             = LoginInkBlack
)

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor   = JagooGreen,
    unfocusedBorderColor = Color(0xFFDDE2DF),
    focusedLabelColor    = JagooGreen,
    unfocusedLabelColor  = JagooTextSecondary,
    cursorColor          = JagooGreen
)

@Composable
private fun ResetPasswordDialog(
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
                    color = JagooGreen,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (sent) {
                    Text(
                        text = "Revisa tu correo — te enviamos un enlace para restablecer tu contraseña.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 14.sp,
                        color = JagooTextPrimary,
                        lineHeight = 20.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Entendido", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Ingresa tu email y te enviaremos un enlace para restablecer tu contraseña.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 13.sp,
                        color = JagooTextMuted,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        colors = textFieldColors()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancelar", color = JagooTextMuted)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                sent = true
                                onConfirm(emailInput)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                            enabled = emailInput.isNotBlank(),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Enviar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
