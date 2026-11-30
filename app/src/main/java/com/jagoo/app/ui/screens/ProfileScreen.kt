package com.jagoo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.ui.components.JagooHeader
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooTextSecondary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.viewmodel.AuthViewModel
import com.jagoo.app.viewmodel.DeleteAccountState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.jagoo.app.viewmodel.ProductViewModel
import java.io.File

@Composable
fun ProfileScreen(
    productViewModel: ProductViewModel,
    authViewModel: AuthViewModel,
    onNavigateToAddresses: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onLogout: () -> Unit = {},
    onAccountDeleted: () -> Unit = {}
) {
    val deleteState by authViewModel.deleteState.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmText by remember { mutableStateOf("") }

    LaunchedEffect(deleteState) {
        if (deleteState is DeleteAccountState.Done) {
            showDeleteDialog = false
            authViewModel.resetDeleteState()
            onAccountDeleted()
        }
    }

    if (showDeleteDialog) {
        val loading = deleteState is DeleteAccountState.Loading
        AlertDialog(
            onDismissRequest = {
                if (!loading) {
                    showDeleteDialog = false
                    deleteConfirmText = ""
                    authViewModel.resetDeleteState()
                }
            },
            title = {
                Text("Eliminar mi cuenta", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Esta acción es permanente y no se puede deshacer.",
                        fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                    )
                    Text(
                        "Se borrará: tu perfil, direcciones, favoritos, comprobantes de pago subidos y tu historial de notificaciones.",
                        fontFamily = PoppinsFontFamily, fontSize = 13.sp
                    )
                    Text(
                        "Se conservará sin tus datos personales: los pedidos pasados (por obligación contable), sin nombre, dirección ni notas.",
                        fontFamily = PoppinsFontFamily, fontSize = 13.sp
                    )
                    Text(
                        "Escribe ELIMINAR para confirmar:",
                        fontFamily = PoppinsFontFamily, fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        singleLine = true,
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    (deleteState as? DeleteAccountState.Error)?.let {
                        Text(it.message, color = JagooRed, fontFamily = PoppinsFontFamily, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { authViewModel.deleteAccount() },
                    enabled = !loading && deleteConfirmText.trim().equals("ELIMINAR", ignoreCase = true),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = JagooRed)
                    } else {
                        Text("Eliminar definitivamente", color = JagooRed, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        deleteConfirmText = ""
                        authViewModel.resetDeleteState()
                    },
                    enabled = !loading,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Cancelar", fontFamily = PoppinsFontFamily) }
            }
        )
    }

    val favIds      by productViewModel.favoriteRestaurantIds.collectAsState()
    val primaryAddr  = productViewModel.getPrimaryAddress()

    var displayName  by remember { mutableStateOf("") }
    var displayPhone by remember { mutableStateOf("") }
    var editName     by remember { mutableStateOf("") }
    var editPhone    by remember { mutableStateOf("") }
    var editing      by remember { mutableStateOf(false) }
    var saving       by remember { mutableStateOf(false) }
    var saveMsg      by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val allRestaurants by productViewModel.restaurants.collectAsState()
    var showFavoritesDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    // Foto de perfil persistente en almacenamiento privado de la app
    val avatarFile = remember(context) { File(context.filesDir, "profile_avatar.jpg") }
    var avatarVersion by remember { mutableStateOf(if (avatarFile.exists()) avatarFile.lastModified() else 0L) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    avatarFile.outputStream().use { output -> input.copyTo(output) }
                }
                avatarVersion = System.currentTimeMillis()
                saveMsg = "Foto actualizada"
            }
        }
    }

    // Cargar perfil real desde Supabase al entrar
    LaunchedEffect(Unit) {
        authViewModel.loadProfile { name, phone ->
            displayName  = name.ifBlank { "Mi perfil" }
            displayPhone = phone.ifBlank { "Sin teléfono" }
        }
    }

    if (showFavoritesDialog) {
        val favList = allRestaurants.filter { it.id in favIds }
        AlertDialog(
            onDismissRequest = { showFavoritesDialog = false },
            title = { Text("Negocios Favoritos", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                if (favList.isEmpty()) {
                    Text(
                        "Aún no tienes negocios favoritos. Toca el corazón en cualquier restaurante, tienda, farmacia o licorería para guardarlo aquí.",
                        fontFamily = PoppinsFontFamily,
                        fontSize = 13.sp,
                        color = JagooTextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        favList.forEach { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    r.name,
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = JagooTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { productViewModel.toggleFavorite(r.id) }) {
                                    Text("Quitar", color = JagooRed, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFavoritesDialog = false }) {
                    Text("Cerrar", color = JagooGreen, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showPaymentDialog) {
        AlertDialog(
            onDismissRequest = { showPaymentDialog = false },
            title = { Text("Métodos de Pago", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "• Efectivo al recibir: indica con qué billete pagas y el repartidor lleva tu cambio.",
                        fontFamily = PoppinsFontFamily, fontSize = 13.sp, color = JagooTextPrimary
                    )
                    Text(
                        "• Transferencia bancaria: subes tu comprobante al confirmar el pedido y lo validamos en minutos.",
                        fontFamily = PoppinsFontFamily, fontSize = 13.sp, color = JagooTextPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPaymentDialog = false }) {
                    Text("Entendido", color = JagooGreen, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Centro de Ayuda Jagoo", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• ¿Cómo cambio mi dirección? Toca tu dirección en la parte superior o entra a Mis Direcciones y pulsa GPS.", fontFamily = PoppinsFontFamily, fontSize = 13.sp)
                    Text("• ¿Dónde veo mis pedidos? En la pestaña Pedidos o en Historial de Pedidos.", fontFamily = PoppinsFontFamily, fontSize = 13.sp)
                    Text("• Productos +18 (Licorería): requieren mayoría de edad y validación de cédula al entregar.", fontFamily = PoppinsFontFamily, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Cerrar", color = JagooGreen, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    val heroBrush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(Color(0xFF0A4A23), Color(0xFF0F6834))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
            .verticalScroll(rememberScrollState())
    ) {
        // ── Cabecera verde degradada "Mi Perfil" ─────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Mi Perfil",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clickable { photoPickerLauncher.launch("image/*") }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(JagooYellow)
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        ) {
                            if (avatarVersion > 0L && avatarFile.exists()) {
                                AsyncImage(
                                    model = coil.request.ImageRequest.Builder(context)
                                        .data(avatarFile)
                                        .memoryCacheKey("avatar_$avatarVersion")
                                        .diskCacheKey("avatar_$avatarVersion")
                                        .build(),
                                    contentDescription = "Foto de perfil",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Cambiar foto de perfil",
                                    tint = JagooGreen,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(JagooYellow)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(JagooGreen)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Editar foto",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    val completionPct = listOf(
                        displayName.isNotBlank() && displayName != "Mi perfil",
                        displayPhone.isNotBlank() && displayPhone != "Sin teléfono",
                        avatarVersion > 0L && avatarFile.exists(),
                        primaryAddr.isNotBlank() && !primaryAddr.contains("Sin dirección", ignoreCase = true)
                    ).count { it } * 25

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = displayPhone,
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            androidx.compose.material3.Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    editName = if (displayName == "Mi perfil") "" else displayName
                                    editPhone = if (displayPhone == "Sin teléfono") "" else displayPhone
                                    saveMsg = null
                                    editing = !editing
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Editar perfil",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (editing) "Cerrar" else "Editar perfil",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Barra amarilla de progreso "Completa tu perfil (X%)"
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(completionPct / 100f)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(JagooYellow)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (completionPct >= 100) "Perfil completo (100%)" else "Completa tu perfil ($completionPct%)",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // ── Hoja blanca redondeada con opciones + Cerrar sesión ──────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (editing) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Editar perfil",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = JagooTextPrimary
                        )
                        androidx.compose.material3.OutlinedButton(
                            onClick = { photoPickerLauncher.launch("image/*") },
                            shape = PillShape,
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (avatarVersion > 0L) "Cambiar foto de perfil" else "Subir foto de perfil",
                                color = JagooGreen,
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Nombre completo") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editPhone,
                            onValueChange = { editPhone = it },
                            label = { Text("Teléfono") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { editing = false; saveMsg = null },
                                shape = PillShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEEEEEE)),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Cancelar", color = JagooTextPrimary, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    saving = true
                                    saveMsg = null
                                    authViewModel.updateProfile(editName, editPhone) { ok ->
                                        saving = false
                                        if (ok) {
                                            displayName = editName.trim()
                                            displayPhone = editPhone.trim().ifBlank { "Sin teléfono" }
                                            editing = false
                                            saveMsg = "Guardado"
                                        } else {
                                            saveMsg = "Error al guardar"
                                        }
                                    }
                                },
                                enabled = !saving && editName.isNotBlank(),
                                shape = PillShape,
                                colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                if (saving) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Guardar", color = Color.White, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (saveMsg != null) {
                Text(
                    text = saveMsg!!,
                    fontFamily = PoppinsFontFamily,
                    fontSize = 12.sp,
                    color = if (saveMsg == "Guardado") JagooGreen else JagooRed,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    ProfileMenuItem(
                        icon     = Icons.Default.LocationOn,
                        title    = "Mis Direcciones",
                        subtitle = primaryAddr,
                        onClick  = onNavigateToAddresses
                    )
                    ProfileMenuItem(
                        icon     = Icons.Default.History,
                        title    = "Historial de Pedidos",
                        subtitle = "Ver pedidos anteriores",
                        onClick  = onNavigateToHistory
                    )
                    ProfileMenuItem(
                        icon     = Icons.Default.Favorite,
                        title    = "Negocios Favoritos",
                        subtitle = "${favIds.size} guardados",
                        onClick  = { showFavoritesDialog = true }
                    )
                    ProfileMenuItem(
                        icon     = Icons.Default.CreditCard,
                        title    = "Métodos de Pago",
                        subtitle = "Efectivo / Transferencia",
                        onClick  = { showPaymentDialog = true }
                    )
                    ProfileMenuItem(
                        icon     = Icons.Default.Notifications,
                        title    = "Notificaciones",
                        subtitle = "Configura alertas y promociones",
                        onClick  = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    )
                    ProfileMenuItem(
                        icon     = Icons.AutoMirrored.Filled.HelpOutline,
                        title    = "Centro de Ayuda",
                        subtitle = "Preguntas frecuentes y ayuda",
                        onClick  = { showHelpDialog = true }
                    )

                    androidx.compose.material3.HorizontalDivider(
                        color = Color(0xFFF0F2F5),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onLogout() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFCE8E8))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = JagooRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Cerrar sesión",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = JagooRed
                        )
                    }
                }
            }

            com.jagoo.app.ui.components.LegalLinks()

            TextButton(
                onClick  = { deleteConfirmText = ""; authViewModel.resetDeleteState(); showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text       = "Eliminar mi cuenta",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 13.sp,
                    color      = JagooRed.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onClick() }
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(JagooGreen.copy(alpha = 0.1f))
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title,    fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = JagooTextPrimary)
                Text(text = subtitle, fontFamily = PoppinsFontFamily, fontSize = 12.sp, color = JagooTextSecondary)
            }
        }
        Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color(0xFF5A5A5A), modifier = Modifier.size(20.dp))
    }
}
