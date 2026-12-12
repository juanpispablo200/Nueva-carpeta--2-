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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.jagoo.app.ui.theme.JagooBorderBlack
import com.jagoo.app.ui.theme.JagooGreenDark
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooHeaderBrush
import com.jagoo.app.ui.theme.JagooInkBlack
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
import com.jagoo.app.ui.theme.HelveticaFontFamily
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
import kotlinx.coroutines.launch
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
    onChangeLocation: () -> Unit = {},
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val transferProofPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            transferUploadError = null
            scope.launch {
                val cachedUri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val jpegBytes = com.jagoo.app.data.ImageCompressor.compressToJpeg(context, uri)
                        val cacheFile = java.io.File(context.cacheDir, "transfer_proof_pending.jpg")
                        cacheFile.writeBytes(jpegBytes)
                        android.net.Uri.fromFile(cacheFile)
                    }.getOrNull()
                }
                if (cachedUri != null) {
                    transferProofUri = cachedUri
                    transferUploadError = null
                } else {
                    transferProofUri = null
                    transferUploadError = "No se pudo leer esa imagen. Selecciona una foto o captura en JPG/PNG."
                }
            }
        }
    }
    val cartItems by cartViewModel.cartItems.collectAsState()
    val distanceKm by cartViewModel.distanceKm.collectAsState()
    val distanceDeliveryFee by cartViewModel.distanceDeliveryFee.collectAsState()
    val storePromos by cartViewModel.storePromos.collectAsState()
    val subtotal  = cartViewModel.getSubtotal()
    val baseFee   = distanceDeliveryFee ?: cartViewModel.deliveryFee

    val couponCode     by cartViewModel.couponCode.collectAsState()
    val couponApplied  by cartViewModel.couponApplied.collectAsState()
    val couponDiscount by cartViewModel.couponDiscount.collectAsState()
    val couponError    by cartViewModel.couponError.collectAsState()
    val couponLoading  by cartViewModel.couponLoading.collectAsState()

    val promoState by cartViewModel.promo.collectAsState()
    val promoDiscount = cartViewModel.promoDiscount()
    val isFreeDelivery = cartViewModel.isFreeDeliveryApplied()
    val promoMissing = cartViewModel.promoMissingAmount()
    val fee       = if (isFreeDelivery) 0.0 else baseFee
    val total = cartViewModel.getTotal()

    val addresses      by productViewModel.addresses.collectAsState()
    val primaryAddress = addresses.find { it.isPrimary }

    // Cargar dirección primaria y calcular envío dinámico por distancia
    LaunchedEffect(primaryAddress, cartViewModel.currentRestaurantId) {
        cartViewModel.recalculateDistanceFee(primaryAddress?.lat, primaryAddress?.lng)
        if (primaryAddress != null) {
            cartViewModel.setDeliveryAddress(primaryAddress.fullAddress)
        } else {
            cartViewModel.setDeliveryAddress("")
        }
    }

    // Método de pago: efectivo o transferencia
    var paymentMethod by rememberSaveable { mutableStateOf("cash") }
    var cashText by rememberSaveable { mutableStateOf("") }
    val checkoutContext = LocalContext.current

    // Referencia obligatoria del lugar: se guarda 1 sola vez por dirección;
    // si el usuario cambia a otra ubicación/dirección, vuelve a pedirla automáticamente.
    val refPrefs = remember {
        checkoutContext.getSharedPreferences("jagoo_address_refs", android.content.Context.MODE_PRIVATE)
    }
    val addressKey = remember(primaryAddress?.fullAddress) {
        primaryAddress?.fullAddress?.trim()?.lowercase()?.replace(Regex("\\s+"), " ") ?: ""
    }
    var savedReference by remember(addressKey, primaryAddress?.reference) {
        val fromAddress = primaryAddress?.reference?.trim().orEmpty()
        val fromPrefs = if (addressKey.isNotBlank()) refPrefs.getString("ref_$addressKey", "") ?: "" else ""
        mutableStateOf(fromAddress.ifBlank { fromPrefs })
    }
    var referenceInput by remember(addressKey) { mutableStateOf(savedReference) }
    var editingReference by remember(addressKey) { mutableStateOf(savedReference.isBlank()) }
    val referenceMissing = primaryAddress != null && referenceInput.trim().length < 4

    val tendered = CashRules.parseAmount(cashText)
    val change = tendered?.let { CashRules.change(total, it) }
    val cashError = paymentMethod == "cash" && cashText.isNotBlank() && change == null

    val orderState     by cartViewModel.orderState.collectAsState()
    val zones          by cartViewModel.zones.collectAsState()
    val selectedZone   by cartViewModel.selectedZone.collectAsState()
    val minOrder       by cartViewModel.minOrder.collectAsState()
    val prescriptionUri by cartViewModel.prescriptionUri.collectAsState()

    val needsPrescription = cartViewModel.cartRequiresPrescription
    val restaurantsList by productViewModel.restaurants.collectAsState()
    val currentBizType = restaurantsList.find { it.id == cartViewModel.currentRestaurantId }?.businessType
    val needsAgeVerification = cartItems.any { it.dish.isAgeRestricted } || currentBizType == "licoreria"
    var ageEligible by remember(needsAgeVerification) { mutableStateOf(!needsAgeVerification) }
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

    LaunchedEffect(zones, selectedZone) {
        if (selectedZone == null && zones.isNotEmpty()) {
            cartViewModel.selectZone(zones.first())
        }
    }

    // Pedido creado (con comprobante ya subido y vinculado atómicamente en placeOrder): ir directo a seguimiento
    LaunchedEffect(orderState) {
        val state = orderState
        if (state is OrderPlacement.Placed) {
            onOrderPlaced(state.order.id, state.order.total, false)
            cartViewModel.resetOrderState()
        }
    }

    // Si el usuario paga en efectivo y deja el campo vacío, se asume pago exacto para no bloquear el botón
    val effectiveCashTendered = if (paymentMethod == "cash") (tendered ?: total) else null
    val transferProofMissing = paymentMethod == "transfer" && transferProofUri == null
    val canConfirm = primaryAddress != null && !referenceMissing && cartItems.isNotEmpty() && !loading && !uploadingTransferProof &&
        !belowMinimum && !zoneMissing &&
        !transferProofMissing &&
        (paymentMethod == "transfer" || !cashError) &&
        (!needsPrescription || prescriptionUri != null) &&
        (!needsAgeVerification || ageEligible)

    val itemCount = cartItems.sumOf { it.quantity }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        // ── Header limpio con alto contraste ──────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBackClick,
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 3.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = JagooInkBlack,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "Confirmar pedido",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = JagooInkBlack,
                modifier = Modifier.semantics { heading() }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Tarjeta oscura (#0F1A14 -> #0D2619) de resumen superior con total en amarillo ──
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(JagooHeaderBrush)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFreeDelivery) {
                                "$itemCount ${if (itemCount == 1) "producto" else "productos"} · Envío GRATIS"
                            } else {
                                "$itemCount ${if (itemCount == 1) "producto" else "productos"} · envío $${String.format(Locale.US, "%.2f", fee)}"
                            },
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Total a pagar",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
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
                            color = JagooInkBlack,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // ── Dirección de entrega (con chips rápidos de referencia) ───────
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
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
                                color = JagooInkBlack,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        Surface(
                            onClick = onChangeLocation,
                            shape = PillShape,
                            color = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = JagooInkBlack,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (primaryAddress != null) "Modificar ubicación" else "Elegir ubicación",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = JagooInkBlack
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (primaryAddress != null) {
                        Text(
                            text = primaryAddress.label,
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = JagooTextPrimary
                        )
                        Text(
                            text = primaryAddress.fullAddress,
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.5.sp,
                            color = JagooTextMuted
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Referencia (obligatoria)",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = JagooTextPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val quickRefs = listOf("Casa azul", "Junto a la tienda", "Portón negro")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            quickRefs.forEach { chipText ->
                                val isChosen = referenceInput.trim().equals(chipText, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isChosen) JagooInkBlack else Color.White,
                                    shadowElevation = if (isChosen) 4.dp else 2.dp,
                                    modifier = Modifier.clickable {
                                        referenceInput = chipText
                                        editingReference = true
                                    }
                                ) {
                                    Text(
                                        text = chipText,
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isChosen) Color.White else JagooInkBlack,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 13.sp,
                                    color = JagooTextMuted
                                )
                            },
                            singleLine = true,
                            isError = referenceMissing,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JagooInkBlack,
                                unfocusedBorderColor = JagooBorderBlack,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (referenceMissing) "Escribe una referencia corta (mín. 4 caracteres)." else "Se guarda para esta dirección.",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 11.sp,
                            color = if (referenceMissing) JagooRed else JagooTextMuted
                        )
                    } else {
                        Text(
                            text = "No tienes una dirección configurada. Ve a Perfil → Mis Direcciones.",
                            fontFamily = HelveticaFontFamily,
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
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp).selectableGroup()) {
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
                                fontFamily = HelveticaFontFamily, fontSize = 12.sp, color = JagooRed
                            )
                        }
                    }
                }
            }

            // ── Método de pago (2 tarjetas lado a lado + transferencia en una sola pantalla) ──
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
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
                            color = JagooInkBlack,
                            modifier = Modifier.semantics { heading() }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val cashSelected = paymentMethod == "cash"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (cashSelected) JagooInkBlack else Color.White,
                            shadowElevation = if (cashSelected) 5.dp else 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 84.dp)
                                .selectable(selected = cashSelected, role = Role.RadioButton) {
                                    paymentMethod = "cash"
                                    transferUploadError = null
                                }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Payments,
                                    contentDescription = null,
                                    tint = if (cashSelected) JagooGreen else JagooInkBlack,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Efectivo",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (cashSelected) Color.White else JagooInkBlack
                                )
                                Text(
                                    text = "Pagas al repartidor",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.5.sp,
                                    color = if (cashSelected) Color.White.copy(alpha = 0.78f) else JagooTextMuted
                                )
                            }
                        }

                        val transferSelected = paymentMethod == "transfer"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (transferSelected) JagooInkBlack else Color.White,
                            shadowElevation = if (transferSelected) 5.dp else 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 84.dp)
                                .selectable(selected = transferSelected, role = Role.RadioButton) {
                                    paymentMethod = "transfer"
                                    cashText = ""
                                }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = if (transferSelected) JagooGreen else JagooInkBlack,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Transferencia",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (transferSelected) Color.White else JagooInkBlack
                                )
                                Text(
                                    text = "Subes el comprobante",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.5.sp,
                                    color = if (transferSelected) Color.White.copy(alpha = 0.78f) else JagooTextMuted
                                )
                            }
                        }
                    }

                    if (paymentMethod == "transfer") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Deposita $${String.format(Locale.US, "%.2f", total)} y sube tu comprobante aquí",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = JagooInkBlack
                            )

                            @Composable
                            fun CopyBankLine(label: String, value: String) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(label, fontFamily = HelveticaFontFamily, fontSize = 11.sp, color = JagooTextMuted)
                                        Text(value, fontFamily = HelveticaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = JagooTextPrimary)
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
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = JagooGreen
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Surface(
                                shape = PillShape,
                                color = if (transferProofUri != null) JagooGreen else Color.White,
                                shadowElevation = 2.dp,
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
                                        tint = if (transferProofUri != null) Color.White else JagooInkBlack,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (transferProofUri != null) "Comprobante listo (cambiar)" else "Subir comprobante de transferencia",
                                        fontFamily = HelveticaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (transferProofUri != null) Color.White else JagooInkBlack
                                    )
                                }
                            }

                            Text(
                                text = if (transferProofUri != null)
                                    "Al confirmar, tu comprobante se enviará al administrador para validación inmediata."
                                else
                                    "Adjunta la captura de tu transferencia para habilitar el botón Confirmar.",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 11.sp,
                                color = if (transferProofUri != null) JagooGreen else JagooTextMuted
                            )

                            if (transferUploadError != null) {
                                Text(
                                    text = transferUploadError!!,
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooRed,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                                )
                            }
                        }
                        }
                    }
                }
            }

            if (needsAgeVerification) {
                com.jagoo.app.ui.components.LiquorAgeVerificationCard(
                    onEligibilityChanged = { eligible -> ageEligible = eligible }
                )
            }

            if (needsPrescription) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            border = BorderStroke(1.2.dp, JagooInkBlack),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (prescriptionUri == null) "Subir foto de la receta" else "Cambiar foto de la receta",
                                fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold, color = JagooInkBlack
                            )
                        }
                        Text(
                            text = if (prescriptionUri == null) "Falta la foto de la receta."
                                   else "Receta seleccionada.",
                            fontFamily = HelveticaFontFamily, fontSize = 12.sp,
                            color = if (prescriptionUri == null) JagooRed else JagooGreenDark,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
            }

            // ── Cupón de descuento (colapsable) ───────────────────────────────
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JagooCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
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
                                tint = JagooInkBlack,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (couponApplied) "Cupón $couponCode (-$${String.format(Locale.US, "%.2f", couponDiscount)})" else "¿Tienes un cupón?",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = JagooInkBlack,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        Icon(
                            imageVector = if (couponExpanded || couponApplied) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = JagooInkBlack,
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
                                tint = JagooGreenDark,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cupón aplicado: $couponCode",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = JagooInkBlack
                                )
                                Text(
                                    text = "Descuento: -$${String.format(Locale.US, "%.2f", couponDiscount)}",
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 12.sp,
                                    color = JagooGreenDark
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
                                colors = ButtonDefaults.buttonColors(containerColor = JagooInkBlack),
                                enabled = !couponLoading && couponCode.isNotBlank(),
                                modifier = Modifier
                                    .height(54.dp)
                                    .align(Alignment.CenterVertically)
                            ) {
                                if (couponLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Aplicar", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (couponError != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = couponError!!,
                                fontFamily = HelveticaFontFamily,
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
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Resumen del pedido",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = JagooInkBlack,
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
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = JagooInkBlack
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = when {
                                    isFreeDelivery -> "Envío (Promoción aplicada)"
                                    distanceKm != null -> "Envío (${String.format(Locale.US, "%.1f", distanceKm)} km)"
                                    else -> "Envío"
                                },
                                fontSize = 13.sp,
                                color = if (isFreeDelivery) JagooGreenDark else JagooTextMuted
                            )
                            Text(
                                text = if (isFreeDelivery) "Envío gratis asumido por el negocio"
                                       else "Mismo valor que recibe tu Rider",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = JagooTextPrimary
                            )
                        }
                        Text(
                            text = if (isFreeDelivery) "GRATIS ($0.00)" else "$${String.format(Locale.US, "%.2f", fee)}",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isFreeDelivery) JagooGreenDark else JagooInkBlack
                        )
                    }

                    if (promoDiscount > 0) {
                        val pctBadge = promoState?.discountPercent?.takeIf { it > 0 }?.let { " (-$it%)" } ?: ""
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Promoción$pctBadge", fontSize = 13.sp, color = JagooGreenDark, fontWeight = FontWeight.SemiBold)
                            Text(
                                "-$${String.format(Locale.US, "%.2f", promoDiscount)}",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = JagooGreenDark
                            )
                        }
                    }
                    if (promoMissing != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Agrega $${String.format(Locale.US, "%.2f", promoMissing.second)} más para activar ${promoMissing.first}",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = JagooGreenDark
                        )
                    }
                    if (couponApplied && couponDiscount > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Descuento ($couponCode)", fontSize = 13.sp, color = JagooGreenDark)
                            Text(
                                "-$${String.format(Locale.US, "%.2f", couponDiscount)}",
                                fontFamily = HelveticaFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = JagooGreenDark
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = JagooBorderBlack.copy(alpha = 0.25f))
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
                            color = JagooInkBlack
                        )
                        Text(
                            "$${String.format(Locale.US, "%.2f", total)}",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = JagooInkBlack
                        )
                    }
                }
            }

            // ── Confirmar ─────────────────────────────────────────────────────
            (orderState as? OrderPlacement.Failed)?.let {
                val diag = it.error.detail?.take(120)?.takeIf { d -> d.isNotBlank() }
                ErrorCard(
                    message = if (diag != null) "${it.error.message}\n(${it.error.code}: $diag)"
                              else "${it.error.message} (${it.error.code})"
                )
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
                    cartViewModel.placeOrder(
                        paymentMethod = paymentMethod,
                        cashTendered = effectiveCashTendered,
                        ageConfirmed = true,
                        transferProofUri = if (paymentMethod == "transfer") transferProofUri else null,
                        deliveryLat = primaryAddress?.lat,
                        deliveryLng = primaryAddress?.lng,
                        deliveryReference = cleanRef.ifBlank { primaryAddress?.reference }
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JagooYellow,
                    contentColor = JagooInkBlack,
                    disabledContainerColor = JagooYellow.copy(alpha = 0.45f),
                    disabledContentColor = JagooInkBlack.copy(alpha = 0.5f)
                ),
                enabled = canConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = 54.dp)
            ) {
                if (loading || uploadingTransferProof) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = JagooInkBlack, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (uploadingTransferProof) "Enviando comprobante…" else "Creando pedido…",
                        color = JagooInkBlack,
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = when {
                            primaryAddress == null -> "Configura una dirección primero"
                            referenceMissing -> "Agrega una referencia de tu ubicación"
                            zoneMissing -> "Elige tu zona de entrega"
                            belowMinimum -> "Pedido mínimo $${String.format(Locale.US, "%.2f", minOrder)}"
                            needsPrescription && prescriptionUri == null -> "Adjunta la receta médica"
                            needsAgeVerification && !ageEligible -> "Completa verificación de edad (+18)"
                            transferProofMissing -> "Adjunta el comprobante para confirmar"
                            else -> "Confirmar pedido · $${String.format(Locale.US, "%.2f", total)}"
                        },
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        color = JagooInkBlack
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
            Text(title, fontFamily = HelveticaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = JagooTextPrimary)
            Text(subtitle, fontFamily = HelveticaFontFamily, fontSize = 12.sp, color = JagooTextMuted)
        }
    }
}
