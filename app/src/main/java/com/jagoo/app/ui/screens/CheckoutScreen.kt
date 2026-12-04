package com.jagoo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import com.jagoo.app.ui.theme.HeaderBottomShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Payments
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.jagoo.app.data.IdAgeResult
import com.jagoo.app.data.IdAgeVerifier
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.JagooHeaderBrush
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import com.jagoo.app.BuildConfig
import com.jagoo.app.data.CashRules
import com.jagoo.app.ui.components.ErrorCard
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Surface
import com.jagoo.app.ui.components.NoticeCard
import com.jagoo.app.viewmodel.OrderPlacement
import com.jagoo.app.viewmodel.CartViewModel
import com.jagoo.app.viewmodel.ProductViewModel
import java.util.Locale

/**
 * CheckoutScreen — Pantalla de confirmación antes de confirmar el pedido.
 * Resume: dirección de entrega, método de pago, cupones, total.
 * El usuario confirma aquí y recién entonces se crea el pedido en BD.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckoutScreen(
    cartViewModel: CartViewModel,
    productViewModel: ProductViewModel,
    settingsViewModel: com.jagoo.app.viewmodel.SettingsViewModel? = null,
    onBackClick: () -> Unit,
    onOrderPlaced: (orderId: String, total: Double, isTransfer: Boolean) -> Unit
) {
    val bankInfoState = settingsViewModel?.bankInfo?.collectAsState()
    val bankInfo = bankInfoState?.value ?: com.jagoo.app.viewmodel.BankInfo()
    val clipboardManager = LocalClipboardManager.current
    var transferProofUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var transferRefNumber by rememberSaveable { mutableStateOf("") }
    var uploadingTransferProof by remember { mutableStateOf(false) }
    var transferUploadError by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }
    var couponExpanded by rememberSaveable { mutableStateOf(false) }
    val transferProofPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            transferProofUri = uri
            transferUploadError = null
        }
    }
    val cartItems by cartViewModel.cartItems.collectAsState()
    val subtotal  = cartViewModel.getSubtotal()
    val fee       = cartViewModel.deliveryFee

    val couponCode     by cartViewModel.couponCode.collectAsState()
    val couponApplied  by cartViewModel.couponApplied.collectAsState()
    val couponDiscount by cartViewModel.couponDiscount.collectAsState()
    val couponError    by cartViewModel.couponError.collectAsState()
    val couponLoading  by cartViewModel.couponLoading.collectAsState()

    val promoState by cartViewModel.promo.collectAsState()
    val promoDiscount = cartViewModel.promoDiscount()
    val total = cartViewModel.getTotal()

    val addresses      by productViewModel.addresses.collectAsState()
    val primaryAddress = addresses.find { it.isPrimary }

    // Cargar dirección primaria al entrar
    LaunchedEffect(primaryAddress) {
        if (primaryAddress != null) {
            cartViewModel.setDeliveryAddress(primaryAddress.fullAddress)
        } else {
            cartViewModel.setDeliveryAddress("")
        }
    }

    // Método de pago: efectivo o transferencia
    var paymentMethod by rememberSaveable { mutableStateOf("cash") }
    var cashText by rememberSaveable { mutableStateOf("") }
    // Verificación estricta +18 (cédula ecuatoriana Módulo 10 + fecha de nacimiento >= 18 años)
    var cedulaInput by rememberSaveable { mutableStateOf("") }
    var birthDayInput by rememberSaveable { mutableStateOf("") }
    var birthMonthInput by rememberSaveable { mutableStateOf("") }
    var birthYearInput by rememberSaveable { mutableStateOf("") }
    var ageConfirmed by rememberSaveable { mutableStateOf(false) }
    var ageVerifiedInfo by rememberSaveable { mutableStateOf<String?>(null) }
    var ageScanLoading by remember { mutableStateOf(false) }
    var ageScanError by remember { mutableStateOf<String?>(null) }
    val checkoutContext = LocalContext.current
    val ageScope = rememberCoroutineScope()

    // Referencia obligatoria del lugar: se guarda 1 sola vez por dirección;
    // si el usuario cambia a otra ubicación/dirección, vuelve a pedirla automáticamente.
    val refPrefs = remember {
        checkoutContext.getSharedPreferences("jagoo_address_refs", android.content.Context.MODE_PRIVATE)
    }
    val addressKey = remember(primaryAddress?.fullAddress) {
        primaryAddress?.fullAddress?.trim()?.lowercase()?.replace(Regex("\\s+"), " ") ?: ""
    }
    var savedReference by remember(addressKey) {
        mutableStateOf(if (addressKey.isNotBlank()) refPrefs.getString("ref_$addressKey", "") ?: "" else "")
    }
    var referenceInput by remember(addressKey) { mutableStateOf(savedReference) }
    var editingReference by remember(addressKey) { mutableStateOf(savedReference.isBlank()) }
    val referenceMissing = primaryAddress != null && referenceInput.trim().length < 4

    fun handleAgeResult(res: IdAgeResult) {
        ageScanLoading = false
        when (res) {
            is IdAgeResult.Adult -> {
                ageConfirmed = true
                ageVerifiedInfo = "${res.age} años · Nac. ${res.birthDate}"
                ageScanError = null
            }
            is IdAgeResult.Minor -> {
                ageConfirmed = false
                ageVerifiedInfo = null
                ageScanError = "Menor de edad detectado (${res.age} años). Solo para mayores de 18."
            }
            is IdAgeResult.Unreadable -> {
                ageConfirmed = false
                ageVerifiedInfo = null
                ageScanError = res.reason
            }
        }
    }

    val idCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            ageScanLoading = true
            ageScanError = null
            ageScope.launch { handleAgeResult(IdAgeVerifier.verifyFromBitmap(bitmap)) }
        }
    }

    val idGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            ageScanLoading = true
            ageScanError = null
            ageScope.launch { handleAgeResult(IdAgeVerifier.verifyFromUri(checkoutContext, uri)) }
        }
    }
    val tendered = CashRules.parseAmount(cashText)
    val change = tendered?.let { CashRules.change(total, it) }
    val cashError = paymentMethod == "cash" && cashText.isNotBlank() && change == null

    val orderState     by cartViewModel.orderState.collectAsState()
    val zones          by cartViewModel.zones.collectAsState()
    val selectedZone   by cartViewModel.selectedZone.collectAsState()
    val minOrder       by cartViewModel.minOrder.collectAsState()
    val prescriptionUri by cartViewModel.prescriptionUri.collectAsState()

    val needsPrescription = cartViewModel.cartRequiresPrescription
    val hasAgeRestricted  = cartViewModel.cartHasAgeRestricted
    val belowMinimum      = subtotal < minOrder
    val zoneMissing       = zones.isNotEmpty() && selectedZone == null
    val loading           = orderState is OrderPlacement.Loading

    val prescriptionPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) cartViewModel.setPrescriptionUri(uri) }

    LaunchedEffect(Unit) {
        cartViewModel.resetOrderState()
        cartViewModel.loadCheckoutConfig()
    }

    // Pedido creado: flujo de transferencia en UNA sola pantalla (sube comprobante y va directo a seguimiento)
    LaunchedEffect(orderState) {
        val state = orderState
        if (state is OrderPlacement.Placed) {
            val proofUri = transferProofUri
            if (state.order.paymentMethod == "transfer" && proofUri != null) {
                uploadingTransferProof = true
                transferUploadError = null
                cartViewModel.uploadPaymentProof(
                    orderId = state.order.id,
                    imageUri = proofUri,
                    referenceNumber = transferRefNumber.trim().takeIf { it.isNotBlank() },
                    amount = state.order.total,
                    context = checkoutContext,
                    onSuccess = {
                        uploadingTransferProof = false
                        onOrderPlaced(state.order.id, state.order.total, false)
                        cartViewModel.resetOrderState()
                    },
                    onError = { errMsg ->
                        uploadingTransferProof = false
                        transferUploadError = errMsg
                        cartViewModel.resetOrderState()
                    }
                )
            } else {
                onOrderPlaced(state.order.id, state.order.total, false)
                cartViewModel.resetOrderState()
            }
        }
    }

    // Si el usuario paga en efectivo y deja el campo vacío, se asume pago exacto para no bloquear el botón
    val effectiveCashTendered = if (paymentMethod == "cash") (tendered ?: total) else null
    val transferProofMissing = paymentMethod == "transfer" && transferProofUri == null
    val canConfirm = primaryAddress != null && !referenceMissing && cartItems.isNotEmpty() && !loading && !uploadingTransferProof &&
        !belowMinimum && !zoneMissing &&
        (!hasAgeRestricted || ageConfirmed) &&
        !transferProofMissing &&
        (paymentMethod == "transfer" || !cashError) &&
        (!needsPrescription || prescriptionUri != null)

    val itemCount = cartItems.sumOf { it.quantity }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF3F6F3))
    ) {
        // ── Header limpio estilo mockup ──────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = JagooGreen,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "Confirmar pedido",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = JagooGreen,
                modifier = Modifier.semantics { heading() }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Banner superior verde con total en píldora amarilla ──────────
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = JagooGreen,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$itemCount ${if (itemCount == 1) "producto" else "productos"} · envío $${String.format(Locale.US, "%.2f", fee)}",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 12.5.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Total a pagar",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                    Surface(
                        shape = PillShape,
                        color = JagooYellow
                    ) {
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", total)}",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = JagooGreen,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // ── Dirección de entrega (con chips rápidos de referencia) ───────
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Dirección de entrega",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = JagooTextPrimary,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        if (primaryAddress != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFF4B8))
                                    .clickable { editingReference = true }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar referencia",
                                    tint = JagooGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (primaryAddress != null) {
                        Text(
                            text = primaryAddress.label,
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = JagooTextPrimary
                        )
                        Text(
                            text = primaryAddress.fullAddress,
                            fontFamily = PoppinsFontFamily,
                            fontSize = 12.5.sp,
                            color = JagooTextMuted
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Referencia (obligatoria)",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = JagooTextPrimary
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val quickRefs = listOf("Casa azul", "Junto a la tienda", "Portón negro")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            quickRefs.forEach { chipText ->
                                val isChosen = referenceInput.trim().equals(chipText, ignoreCase = true)
                                Surface(
                                    shape = PillShape,
                                    color = if (isChosen) JagooGreen else Color(0xFFFFF4B8),
                                    modifier = Modifier.clickable {
                                        referenceInput = chipText
                                        editingReference = true
                                    }
                                ) {
                                    Text(
                                        text = chipText,
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = if (isChosen) Color.White else JagooGreen,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = referenceInput,
                            onValueChange = { referenceInput = it },
                            placeholder = {
                                Text(
                                    "O escribe: frente al parque",
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 13.sp,
                                    color = JagooTextMuted
                                )
                            },
                            singleLine = true,
                            isError = referenceMissing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (referenceMissing) "Escribe una referencia corta (mín. 4 caracteres)." else "Se guarda para esta dirección.",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 11.sp,
                            color = if (referenceMissing) JagooRed else JagooTextMuted
                        )
                    } else {
                        Text(
                            text = "No tienes una dirección configurada. Ve a Perfil → Mis Direcciones.",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 13.sp,
                            color = JagooRed
                        )
                    }
                }
            }

            // ── Zona de entrega (si el admin configuró zonas) ─────────────────
            if (zones.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp).selectableGroup()) {
                        Text(
                            text = "Zona de entrega",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = JagooTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        zones.forEach { zone ->
                            ChoiceRow(
                                title = zone.name,
                                subtitle = "Envío $${String.format(Locale.US, "%.2f", zone.fee)}",
                                selected = selectedZone?.id == zone.id,
                                onSelect = { cartViewModel.selectZone(zone) }
                            )
                        }
                        if (zoneMissing) {
                            Text(
                                text = "Elige tu zona para ver el costo de envío.",
                                fontFamily = PoppinsFontFamily, fontSize = 12.sp, color = JagooRed
                            )
                        }
                    }
                }
            }

            // ── Método de pago (2 tarjetas lado a lado + transferencia en una sola pantalla) ──
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp).selectableGroup()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Payment,
                            contentDescription = null,
                            tint = JagooGreen,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Método de pago",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = JagooTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val cashSelected = paymentMethod == "cash"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (cashSelected) Color(0xFFFFF4B8) else Color.White,
                            border = BorderStroke(
                                width = if (cashSelected) 1.5.dp else 1.dp,
                                color = if (cashSelected) JagooGreen else Color(0xFFDDE2DF)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 84.dp)
                                .selectable(selected = cashSelected, role = Role.RadioButton) {
                                    paymentMethod = "cash"
                                    transferUploadError = null
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Payments,
                                    contentDescription = null,
                                    tint = JagooGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Efectivo",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = JagooGreen
                                )
                                Text(
                                    text = "Pagas al repartidor",
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 11.sp,
                                    color = JagooTextMuted
                                )
                            }
                        }

                        val transferSelected = paymentMethod == "transfer"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (transferSelected) Color(0xFFFFF4B8) else Color.White,
                            border = BorderStroke(
                                width = if (transferSelected) 1.5.dp else 1.dp,
                                color = if (transferSelected) JagooGreen else Color(0xFFDDE2DF)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 84.dp)
                                .selectable(selected = transferSelected, role = Role.RadioButton) {
                                    paymentMethod = "transfer"
                                    cashText = ""
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = JagooGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Transferencia",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = JagooGreen
                                )
                                Text(
                                    text = "Subes el comprobante",
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 11.sp,
                                    color = JagooTextMuted
                                )
                            }
                        }
                    }

                    if (paymentMethod == "transfer") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFEEF7E8))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Deposita $${String.format(Locale.US, "%.2f", total)} y sube tu comprobante aquí",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = JagooGreen
                            )

                            @Composable
                            fun CopyBankLine(label: String, value: String) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(label, fontFamily = PoppinsFontFamily, fontSize = 11.sp, color = JagooTextMuted)
                                        Text(value, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = JagooTextPrimary)
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(value))
                                            copiedNotice = "$label copiado"
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copiar $label", tint = JagooGreen, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            CopyBankLine("Banco", bankInfo.bankName)
                            CopyBankLine("Cuenta ${bankInfo.accountType}", bankInfo.accountNumber)
                            CopyBankLine("Titular", bankInfo.holder)
                            CopyBankLine("CI / RUC", bankInfo.ruc)

                            if (copiedNotice != null) {
                                Text(
                                    text = "✓ $copiedNotice",
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = JagooGreen
                                )
                            }

                            OutlinedTextField(
                                value = transferRefNumber,
                                onValueChange = { transferRefNumber = it.take(30) },
                                label = { Text("Número de referencia (opcional)", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Surface(
                                shape = PillShape,
                                color = if (transferProofUri != null) JagooGreen else Color.White,
                                border = if (transferProofUri != null) null else BorderStroke(1.2.dp, JagooGreen),
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { transferProofPicker.launch("image/*") }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (transferProofUri != null) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        tint = if (transferProofUri != null) Color.White else JagooGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (transferProofUri != null) "Comprobante listo (cambiar)" else "Subir comprobante de transferencia",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (transferProofUri != null) Color.White else JagooGreen
                                    )
                                }
                            }

                            Text(
                                text = if (transferProofUri != null)
                                    "Al confirmar, tu comprobante se enviará al administrador para validación inmediata."
                                else
                                    "Adjunta la captura de tu transferencia para habilitar el botón Confirmar.",
                                fontFamily = PoppinsFontFamily,
                                fontSize = 11.sp,
                                color = if (transferProofUri != null) JagooGreen else JagooTextMuted
                            )

                            if (transferUploadError != null) {
                                Text(
                                    text = transferUploadError!!,
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooRed,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                                )
                            }
                        }
                    }

                    if (paymentMethod == "cash") {
                        val haptic = LocalHapticFeedback.current
                        val exactStr = String.format(Locale.US, "%.2f", total)
                        val quickOptions = buildList {
                            add(exactStr to "Exacto ($${exactStr})")
                            listOf(5, 10, 20, 50).forEach { bill ->
                                if (bill.toDouble() >= total) add(bill.toString() to "$$bill")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            quickOptions.forEach { (amount, label) ->
                                val selectedChip = cashText == amount
                                Box(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(if (selectedChip) JagooGreen else JagooYellow.copy(alpha = 0.25f))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            cashText = amount
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = if (selectedChip) Color.White else JagooGreen
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = cashText,
                            onValueChange = { cashText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(8) },
                            label = { Text("¿Con cuánto pagas?") },
                            placeholder = { Text("Ej: 20.00") },
                            prefix = { Text("$") },
                            isError = cashError,
                            supportingText = {
                                when {
                                    cashError -> Text("Debe ser al menos $${String.format(Locale.US, "%.2f", total)} (el total del pedido).")
                                    change != null -> Text("Tu cambio será $${String.format(Locale.US, "%.2f", change)}.")
                                    else -> Text("Escribe el billete con el que vas a pagar para que llevemos cambio.")
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // ── Verificación automática de cédula (+18) ───────────────────────
            if (hasAgeRestricted) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (ageConfirmed) Color(0xFFE8F5E9) else JagooCardWhite
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (ageConfirmed) JagooGreen.copy(alpha = 0.4f) else Color(0xFFE0E4E2)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (ageConfirmed) Icons.Default.CheckCircle else Icons.Default.Badge,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (ageConfirmed) "Cédula verificada (+18)" else "Verificación de cédula (+18)",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = JagooTextPrimary,
                                modifier = Modifier.semantics { heading() }
                            )
                        }

                        Text(
                            text = if (ageConfirmed) {
                                "Cédula ecuatoriana y mayoría de edad verificadas (" + (ageVerifiedInfo ?: "+18 años") + ")."
                            } else {
                                "Venta exclusiva para mayores de 18 años. Ingresa tu cédula ecuatoriana (10 dígitos) y fecha de nacimiento para validar."
                            },
                            fontFamily = PoppinsFontFamily,
                            fontSize = 12.sp,
                            color = if (ageConfirmed) JagooGreen else JagooTextMuted
                        )

                        OutlinedTextField(
                            value = cedulaInput,
                            onValueChange = {
                                cedulaInput = it.filter(Char::isDigit).take(10)
                                ageConfirmed = false
                                ageVerifiedInfo = null
                                ageScanError = null
                            },
                            label = { Text("Cédula ecuatoriana (10 dígitos)") },
                            placeholder = { Text("Ej. 1104680135") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = birthDayInput,
                                onValueChange = {
                                    birthDayInput = it.filter(Char::isDigit).take(2)
                                    ageConfirmed = false
                                    ageScanError = null
                                },
                                label = { Text("Día") },
                                placeholder = { Text("15") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = birthMonthInput,
                                onValueChange = {
                                    birthMonthInput = it.filter(Char::isDigit).take(2)
                                    ageConfirmed = false
                                    ageScanError = null
                                },
                                label = { Text("Mes") },
                                placeholder = { Text("05") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = birthYearInput,
                                onValueChange = {
                                    birthYearInput = it.filter(Char::isDigit).take(4)
                                    ageConfirmed = false
                                    ageScanError = null
                                },
                                label = { Text("Año") },
                                placeholder = { Text("1995") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1.3f)
                            )
                        }

                        Button(
                            onClick = {
                                when (val res = com.jagoo.app.data.EcuadorCedulaValidator.verifyAdult(
                                    cedulaRaw = cedulaInput,
                                    dayRaw = birthDayInput,
                                    monthRaw = birthMonthInput,
                                    yearRaw = birthYearInput
                                )) {
                                    is com.jagoo.app.data.EcuadorCedulaValidator.ValidationResult.ValidAdult -> {
                                        ageConfirmed = true
                                        ageVerifiedInfo = "${res.age} años · C.I. ${res.cedula}"
                                        ageScanError = null
                                    }
                                    is com.jagoo.app.data.EcuadorCedulaValidator.ValidationResult.InvalidCedula -> {
                                        ageConfirmed = false
                                        ageVerifiedInfo = null
                                        ageScanError = res.reason
                                    }
                                    is com.jagoo.app.data.EcuadorCedulaValidator.ValidationResult.InvalidBirthDate -> {
                                        ageConfirmed = false
                                        ageVerifiedInfo = null
                                        ageScanError = res.reason
                                    }
                                    is com.jagoo.app.data.EcuadorCedulaValidator.ValidationResult.UnderAge -> {
                                        ageConfirmed = false
                                        ageVerifiedInfo = null
                                        ageScanError = "No autorizado: debes tener al menos 18 años para comprar alcohol (edad: ${res.age} años)."
                                    }
                                }
                            },
                            shape = PillShape,
                            colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (ageConfirmed) "Cédula verificada (+18)" else "Validar cédula y edad (+18)",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }

                        if (ageScanLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = JagooGreen,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Analizando cédula en el dispositivo…",
                                    fontFamily = PoppinsFontFamily,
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
                                    onClick = { idCameraLauncher.launch(null) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                                ) {
                                    Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (ageConfirmed) "Reescanear" else "Tomar foto",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color.White
                                    )
                                }
                                OutlinedButton(
                                    onClick = { idGalleryLauncher.launch("image/*") },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, JagooGreen.copy(alpha = 0.4f)),
                                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, null, tint = JagooGreen, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Galería",
                                        fontFamily = PoppinsFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = JagooGreen
                                    )
                                }
                            }
                        }

                        if (ageScanError != null) {
                            Text(
                                text = ageScanError!!,
                                fontFamily = PoppinsFontFamily,
                                fontSize = 12.sp,
                                color = JagooRed,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                            )
                        }
                    }
                }
            }
            if (needsPrescription) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Receta médica",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = JagooTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        NoticeCard(
                            label = "Aviso de receta",
                            message = "Tu pedido tiene productos que requieren receta. La farmacia la revisará antes de aceptar el pedido. Si no la aprueba, el pedido se cancela."
                        )
                        OutlinedButton(
                            onClick = { prescriptionPicker.launch("image/*") },
                            shape = PillShape,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (prescriptionUri == null) "Subir foto de la receta" else "Cambiar foto de la receta",
                                fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold, color = JagooGreen
                            )
                        }
                        Text(
                            text = if (prescriptionUri == null) "Falta la foto de la receta."
                                   else "Receta seleccionada.",
                            fontFamily = PoppinsFontFamily, fontSize = 12.sp,
                            color = if (prescriptionUri == null) JagooRed else JagooGreen,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
            }

            // ── Cupón de descuento (colapsable como el mockup) ────────────────
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp)
                            .clickable { couponExpanded = !couponExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocalOffer,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (couponApplied) "Cupón $couponCode (-$${String.format(Locale.US, "%.2f", couponDiscount)})" else "¿Tienes un cupón?",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = JagooGreen,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        Icon(
                            imageVector = if (couponExpanded || couponApplied) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = JagooGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (couponExpanded || couponApplied) {
                        Spacer(modifier = Modifier.height(10.dp))

                    if (couponApplied) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(JagooGreen.copy(alpha = 0.1f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = JagooGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cupón aplicado: $couponCode",
                                    fontFamily = PoppinsFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = JagooGreen
                                )
                                Text(
                                    text = "Descuento: -$${String.format(Locale.US, "%.2f", couponDiscount)}",
                                    fontFamily = PoppinsFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooGreen
                                )
                            }
                            TextButton(
                                onClick = { cartViewModel.removeCoupon() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Quitar", color = Color(0xFFB71C1C), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = couponCode,
                                onValueChange = { cartViewModel.setCouponCode(it) },
                                label = { Text("Código") },
                                placeholder = { Text("BIENVENIDO") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                enabled = !couponLoading
                            )
                            Button(
                                onClick = { cartViewModel.applyCoupon() },
                                shape = PillShape,
                                colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                                enabled = !couponLoading && couponCode.isNotBlank(),
                                modifier = Modifier
                                    .height(56.dp)
                                    .align(Alignment.CenterVertically)
                            ) {
                                if (couponLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = JagooGreen,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Aplicar", color = JagooGreen, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (couponError != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = couponError!!,
                                fontFamily = PoppinsFontFamily,
                                fontSize = 12.sp,
                                color = JagooRed,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                            )
                        }
                    }
                    }
                }
            }

            // ── Resumen del pedido ────────────────────────────────────────────
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Resumen del pedido",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = JagooTextPrimary,
                        modifier = Modifier.semantics { heading() }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal", fontSize = 13.sp, color = JagooTextMuted)
                        Text(
                            "$${String.format(Locale.US, "%.2f", subtotal)}",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 13.sp,
                            color = JagooTextPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Envío", fontSize = 13.sp, color = JagooTextMuted)
                        Text(
                            "$${String.format(Locale.US, "%.2f", fee)}",
                            fontFamily = PoppinsFontFamily,
                            fontSize = 13.sp,
                            color = JagooTextPrimary
                        )
                    }

                    if (promoDiscount > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Promoción (-${promoState?.discountPercent}%)", fontSize = 13.sp, color = JagooGreen)
                            Text(
                                "-$${String.format(Locale.US, "%.2f", promoDiscount)}",
                                fontFamily = PoppinsFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = JagooGreen
                            )
                        }
                    }
                    if (couponApplied && couponDiscount > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Descuento ($couponCode)", fontSize = 13.sp, color = JagooGreen)
                            Text(
                                "-$${String.format(Locale.US, "%.2f", couponDiscount)}",
                                fontFamily = PoppinsFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = JagooGreen
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Total",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = JagooTextPrimary
                        )
                        Text(
                            "$${String.format(Locale.US, "%.2f", total)}",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = JagooGreen
                        )
                    }
                }
            }

            // ── Confirmar ─────────────────────────────────────────────────────
            (orderState as? OrderPlacement.Failed)?.let {
                ErrorCard(message = it.error.message)
            }

            if (belowMinimum) {
                ErrorCard(message = "El pedido mínimo de este negocio es $${String.format(Locale.US, "%.2f", minOrder)}. Agrega más productos.")
            }

            val confirmHaptic = LocalHapticFeedback.current
            Button(
                onClick = {
                    if (!canConfirm) return@Button
                    val cleanRef = referenceInput.trim()
                    if (addressKey.isNotBlank() && cleanRef.isNotBlank()) {
                        refPrefs.edit().putString("ref_$addressKey", cleanRef).apply()
                        savedReference = cleanRef
                        editingReference = false
                    }
                    val baseAddr = primaryAddress?.fullAddress ?: ""
                    val fullWithRef = if (cleanRef.isNotBlank()) "$baseAddr · Ref: $cleanRef" else baseAddr
                    cartViewModel.setDeliveryAddress(fullWithRef)
                    confirmHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cartViewModel.placeOrder(paymentMethod, effectiveCashTendered, ageConfirmed)
                },
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = JagooYellow,
                    disabledContainerColor = JagooYellow.copy(alpha = 0.45f)
                ),
                enabled = canConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = 54.dp)
            ) {
                if (loading || uploadingTransferProof) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = JagooGreen, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (uploadingTransferProof) "Enviando comprobante…" else "Creando pedido…",
                        color = JagooGreen,
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = when {
                            primaryAddress == null -> "Configura una dirección primero"
                            referenceMissing -> "Agrega una referencia de tu ubicación"
                            transferProofMissing -> "Adjunta el comprobante para confirmar"
                            else -> "Confirmar pedido · $${String.format(Locale.US, "%.2f", total)}"
                        },
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        color = JagooGreen
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/** Opción seleccionable (radio) con área táctil de al menos 48dp. */
@Composable
private fun ChoiceRow(title: String, subtitle: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = JagooTextPrimary)
            Text(subtitle, fontFamily = PoppinsFontFamily, fontSize = 12.sp, color = JagooTextMuted)
        }
    }
}
