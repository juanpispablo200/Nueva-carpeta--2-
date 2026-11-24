package com.jagoo.driver.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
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
import com.jagoo.driver.ui.theme.HeaderBottomShape
import com.jagoo.driver.ui.theme.JagooBackground
import com.jagoo.driver.ui.theme.JagooGreen
import com.jagoo.driver.ui.theme.JagooHeaderBrush
import com.jagoo.driver.ui.theme.JagooRed
import com.jagoo.driver.ui.theme.JagooTextMuted
import com.jagoo.driver.ui.theme.JagooTextPrimary
import com.jagoo.driver.ui.theme.JagooYellow
import com.jagoo.driver.ui.theme.PillShape
import com.jagoo.driver.ui.theme.PoppinsFontFamily
import com.jagoo.driver.viewmodel.DriverAuthState
import com.jagoo.driver.viewmodel.DriverAuthViewModel

@Composable
fun DriverLoginScreen(
    authViewModel: DriverAuthViewModel,
    onLoginSuccess: () -> Unit
) {
    val state    by authViewModel.state.collectAsState()
    val email    by authViewModel.email.collectAsState()
    val password by authViewModel.password.collectAsState()

    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state is DriverAuthState.Repartidor) {
            onLoginSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        // Banda de marca: mismo degradado y esquinas (28 dp) que los encabezados
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(HeaderBottomShape)
                .background(JagooHeaderBrush)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 100.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(88.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
            ) {
                Icon(
                    imageVector = Icons.Default.TwoWheeler,
                    contentDescription = null,
                    tint = JagooGreen,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Jagoo Driver",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                color = JagooGreen,
                modifier = Modifier.semantics { heading() }
            )

            Text(
                text = "Acceso exclusivo para repartidores",
                fontFamily = PoppinsFontFamily,
                fontSize = 14.sp,
                color = JagooTextMuted
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Iniciar sesión / Registro",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = JagooTextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() }
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { authViewModel.onEmailChange(it) },
                label = { Text("Email de Repartidor", fontFamily = PoppinsFontFamily) },
                leadingIcon = {
                    Icon(Icons.Default.Email, contentDescription = null, tint = JagooGreen)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { authViewModel.onPasswordChange(it) },
                label = { Text("Contraseña", fontFamily = PoppinsFontFamily) },
                leadingIcon = {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = JagooGreen)
                },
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
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (state is DriverAuthState.Error) {
                Text(
                    text = (state as DriverAuthState.Error).message,
                    fontFamily = PoppinsFontFamily,
                    fontSize = 13.sp,
                    color = JagooRed,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Botón Ingresar
            Button(
                onClick = {
                    if (state is DriverAuthState.Error) authViewModel.clearError()
                    authViewModel.login()
                },
                enabled = state !is DriverAuthState.Loading,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (state is DriverAuthState.Loading) {
                    CircularProgressIndicator(color = JagooGreen, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        text = "Ingresar como Repartidor",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = JagooGreen
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Botón Registrar (en caso de que el usuario aún no exista en Supabase Auth)
            TextButton(
                onClick = {
                    if (state is DriverAuthState.Error) authViewModel.clearError()
                    authViewModel.registerDriver()
                },
                enabled = state !is DriverAuthState.Loading,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "¿No existe tu cuenta? Registrar como Repartidor",
                    fontFamily = PoppinsFontFamily,
                    fontSize = 13.sp,
                    color = JagooGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
