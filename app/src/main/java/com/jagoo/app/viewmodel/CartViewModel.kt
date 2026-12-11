package com.jagoo.app.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import com.jagoo.app.BuildConfig
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jagoo.app.data.ActiveOrder
import com.jagoo.app.data.AgeRules
import com.jagoo.app.data.ImageCompressor
import com.jagoo.app.data.OrderError
import com.jagoo.app.data.OrderErrors
import com.jagoo.app.data.remote.DeliveryZoneDto
import com.jagoo.app.data.remote.buildTimeline
import com.jagoo.app.data.remote.parseIsoMillis
import com.jagoo.app.data.CartItem
import com.jagoo.app.data.Dish
import com.jagoo.app.data.OrderStatusStep
import com.jagoo.app.data.OrderTimelineItem
import com.jagoo.app.data.RestaurantData
import com.jagoo.app.data.SelectedOption
import com.jagoo.app.data.remote.SupabaseClient
import com.jagoo.app.data.repository.LocalJagooRepository
import com.jagoo.app.data.repository.SupabaseJagooRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.util.UUID

data class CartConflict(
    val newDish: Dish,
    val newRestaurantName: String,
    val currentRestaurantName: String,
    val selectedOptions: List<SelectedOption> = emptyList(),
    val specialInstructions: String = "",
    val quantity: Int = 1
)

/** Respuesta de la RPC validate_coupon */
@Serializable
data class CouponValidation(
    val id:        String  = "",
    val code:      String  = "",
    val type:      String  = "fixed",
    val value:     Double  = 0.0,
    @SerialName("min_order") val minOrder: Double = 0.0,
    val discount:  Double  = 0.0
)

class CartViewModel(application: Application) : AndroidViewModel(application) {

    private val localRepo    = LocalJagooRepository(application)
    private val supabaseRepo = SupabaseJagooRepository(localRepo)

    // ── Carrito ───────────────────────────────────────────────────────────────
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _couponCode    = MutableStateFlow("")
    val couponCode: StateFlow<String> = _couponCode.asStateFlow()

    private val _couponApplied = MutableStateFlow(false)
    val couponApplied: StateFlow<Boolean> = _couponApplied.asStateFlow()

    private val _couponDiscount = MutableStateFlow(0.0)
    val couponDiscount: StateFlow<Double> = _couponDiscount.asStateFlow()

    private val _couponError = MutableStateFlow<String?>(null)
    val couponError: StateFlow<String?> = _couponError.asStateFlow()

    private val _couponLoading = MutableStateFlow(false)
    val couponLoading: StateFlow<Boolean> = _couponLoading.asStateFlow()

    // Guardamos la validación para usarla al confirmar
    private var validatedCoupon: CouponValidation? = null

    private val _cartConflict  = MutableStateFlow<CartConflict?>(null)
    val cartConflict: StateFlow<CartConflict?> = _cartConflict.asStateFlow()

    // ── Pedido activo ─────────────────────────────────────────────────────────
    private val _activeOrder = MutableStateFlow<ActiveOrder?>(null)
    val activeOrder: StateFlow<ActiveOrder?> = _activeOrder.asStateFlow()

    private val _ratedOrderIds = MutableStateFlow<Set<String>>(emptySet())
    val ratedOrderIdsFlow: StateFlow<Set<String>> = _ratedOrderIds.asStateFlow()

    private val acknowledgedCancelledIds = mutableSetOf<String>()

    /** Pedido recién entregado pendiente de abrir RatingScreen (funciona para efectivo y transferencia). */
    private val _pendingRatingOrder = MutableStateFlow<ActiveOrder?>(null)
    val pendingRatingOrder: StateFlow<ActiveOrder?> = _pendingRatingOrder.asStateFlow()

    /** Pedido recién cancelado por el restaurante pendiente de mostrar ventana emergente. */
    private val _cancelledOrderAlert = MutableStateFlow<ActiveOrder?>(null)
    val cancelledOrderAlert: StateFlow<ActiveOrder?> = _cancelledOrderAlert.asStateFlow()

    fun markOrderRated(orderId: String) {
        if (orderId.isBlank()) return
        val updated = _ratedOrderIds.value + orderId
        _ratedOrderIds.value = updated
        cartPrefs.edit().putStringSet("rated_order_ids_v1", updated).apply()
        if (cartPrefs.getString("tracked_order_id", null) == orderId) {
            cartPrefs.edit().remove("tracked_order_id").apply()
        }
        if (_pendingRatingOrder.value?.id == orderId) {
            _pendingRatingOrder.value = null
        }
    }

    fun isOrderRated(orderId: String): Boolean = orderId in _ratedOrderIds.value

    fun consumePendingRatingOrder() {
        _pendingRatingOrder.value = null
    }

    fun onOrderCancelledDetected(order: ActiveOrder) {
        if (order.id.isBlank() || order.id in acknowledgedCancelledIds) return
        _cancelledOrderAlert.value = order
    }

    fun dismissCancelledOrderAlert(orderId: String) {
        if (orderId.isNotBlank()) {
            acknowledgedCancelledIds.add(orderId)
            cartPrefs.edit().putStringSet("ack_cancelled_ids_v1", acknowledgedCancelledIds.toSet()).apply()
            if (cartPrefs.getString("tracked_order_id", null) == orderId) {
                cartPrefs.edit().remove("tracked_order_id").apply()
            }
        }
        _cancelledOrderAlert.value = null
        if (_activeOrder.value?.id == orderId || _activeOrder.value?.rawStatus in setOf("cancelled", "rejected")) {
            _activeOrder.value = null
        }
        refreshOrderHistory()
    }

    fun clearActiveOrder() {
        val currentId = _activeOrder.value?.id
        if (currentId != null && cartPrefs.getString("tracked_order_id", null) == currentId) {
            cartPrefs.edit().remove("tracked_order_id").apply()
        }
        _activeOrder.value = null
    }

    /** Sincroniza los IDs de pedidos ya calificados desde Supabase para el botón Calificar en Historial. */
    fun loadRatedOrderIds() {
        viewModelScope.launch {
            try {
                val uid = SupabaseClient.client.auth.currentUserOrNull()?.id ?: return@launch
                val rows = withTimeout(10_000L) {
                    SupabaseClient.client.from("ratings")
                        .select { filter { eq("customer_id", uid) } }
                        .decodeList<RatedOrderIdRow>()
                }
                val merged = _ratedOrderIds.value + rows.map { it.orderId }.filter { it.isNotBlank() }
                _ratedOrderIds.value = merged
                cartPrefs.edit().putStringSet("rated_order_ids_v1", merged).apply()
            } catch (_: Exception) {}
        }
    }

    /** Resuelve el nombre del repartidor (incluso si ya fue entregado) antes de abrir RatingScreen. */
    fun resolveOrderForRating(
        order: ActiveOrder,
        onReady: (orderId: String, restaurantName: String, courierName: String?) -> Unit
    ) {
        viewModelScope.launch {
            var courierName = order.courier?.name?.takeIf { it.isNotBlank() }
            if (courierName == null) {
                courierName = fetchCourierNameForOrder(order.id)
            }
            onReady(order.id, order.restaurantName, courierName)
        }
    }

    private suspend fun fetchCourierNameForOrder(orderId: String): String? {
        return try {
            val supabase = SupabaseClient.client
            val rows = withTimeout(8_000L) {
                supabase.postgrest.rpc("get_order_contact", buildJsonObject {
                    put("p_order_id", orderId)
                }).decodeList<CartOrderContactDto>()
            }
            val fromRpc = rows.firstOrNull()?.courierName?.takeIf { it.isNotBlank() }
            if (fromRpc != null) return fromRpc
            val orderRow = withTimeout(8_000L) {
                supabase.from("orders")
                    .select { filter { eq("id", orderId) } }
                    .decodeSingleOrNull<com.jagoo.app.data.remote.OrderDto>()
            }
            if (!orderRow?.courierId.isNullOrBlank()) "Repartidor Jagoo" else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Vigila globalmente el pedido en curso (efectivo o transferencia) aunque el usuario
     * navegue por otras pestañas o salga a la app bancaria:
     * - Si pasa a delivered sin calificar -> dispara RatingScreen con negocio y repartidor.
     * - Si pasa a cancelled -> dispara ventana emergente de pedido cancelado.
     */
    fun checkTrackedOrderNow() {
        val targetId = _activeOrder.value?.id ?: cartPrefs.getString("tracked_order_id", null) ?: return
        if (targetId.isBlank()) return
        viewModelScope.launch {
            try {
                val supabase = SupabaseClient.client
                if (supabase.auth.currentUserOrNull() == null) return@launch
                val row = withTimeout(10_000L) {
                    supabase.from("orders")
                        .select { filter { eq("id", targetId) } }
                        .decodeSingleOrNull<com.jagoo.app.data.remote.OrderDto>()
                } ?: return@launch

                when (row.status.lowercase()) {
                    "delivered" -> {
                        if (isOrderRated(targetId)) {
                            clearActiveOrder()
                            return@launch
                        }
                        val alreadyRatedInDb = try {
                            val r = withTimeout(8_000L) {
                                supabase.postgrest.rpc("get_order_rating", buildJsonObject {
                                    put("p_order_id", targetId)
                                }).decodeList<ExistingRatingCheckRow>()
                            }
                            r.isNotEmpty()
                        } catch (_: Exception) { false }

                        if (alreadyRatedInDb) {
                            markOrderRated(targetId)
                            clearActiveOrder()
                        } else if (_pendingRatingOrder.value?.id != targetId) {
                            val courierName = fetchCourierNameForOrder(targetId)
                                ?: if (!row.courierId.isNullOrBlank()) "Repartidor Jagoo" else null
                            val base = _activeOrder.value?.takeIf { it.id == targetId } ?: toActiveFromDto(row)
                            val updated = base.copy(
                                statusStep = OrderStatusStep.DELIVERED,
                                timelineItems = buildTimeline("delivered"),
                                rawStatus = "delivered",
                                paymentStatus = row.paymentStatus ?: base.paymentStatus,
                                courier = courierName?.let {
                                    base.courier?.copy(name = it) ?: com.jagoo.app.data.CourierInfo(name = it, vehicle = "", plate = "")
                                } ?: base.courier
                            )
                            _activeOrder.value = updated
                            _pendingRatingOrder.value = updated
                            refreshOrderHistory()
                        }
                    }
                    "cancelled", "rejected" -> {
                        if (targetId !in acknowledgedCancelledIds && _cancelledOrderAlert.value?.id != targetId) {
                            val base = _activeOrder.value?.takeIf { it.id == targetId } ?: toActiveFromDto(row)
                            val cancelledOrder = base.copy(
                                rawStatus = "cancelled",
                                cancelReason = row.cancelReason ?: base.cancelReason
                            )
                            _cancelledOrderAlert.value = cancelledOrder
                            refreshOrderHistory()
                        } else if (targetId in acknowledgedCancelledIds) {
                            clearActiveOrder()
                        }
                    }
                    else -> {
                        val current = _activeOrder.value
                        if (current == null || current.id == targetId) {
                            val updated = toActiveFromDto(row)
                            _activeOrder.value = if (current != null && current.id == targetId) {
                                updated.copy(
                                    items = current.items.ifEmpty { updated.items },
                                    courier = current.courier ?: updated.courier
                                )
                            } else {
                                updated
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }

    private fun toActiveFromDto(row: com.jagoo.app.data.remote.OrderDto): ActiveOrder {
        val step = when (row.status.lowercase()) {
            "pending", "accepted" -> OrderStatusStep.CONFIRMED
            "preparing"           -> OrderStatusStep.PREPARING
            "ready"               -> OrderStatusStep.READY
            "picked_up",
            "on_the_way"          -> OrderStatusStep.IN_TRANSIT
            "delivered"           -> OrderStatusStep.DELIVERED
            else                  -> OrderStatusStep.CONFIRMED
        }
        return ActiveOrder(
            id = row.id,
            restaurantId = row.restaurantId,
            restaurantName = row.restaurantName,
            restaurantLogoUrl = row.restaurantLogoUrl,
            items = emptyList(),
            subtotal = row.subtotal,
            deliveryFee = row.deliveryFee,
            total = row.total,
            estimatedMinutes = 25,
            statusStep = step,
            timelineItems = buildTimeline(row.status),
            courier = row.courierName?.takeIf { it.isNotBlank() }?.let {
                com.jagoo.app.data.CourierInfo(it, row.courierVehicle.orEmpty(), row.courierPlate.orEmpty())
            },
            rawStatus = row.status,
            paymentMethod = row.paymentMethod ?: "cash",
            paymentStatus = row.paymentStatus ?: "pending",
            changeDue = row.changeDue,
            transferDeadlineMillis = parseIsoMillis(row.transferDeadline),
            cancelReason = row.cancelReason,
            ageCheckRequired = row.ageCheckRequired,
            prescriptionRequired = row.prescriptionRequired,
            prescriptionStatus = row.prescriptionStatus ?: "none"
        )
    }

    // ── Historial de pedidos ──────────────────────────────────────────────────
    private val _orderHistory = MutableStateFlow<List<ActiveOrder>>(emptyList())
    val orderHistory: StateFlow<List<ActiveOrder>> = _orderHistory.asStateFlow()

    // ── Dirección de entrega seleccionada ─────────────────────────────────────
    // Empieza vacía; el CheckoutScreen la puebla desde la dirección primaria
    private val _deliveryAddress = MutableStateFlow("")
    val deliveryAddress: StateFlow<String> = _deliveryAddress.asStateFlow()

    fun setDeliveryAddress(address: String) { _deliveryAddress.value = address }

    private val cartPrefs = application.getSharedPreferences("jagoo_cart_prefs", Context.MODE_PRIVATE)

    init {
        _ratedOrderIds.value = cartPrefs.getStringSet("rated_order_ids_v1", emptySet()).orEmpty()
        acknowledgedCancelledIds.addAll(cartPrefs.getStringSet("ack_cancelled_ids_v1", emptySet()).orEmpty())
        // Restaurar carrito guardado en disco para que nunca se pierdan los productos agregados
        _cartItems.value = loadPersistedCart()
        // Cargar historial al iniciar (desde local como fallback inicial)
        val localHistory = localRepo.getOrderHistory()
        _orderHistory.value = localHistory
        // Restaurar pedido activo en curso si existía antes de cerrar/cambiar de app
        localHistory.firstOrNull {
            it.rawStatus !in setOf("delivered", "cancelled", "rejected")
        }?.let { _activeOrder.value = it }
    }

    private fun persistCart(items: List<CartItem>) {
        try {
            val arr = org.json.JSONArray()
            items.forEach { ci ->
                val obj = org.json.JSONObject().apply {
                    put("dishId", ci.dish.id)
                    put("restaurantId", ci.restaurantId)
                    put("restaurantName", ci.restaurantName)
                    put("menuSection", ci.dish.menuSection)
                    put("name", ci.dish.name)
                    put("description", ci.dish.description)
                    put("price", ci.dish.price)
                    put("imageUrl", ci.dish.imageUrl)
                    put("isAgeRestricted", ci.dish.isAgeRestricted)
                    put("requiresPrescription", ci.dish.requiresPrescription)
                    put("quantity", ci.quantity)
                    put("specialInstructions", ci.specialInstructions)
                    val optsArr = org.json.JSONArray()
                    ci.selectedOptions.forEach { opt ->
                        optsArr.put(org.json.JSONObject().apply {
                            put("optionGroupId", opt.optionGroupId)
                            put("optionGroupTitle", opt.optionGroupTitle)
                            put("optionId", opt.optionId)
                            put("optionName", opt.optionName)
                            put("optionPrice", opt.optionPrice)
                        })
                    }
                    put("selectedOptions", optsArr)
                }
                arr.put(obj)
            }
            cartPrefs.edit().putString("cart_items_v1", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun loadPersistedCart(): List<CartItem> {
        return try {
            val raw = cartPrefs.getString("cart_items_v1", null) ?: return emptyList()
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val dish = Dish(
                    id = o.optString("dishId"),
                    restaurantId = o.optString("restaurantId"),
                    restaurantName = o.optString("restaurantName"),
                    menuSection = o.optString("menuSection"),
                    name = o.optString("name"),
                    description = o.optString("description"),
                    price = o.optDouble("price", 0.0),
                    imageUrl = o.optString("imageUrl"),
                    isAgeRestricted = o.optBoolean("isAgeRestricted", false),
                    requiresPrescription = o.optBoolean("requiresPrescription", false)
                )
                val qty = o.optInt("quantity", 1).coerceAtLeast(1)
                val optsJson = o.optJSONArray("selectedOptions")
                val restoredOptions = if (optsJson != null) {
                    (0 until optsJson.length()).mapNotNull { j ->
                        val jo = optsJson.optJSONObject(j) ?: return@mapNotNull null
                        com.jagoo.app.data.SelectedOption(
                            optionGroupId = jo.optString("optionGroupId"),
                            optionGroupTitle = jo.optString("optionGroupTitle"),
                            optionId = jo.optString("optionId"),
                            optionName = jo.optString("optionName"),
                            optionPrice = jo.optDouble("optionPrice", 0.0)
                        )
                    }
                } else {
                    emptyList()
                }
                if (dish.id.isBlank()) null else CartItem(
                    dish = dish,
                    restaurantId = dish.restaurantId,
                    restaurantName = dish.restaurantName,
                    quantity = qty,
                    selectedOptions = restoredOptions,
                    specialInstructions = o.optString("specialInstructions")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Recupera desde Supabase el último pedido activo en curso para que nunca se pierda
     * al salir a otra aplicación o reiniciar Jagoo.
     */
    fun restoreActiveOrderIfNeeded() {
        loadRatedOrderIds()
        viewModelScope.launch {
            try {
                val remote = supabaseRepo.getOrderHistorySuspend()
                if (remote.isNotEmpty()) {
                    _orderHistory.value = remote
                    val latestActive = remote.firstOrNull {
                        it.rawStatus !in setOf("delivered", "cancelled", "rejected")
                    }
                    if (latestActive != null) {
                        _activeOrder.value = latestActive
                        cartPrefs.edit().putString("tracked_order_id", latestActive.id).apply()
                    } else {
                        // Revisar si el último pedido seguido pasó a delivered o cancelled mientras el usuario estaba fuera
                        checkTrackedOrderNow()
                        if (_activeOrder.value?.rawStatus in setOf("delivered", "cancelled", "rejected") &&
                            _pendingRatingOrder.value == null && _cancelledOrderAlert.value == null
                        ) {
                            _activeOrder.value = null
                        }
                    }
                }
            } catch (_: Exception) {
                // Conserva el pedido activo local si no hay red
            }
        }
    }

    // ── Propiedades derivadas ─────────────────────────────────────────────────
    val currentRestaurantId: String?
        get() = _cartItems.value.firstOrNull()?.restaurantId

    val currentRestaurantName: String?
        get() = _cartItems.value.firstOrNull()?.restaurantName

    /**
     * Costo de envío estimado: el de la zona elegida; si no hay zonas
     * configuradas, la tarifa por defecto de ajustes. El total definitivo lo
     * calcula el servidor al crear el pedido.
     */
    val deliveryFee: Double
        get() = _distanceDeliveryFee.value ?: _selectedZone.value?.fee ?: _defaultFee.value

    // ── Tarifa dinámica por distancia (mismo valor para Cliente y Rider) ──────
    private val _distanceKm = MutableStateFlow<Double?>(null)
    val distanceKm: StateFlow<Double?> = _distanceKm.asStateFlow()

    private val _distanceDeliveryFee = MutableStateFlow<Double?>(null)
    val distanceDeliveryFee: StateFlow<Double?> = _distanceDeliveryFee.asStateFlow()

    fun recalculateDistanceFee(lat: Double?, lng: Double?) {
        val restId = currentRestaurantId
        if (restId == null || lat == null || lng == null) {
            _distanceKm.value = null
            _distanceDeliveryFee.value = null
            return
        }
        viewModelScope.launch {
            try {
                val res = withTimeout(10_000L) {
                    SupabaseClient.client.postgrest.rpc(
                        "calculate_distance_delivery_fee",
                        buildJsonObject {
                            put("p_restaurant_id", restId)
                            put("p_delivery_lat", lat)
                            put("p_delivery_lng", lng)
                        }
                    ).decodeAs<kotlinx.serialization.json.JsonObject>()
                }
                val km = res["distance_km"]?.toString()?.toDoubleOrNull()
                val fee = res["delivery_fee"]?.toString()?.toDoubleOrNull()
                _distanceKm.value = km
                if (fee != null && fee > 0.0) {
                    _distanceDeliveryFee.value = fee
                }
            } catch (_: Exception) {
                // Mantiene el costo por zona/defecto si falla la red
            }
        }
    }

    // ── Zonas de envío y pedido mínimo (configurados por el admin) ────────────
    private val _zones = MutableStateFlow<List<DeliveryZoneDto>>(emptyList())
    val zones: StateFlow<List<DeliveryZoneDto>> = _zones.asStateFlow()

    private val _selectedZone = MutableStateFlow<DeliveryZoneDto?>(null)
    val selectedZone: StateFlow<DeliveryZoneDto?> = _selectedZone.asStateFlow()

    private val _defaultFee = MutableStateFlow(0.0)

    private val _minOrder = MutableStateFlow(0.0)
    val minOrder: StateFlow<Double> = _minOrder.asStateFlow()

    private val _configLoading = MutableStateFlow(false)
    val configLoading: StateFlow<Boolean> = _configLoading.asStateFlow()

    fun selectZone(zone: DeliveryZoneDto) { _selectedZone.value = zone }

    /** Carga zonas, tarifa por defecto y pedido mínimo al entrar al checkout. */
    fun loadCheckoutConfig() {
        refreshPromo()
        viewModelScope.launch {
            _configLoading.value = true
            val supabase = SupabaseClient.client
            val restId = currentRestaurantId

            // Cada paso es independiente: si uno falla (p. ej. la tabla de zonas aún no
            // existe en el servidor), los demás se cargan igual y el envío nunca queda en $0 por error.

            // 1) Zonas de envío configuradas por el admin
            try {
                val zones = withTimeout(12_000L) {
                    supabase.from("delivery_zones")
                        .select { filter { eq("is_active", true) } }
                        .decodeList<DeliveryZoneDto>()
                        .sortedBy { it.sortOrder }
                }
                _zones.value = zones
                if (_selectedZone.value == null || zones.none { it.id == _selectedZone.value?.id }) {
                    _selectedZone.value = zones.singleOrNull()
                }
            } catch (e: Exception) {
                _zones.value = emptyList()
                _selectedZone.value = null
                if (BuildConfig.DEBUG) Log.w("Checkout", "delivery_zones no disponible: ${e.message?.take(160)}")
            }

            // 2) Tarifa propia del negocio y pedido mínimo (el servidor usa la misma tarifa si no hay zonas)
            if (restId != null) {
                try {
                    val row = withTimeout(12_000L) {
                        supabase.from("restaurants")
                            .select { filter { eq("id", restId) } }
                            .decodeSingle<RestaurantFeeRow>()
                    }
                    _defaultFee.value = row.deliveryFee
                    _minOrder.value = row.minOrder
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) Log.w("Checkout", "tarifa del negocio no disponible: ${e.message?.take(160)}")
                }

                // 3) Pedido mínimo efectivo (el del tipo de negocio manda sobre el del negocio)
                try {
                    _minOrder.value = withTimeout(12_000L) {
                        supabase.postgrest.rpc("get_effective_min_order", buildJsonObject {
                            put("p_restaurant_id", restId)
                        }).decodeAs<Double>()
                    }
                } catch (_: Exception) { /* se conserva el mínimo del negocio */ }
            }
            _configLoading.value = false
        }
    }

    fun getSubtotal() = _cartItems.value.sumOf { it.totalPrice }

    // ── Promociones vigentes de los negocios en el carrito (porcentaje o envío gratis) ──
    private val _promo = MutableStateFlow<com.jagoo.app.data.remote.RestaurantPromoDto?>(null)
    val promo: StateFlow<com.jagoo.app.data.remote.RestaurantPromoDto?> = _promo.asStateFlow()

    private val _storePromos = MutableStateFlow<Map<String, com.jagoo.app.data.remote.RestaurantPromoDto>>(emptyMap())
    val storePromos: StateFlow<Map<String, com.jagoo.app.data.remote.RestaurantPromoDto>> = _storePromos.asStateFlow()

    /** Mismo cálculo que create_order: porcentaje sobre el subtotal de cada negocio si cumple min_order. */
    fun promoDiscount(): Double {
        val items = _cartItems.value
        if (items.isEmpty()) return 0.0
        val promos = _storePromos.value
        var totalDiscount = 0.0
        val byStore = items.groupBy { it.restaurantId }
        for ((storeId, storeItems) in byStore) {
            val p = promos[storeId] ?: if (storeId == currentRestaurantId) _promo.value else null
            if (p != null && p.promoType != "free_delivery" && p.discountPercent > 0) {
                val storeSub = storeItems.sumOf { it.totalPrice }
                if (storeSub + 0.0001 >= p.minOrder) {
                    totalDiscount += Math.round(storeSub * p.discountPercent) / 100.0
                }
            }
        }
        return totalDiscount
    }

    /** True cuando el negocio principal del carrito tiene promoción vigente de Envío gratis y cumple min_order. */
    fun isFreeDeliveryApplied(): Boolean {
        val restId = currentRestaurantId ?: return false
        val p = _storePromos.value[restId] ?: _promo.value ?: return false
        if (p.promoType != "free_delivery") return false
        val storeSub = _cartItems.value.filter { it.restaurantId == restId }.sumOf { it.totalPrice }
        return storeSub + 0.0001 >= p.minOrder
    }

    /** Tarifa de envío que paga el cliente (0.0 si aplica Envío gratis). */
    fun effectiveDeliveryFee(): Double = if (isFreeDeliveryApplied()) 0.0 else deliveryFee

    /** Si hay promoción con monto mínimo y aún falta agregar dinero, devuelve (títuloPromo, faltante). */
    fun promoMissingAmount(): Pair<String, Double>? {
        val restId = currentRestaurantId ?: return null
        val p = _storePromos.value[restId] ?: _promo.value ?: return null
        if (p.minOrder <= 0.0) return null
        val storeSub = _cartItems.value.filter { it.restaurantId == restId }.sumOf { it.totalPrice }
        val diff = p.minOrder - storeSub
        if (diff <= 0.01) return null
        val label = if (p.promoType == "free_delivery") "Envío gratis" else "${p.discountPercent}% OFF"
        return label to diff
    }

    /** Consulta la promoción vigente de todos los negocios en el carrito. */
    fun refreshPromo() {
        val storeIds = _cartItems.value.map { it.restaurantId }.distinct()
        if (storeIds.isEmpty()) {
            _promo.value = null
            _storePromos.value = emptyMap()
            return
        }
        viewModelScope.launch {
            val resolved = mutableMapOf<String, com.jagoo.app.data.remote.RestaurantPromoDto>()
            for (storeId in storeIds) {
                val found = try {
                    withTimeout(10_000L) {
                        try {
                            SupabaseClient.client.postgrest
                                .rpc("get_restaurant_promo_v2", buildJsonObject { put("p_restaurant_id", storeId) })
                                .decodeList<com.jagoo.app.data.remote.RestaurantPromoDto>()
                                .firstOrNull()
                        } catch (_: Exception) {
                            SupabaseClient.client.postgrest
                                .rpc("get_restaurant_promo", buildJsonObject { put("p_restaurant_id", storeId) })
                                .decodeList<com.jagoo.app.data.remote.RestaurantPromoDto>()
                                .firstOrNull()
                        }
                    }
                } catch (_: Exception) { null }
                if (found != null) resolved[storeId] = found
            }
            _storePromos.value = resolved
            _promo.value = currentRestaurantId?.let { resolved[it] }
        }
    }

    // ── Pedido alternativo por WhatsApp ───────────────────────────────────────
    /**
     * Pide al servidor el número del negocio (null para licorerías, farmacias o si no tiene
     * un móvil válido) y devuelve el enlace wa.me con el carrito prellenado.
     */
    fun requestWhatsAppUrl(address: String?, onResult: (url: String?) -> Unit) {
        val restId = currentRestaurantId
        val name = currentRestaurantName
        val items = _cartItems.value
        if (restId == null || name == null || items.isEmpty()) { onResult(null); return }
        viewModelScope.launch {
            val url = try {
                val phone = withTimeout(10_000L) {
                    SupabaseClient.client.postgrest
                        .rpc("get_restaurant_whatsapp", buildJsonObject { put("p_restaurant_id", restId) })
                        .data.trim().removeSurrounding("\"").takeIf { it.isNotBlank() && it != "null" }
                }
                phone?.let {
                    com.jagoo.app.data.WhatsAppOrder.buildUrl(
                        it,
                        com.jagoo.app.data.WhatsAppOrder.buildMessage(name, items, _promo.value?.discountPercent ?: 0, address)
                    )
                }
            } catch (_: Exception) { null }
            onResult(url)
        }
    }

    fun getTotal(): Double {
        val discount = _couponDiscount.value
        return (getSubtotal() - promoDiscount() + effectiveDeliveryFee() - discount).coerceAtLeast(0.0)
    }

    fun getItemQuantity(dishId: String) =
        _cartItems.value.filter { it.dish.id == dishId }.sumOf { it.quantity }

    // ── Carrito: agregar, quitar, vaciar ──────────────────────────────────────
    // ── Edad (licorería) ──────────────────────────────────────────────────────
    private val _ageStatus = MutableStateFlow(AgeStatus.UNKNOWN)
    val ageStatus: StateFlow<AgeStatus> = _ageStatus.asStateFlow()

    private val _ageGate = MutableStateFlow<AgeGateRequest?>(null)
    val ageGate: StateFlow<AgeGateRequest?> = _ageGate.asStateFlow()

    private val _ageSaving = MutableStateFlow(false)
    val ageSaving: StateFlow<Boolean> = _ageSaving.asStateFlow()

    private val _ageError = MutableStateFlow<String?>(null)
    val ageError: StateFlow<String?> = _ageError.asStateFlow()

    /** Agrega al carrito. Un solo negocio por pedido; los productos +18 piden la fecha de nacimiento. */
    fun addToCart(
        dish: Dish,
        selectedOptions: List<SelectedOption> = emptyList(),
        specialInstructions: String = "",
        quantity: Int = 1
    ) {
        if (dish.isAgeRestricted && _ageStatus.value != AgeStatus.ADULT) {
            requestAgeGate(AgeGateRequest(dish, selectedOptions, specialInstructions, quantity))
            return
        }
        addAfterAgeCheck(dish, selectedOptions, specialInstructions, quantity)
    }

    private fun addAfterAgeCheck(
        dish: Dish,
        selectedOptions: List<SelectedOption>,
        specialInstructions: String,
        quantity: Int = 1
    ) {
        // Permite agregar productos de varios negocios sin vaciar el carrito;
        // al confirmar el pedido se crea un pedido por cada negocio automáticamente.
        addDishDirectly(dish, selectedOptions, specialInstructions, quantity)
    }

    private fun requestAgeGate(request: AgeGateRequest) {
        viewModelScope.launch {
            if (_ageStatus.value == AgeStatus.UNKNOWN) loadAgeStatus()
            when (_ageStatus.value) {
                AgeStatus.ADULT -> addAfterAgeCheck(request.dish, request.selectedOptions, request.specialInstructions, request.quantity)
                AgeStatus.MINOR -> _ageGate.value = request.copy(minor = true)
                else            -> _ageGate.value = request
            }
        }
    }

    private suspend fun loadAgeStatus() {
        try {
            val uid = SupabaseClient.client.auth.currentUserOrNull()?.id ?: return
            val row = withTimeout(10_000L) {
                SupabaseClient.client.from("profiles")
                    .select { filter { eq("id", uid) } }
                    .decodeSingle<BirthDateRow>()
            }
            val birth = row.birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            _ageStatus.value = when {
                birth == null              -> AgeStatus.MISSING
                AgeRules.isAdult(birth)    -> AgeStatus.ADULT
                else                       -> AgeStatus.MINOR
            }
        } catch (_: Exception) {
            _ageStatus.value = AgeStatus.MISSING
        }
    }

    /** Guarda la fecha de nacimiento UNA vez (el servidor no deja cambiarla después). */
    fun submitBirthDate(day: String, month: String, year: String) {
        val request = _ageGate.value ?: return
        val birth = AgeRules.parseBirthDate(day, month, year)
        if (birth == null) {
            _ageError.value = "Escribe una fecha real: día, mes y año de nacimiento."
            return
        }
        viewModelScope.launch {
            _ageSaving.value = true
            _ageError.value = null
            try {
                val adult = withTimeout(12_000L) {
                    SupabaseClient.client.postgrest
                        .rpc("set_birth_date", buildJsonObject { put("p_birth", birth.toString()) })
                        .decodeAs<Boolean>()
                }
                _ageStatus.value = if (adult) AgeStatus.ADULT else AgeStatus.MINOR
                if (adult) {
                    _ageGate.value = null
                    addAfterAgeCheck(request.dish, request.selectedOptions, request.specialInstructions, request.quantity)
                } else {
                    _ageGate.value = request.copy(minor = true)
                }
            } catch (e: Exception) {
                _ageError.value = "No se pudo guardar la fecha. Revisa tu conexión e intenta de nuevo."
            } finally {
                _ageSaving.value = false
            }
        }
    }

    fun dismissAgeGate() {
        _ageGate.value = null
        _ageError.value = null
    }

    fun confirmClearCartAndAddPending() {
        val conflict = _cartConflict.value ?: return
        _cartItems.value = emptyList()
        addDishDirectly(conflict.newDish, conflict.selectedOptions, conflict.specialInstructions, conflict.quantity)
        _cartConflict.value = null
    }

    fun dismissConflictDialog() { _cartConflict.value = null }

    private fun addDishDirectly(
        dish: Dish,
        selectedOptions: List<SelectedOption>,
        specialInstructions: String,
        quantity: Int = 1
    ) {
        _cartItems.update { items ->
            val existingIndex = items.indexOfFirst {
                it.dish.id == dish.id && it.selectedOptions == selectedOptions
            }
            if (existingIndex >= 0) {
                items.mapIndexed { index, item ->
                    if (index == existingIndex) item.copy(quantity = item.quantity + quantity) else item
                }
            } else {
                items + CartItem(
                    dish                = dish,
                    restaurantId        = dish.restaurantId,
                    restaurantName      = dish.restaurantName,
                    quantity            = quantity,
                    selectedOptions     = selectedOptions,
                    specialInstructions = specialInstructions
                )
            }
        }
        persistCart(_cartItems.value)
    }

    fun updateQuantity(dishId: String, newQuantity: Int) {
        _cartItems.update { items ->
            if (newQuantity <= 0) items.filter { it.dish.id != dishId }
            else {
                val index = items.indexOfFirst { it.dish.id == dishId }
                if (index >= 0) items.mapIndexed { i, item ->
                    if (i == index) item.copy(quantity = newQuantity) else item
                } else items
            }
        }
        persistCart(_cartItems.value)
    }

    fun removeItem(dishId: String) {
        _cartItems.update { it.filter { item -> item.dish.id != dishId } }
        persistCart(_cartItems.value)
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _promo.value = null
        _storePromos.value = emptyMap()
        persistCart(emptyList())
    }

    // ── Cupón — validación real contra Supabase ───────────────────────────────
    fun setCouponCode(code: String) {
        _couponCode.value = code
        _couponError.value = null
    }

    fun applyCoupon() {
        val code = _couponCode.value.trim()
        if (code.isBlank()) { _couponError.value = "Ingresa un código de cupón"; return }
        _couponLoading.value = true
        _couponError.value = null
        viewModelScope.launch {
            try {
                val supabase = SupabaseClient.client
                val results = supabase.postgrest
                    .rpc("check_coupon", buildJsonObject {
                        put("p_code", code)
                        put("p_order_total", getSubtotal() - promoDiscount() + effectiveDeliveryFee())
                    })
                    .decodeList<CouponValidation>()

                val result = results.firstOrNull()
                if (result != null && result.discount > 0) {
                    validatedCoupon    = result
                    _couponDiscount.value = result.discount
                    _couponApplied.value  = true
                } else {
                    _couponError.value = "Cupón no válido"
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Error al validar el cupón"
                _couponError.value = when {
                    msg.contains("no válido") || msg.contains("expirado") -> "Cupón no válido o expirado"
                    msg.contains("mínimo")                                 -> msg
                    msg.contains("DEMASIADOS_INTENTOS")                    -> "Demasiados intentos. Espera unos minutos e intenta de nuevo."
                    else                                                   -> "Error al validar el cupón"
                }
            } finally {
                _couponLoading.value = false
            }
        }
    }

    fun removeCoupon() {
        validatedCoupon        = null
        _couponApplied.value   = false
        _couponDiscount.value  = 0.0
        _couponCode.value      = ""
        _couponError.value     = null
    }

    // ── Receta (farmacia) ─────────────────────────────────────────────────────
    private val _prescriptionUri = MutableStateFlow<Uri?>(null)
    val prescriptionUri: StateFlow<Uri?> = _prescriptionUri.asStateFlow()

    fun setPrescriptionUri(uri: Uri?) { _prescriptionUri.value = uri }

    /** El carrito tiene productos que exigen receta (los de venta libre no). */
    val cartRequiresPrescription: Boolean
        get() = _cartItems.value.any { it.dish.requiresPrescription }

    val cartHasAgeRestricted: Boolean
        get() = _cartItems.value.any { it.dish.isAgeRestricted }

    // ── Crear pedido ──────────────────────────────────────────────────────────
    private val _orderState = MutableStateFlow<OrderPlacement>(OrderPlacement.Idle)
    val orderState: StateFlow<OrderPlacement> = _orderState.asStateFlow()

    fun resetOrderState() { _orderState.value = OrderPlacement.Idle }

    /**
     * Crea el pedido en el servidor y usa el uuid REAL que devuelve en toda la app.
     * paymentMethod: "cash" o "transfer". cashTendered: con cuánto paga (solo efectivo).
     */
    fun placeOrder(
        paymentMethod: String,
        cashTendered: Double?,
        ageConfirmed: Boolean = false,
        transferProofUri: Uri? = null,
        deliveryLat: Double? = null,
        deliveryLng: Double? = null,
        deliveryReference: String? = null
    ) {
        if (_orderState.value is OrderPlacement.Loading) return
        val items = _cartItems.value
        val restId = currentRestaurantId
        if (items.isEmpty() || restId == null) {
            _orderState.value = OrderPlacement.Failed(OrderErrors.fromThrowable(IllegalStateException("CARRITO_VACIO")))
            return
        }
        val restName = currentRestaurantName ?: "Negocio"
        val restaurant = RestaurantData.restaurants.find { it.id == restId }
        val address = _deliveryAddress.value.ifBlank { "Sin dirección" }
        val coupon = if (_couponApplied.value) validatedCoupon?.code else null
        val zoneId = _selectedZone.value?.id

        viewModelScope.launch {
            _orderState.value = OrderPlacement.Loading
            var uploadedRxPath: String? = null
            var uploadedProofPath: String? = null
            val supabase = SupabaseClient.client
            try {
                // 0. Comprobante de transferencia: se sube ANTES de crear el pedido para no vaciar el carrito si falla
                if (paymentMethod == "transfer" && transferProofUri != null) {
                    val uid = supabase.auth.currentUserOrNull()?.id
                        ?: throw IllegalStateException("NO_AUTENTICADO")
                    val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        ImageCompressor.compressToJpeg(getApplication(), transferProofUri)
                    }
                    val path = "$uid/proof_${UUID.randomUUID()}.jpg"
                    withTimeout(60_000L) {
                        supabase.storage["payment-proofs"].upload(path, bytes) {
                            contentType = io.ktor.http.ContentType.Image.JPEG
                            upsert = true
                        }
                    }
                    uploadedProofPath = path
                }

                // 1. Receta: se sube antes (la ruta debe empezar con <uid>/)
                if (items.any { it.dish.requiresPrescription }) {
                    val uri = _prescriptionUri.value
                        ?: throw IllegalStateException("RECETA_REQUERIDA")
                    val uid = supabase.auth.currentUserOrNull()?.id
                        ?: throw IllegalStateException("NO_AUTENTICADO")
                    val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        ImageCompressor.compressToJpeg(getApplication(), uri)
                    }
                    val path = "$uid/${UUID.randomUUID()}.jpg"
                    withTimeout(60_000L) {
                        supabase.storage["prescriptions"].upload(path, bytes) {
                            contentType = io.ktor.http.ContentType.Image.JPEG
                            upsert = true
                        }
                    }
                    uploadedRxPath = path
                }

                // 2. Pedido(s) en el servidor (si el carrito tiene varios negocios, crea uno por negocio)
                val groupedByStore = items.groupBy { it.restaurantId }
                val createdOrderIds = mutableListOf<String>()
                var lastOrder: ActiveOrder? = null
                var storeIdx = 0
                for ((storeId, storeItems) in groupedByStore) {
                    val storeName = storeItems.first().restaurantName
                    val storeObj = RestaurantData.restaurants.find { it.id == storeId }
                    val storeSubtotal = storeItems.sumOf { it.totalPrice }
                    val storeCash = if (paymentMethod == "cash") {
                        if (groupedByStore.size == 1) (cashTendered ?: (storeSubtotal + deliveryFee))
                        else (storeSubtotal + deliveryFee)
                    } else null

                    val res = withTimeout(30_000L) {
                        supabaseRepo.createOrderSuspend(
                            restaurantId      = storeId,
                            items             = storeItems,
                            deliveryAddress   = address,
                            zoneId            = zoneId,
                            paymentMethod     = paymentMethod,
                            cashTendered      = storeCash,
                            couponCode        = if (storeIdx == 0) coupon else null,
                            prescriptionPath  = if (storeItems.any { it.dish.requiresPrescription }) uploadedRxPath else null,
                            ageConfirmed      = ageConfirmed,
                            deliveryLat       = deliveryLat,
                            deliveryLng       = deliveryLng,
                            deliveryReference = deliveryReference
                        )
                    }

                    // Vincular comprobante de transferencia ya subido al pedido recién creado
                    if (paymentMethod == "transfer" && uploadedProofPath != null) {
                        withTimeout(30_000L) {
                            supabase.postgrest.rpc("upload_payment_proof", buildJsonObject {
                                put("p_order_id", res.orderId)
                                put("p_image_url", uploadedProofPath)
                                put("p_reference_number", null as String?)
                                put("p_amount", res.total)
                            })
                        }
                    }

                    val created = ActiveOrder(
                        id                = res.orderId,
                        restaurantId      = storeId,
                        restaurantName    = storeName,
                        restaurantLogoUrl = storeObj?.logoUrl ?: "",
                        items             = storeItems,
                        subtotal          = res.subtotal,
                        deliveryFee       = res.deliveryFee,
                        total             = res.total,
                        estimatedMinutes  = 25,
                        statusStep        = OrderStatusStep.CONFIRMED,
                        timelineItems     = buildTimeline("pending"),
                        courier           = null,
                        rawStatus         = "pending",
                        paymentMethod     = paymentMethod,
                        paymentStatus     = if (paymentMethod == "transfer" && uploadedProofPath != null) "verifying" else "pending",
                        changeDue         = res.changeDue,
                        transferDeadlineMillis = parseIsoMillis(res.transferDeadline),
                        ageCheckRequired  = res.ageCheckRequired,
                        prescriptionRequired = res.prescriptionRequired,
                        prescriptionStatus   = if (res.prescriptionRequired) "pending" else "none"
                    )
                    localRepo.saveOrder(created)
                    createdOrderIds.add(res.orderId)
                    lastOrder = created
                    // Quitar del carrito los ítems de este negocio apenas se confirme en servidor
                    // para que un fallo en un negocio posterior nunca duplique pedidos ya creados.
                    _cartItems.update { current -> current.filterNot { it.restaurantId == storeId } }
                    persistCart(_cartItems.value)
                    storeIdx++
                }

                // Agrupar los pedidos multi-tienda bajo el mismo transfer_group_id (1 aprobación admin + 1 mismo motorizado)
                if (createdOrderIds.size > 1) {
                    runCatching {
                        val groupUuid = UUID.randomUUID().toString()
                        withTimeout(15_000L) {
                            supabase.postgrest.rpc("link_transfer_group", buildJsonObject {
                                put("p_order_ids", kotlinx.serialization.json.JsonArray(
                                    createdOrderIds.map { kotlinx.serialization.json.JsonPrimitive(it) }
                                ))
                                put("p_transfer_group_id", groupUuid)
                            })
                        }
                    }
                }

                val newOrder = lastOrder ?: throw IllegalStateException("No se pudo crear el pedido")
                _activeOrder.value = newOrder
                cartPrefs.edit().putString("tracked_order_id", newOrder.id).apply()

                _cartItems.value       = emptyList()
                persistCart(emptyList())
                _couponApplied.value   = false
                _couponCode.value      = ""
                _couponDiscount.value  = 0.0
                _deliveryAddress.value = ""
                _prescriptionUri.value = null
                validatedCoupon        = null

                _orderState.value = OrderPlacement.Placed(newOrder)
                refreshOrderHistory()
            } catch (e: Exception) {
                // Si el pedido falló, no dejamos la receta huérfana en Storage
                uploadedRxPath?.let { path ->
                    try { supabase.storage["prescriptions"].delete(path) } catch (_: Exception) {}
                }
                val err = OrderErrors.fromThrowable(e)
                if (BuildConfig.DEBUG) Log.e("CrearPedido", "code=${err.code} tipo=${e::class.java.simpleName} detalle=${err.detail}")
                _orderState.value = OrderPlacement.Failed(err)
            }
        }
    }

    // ── Historial ─────────────────────────────────────────────────────────────
    private val _historyLoading = MutableStateFlow(false)
    val historyLoading: StateFlow<Boolean> = _historyLoading.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    fun refreshOrderHistory() {
        viewModelScope.launch {
            _historyLoading.value = true
            _historyError.value   = null
            try {
                val result = supabaseRepo.getOrderHistorySuspend()
                val active = _activeOrder.value
                val merged = if (active != null && result.none { it.id == active.id }) {
                    listOf(active) + result
                } else {
                    result
                }
                _orderHistory.value = merged
            } catch (e: Exception) {
                _historyError.value = "No se pudo cargar el historial. Verifica tu conexión."
                // Mantiene datos locales como fallback
            } finally {
                _historyLoading.value = false
            }
        }
    }

    // ── Transferencia: subir comprobante (obligatorio) ───────────────────────
    /**
     * Comprime la foto y la sube al bucket privado payment-proofs en <uid>/…;
     * luego registra el comprobante (RPC upload_payment_proof). El pedido pasa a
     * "verifying" y el admin lo revisa. Sin comprobante a tiempo, el servidor
     * cancela el pedido.
     */
    fun uploadPaymentProof(
        orderId: String,
        imageUri: Uri,
        referenceNumber: String?,
        amount: Double,
        context: Context,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val supabase = SupabaseClient.client
                val uid = supabase.auth.currentUserOrNull()?.id
                    ?: throw IllegalStateException("NO_AUTENTICADO")

                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    ImageCompressor.compressToJpeg(context, imageUri)
                }
                val path = "$uid/${orderId}_${System.currentTimeMillis()}.jpg"
                withTimeout(60_000L) {
                    supabase.storage["payment-proofs"].upload(path, bytes) {
                        contentType = io.ktor.http.ContentType.Image.JPEG
                        upsert = true
                    }
                }

                withTimeout(30_000L) {
                    supabase.postgrest.rpc("upload_payment_proof", buildJsonObject {
                        put("p_order_id", orderId)
                        put("p_image_url", path)          // ruta del archivo en el bucket privado
                        put("p_reference_number", referenceNumber)
                        put("p_amount", amount)
                    })
                }

                _activeOrder.value = _activeOrder.value?.takeIf { it.id == orderId }
                    ?.copy(paymentStatus = "verifying") ?: _activeOrder.value
                onSuccess()
            } catch (e: Exception) {
                onError(proofErrorMessage(e))
            }
        }
    }

    private fun proofErrorMessage(e: Exception): String {
        val raw = e.message.orEmpty()
        return when {
            raw.contains("NO_AUTENTICADO") -> "Tu sesión expiró. Inicia sesión de nuevo."
            raw.contains("PEDIDO_NO_PAGABLE") ||
            raw.contains("PEDIDO_CANCELADO")  -> "Este pedido ya fue cancelado. Haz uno nuevo."
            raw.contains("COMPROBANTE_YA_ENVIADO") -> "Ya enviaste un comprobante. Espera la verificación."
            raw.contains("mime", true) -> "Formato de imagen no admitido. Elige otra foto."
            raw.contains("Payload too large", true) || raw.contains("413") -> "La foto es muy pesada. Intenta con otra captura."
            e is kotlinx.coroutines.TimeoutCancellationException ||
            raw.contains("timeout", true) || raw.contains("unable to resolve", true) ->
                "Conexión lenta o sin internet. Intenta de nuevo."
            else -> "No se pudo enviar el comprobante. Intenta de nuevo."
        }
    }

}

/** Estado de la creación del pedido. */
sealed class OrderPlacement {
    object Idle : OrderPlacement()
    object Loading : OrderPlacement()
    data class Placed(val order: ActiveOrder) : OrderPlacement()
    data class Failed(val error: OrderError) : OrderPlacement()
}

enum class AgeStatus { UNKNOWN, MISSING, ADULT, MINOR }

/** Producto +18 que espera la confirmación de edad. */
data class AgeGateRequest(
    val dish: Dish,
    val selectedOptions: List<SelectedOption> = emptyList(),
    val specialInstructions: String = "",
    val quantity: Int = 1,
    val minor: Boolean = false
)

@Serializable
private data class BirthDateRow(@SerialName("birth_date") val birthDate: String? = null)

@Serializable
private data class RestaurantFeeRow(
    @SerialName("delivery_fee") val deliveryFee: Double = 0.0,
    @SerialName("min_order")    val minOrder: Double = 0.0
)

@Serializable
private data class RatedOrderIdRow(
    @SerialName("order_id") val orderId: String = ""
)

@Serializable
private data class ExistingRatingCheckRow(
    @SerialName("restaurant_stars") val restaurantStars: Int = 0
)

@Serializable
private data class CartOrderContactDto(
    @SerialName("courier_name") val courierName: String? = null
)
