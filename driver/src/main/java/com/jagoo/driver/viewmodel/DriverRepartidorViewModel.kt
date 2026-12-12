package com.jagoo.driver.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jagoo.driver.data.remote.DriverOrderDto
import com.jagoo.driver.data.remote.DriverOrderItemDto
import com.jagoo.driver.data.remote.DriverPickupPinResponse
import com.jagoo.driver.data.remote.SupabaseClient
import com.jagoo.driver.data.remote.VerifyDeliveryPinResponse
import com.jagoo.driver.location.DriverLocationService
import com.jagoo.driver.notifications.DriverNotificationManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class DriverEarningsDto(
    @SerialName("total_deliveries") val totalDeliveries: Long   = 0,
    @SerialName("fee_per_delivery") val feePerDelivery: Double  = 1.50,
    @SerialName("total_earnings")   val totalEarnings: Double   = 0.0,
    val period: String                                           = "all"
)

@Serializable
private data class OrderContactRow(
    @SerialName("restaurant_phone") val restaurantPhone: String? = null,
    @SerialName("customer_name")    val customerName: String?    = null,
    @SerialName("customer_phone")   val customerPhone: String?   = null
)

@Serializable
data class DriverDocumentDto(
    val id: String = "",
    @SerialName("repartidor_id") val repartidorId: String = "",
    val tipo: String = "",
    @SerialName("ruta_storage") val rutaStorage: String = "",
    val estado: String = "subido",
    @SerialName("mensaje_admin") val mensajeAdmin: String? = null,
    @SerialName("actualizado_en") val actualizadoEn: String = ""
)

@Serializable
data class VerificationMessageDto(
    val id: String = "",
    @SerialName("repartidor_id") val repartidorId: String = "",
    @SerialName("documento_tipo") val documentoTipo: String? = null,
    val autor: String = "admin",
    val tipo: String = "texto_admin",
    val contenido: String = "",
    val leido: Boolean = false,
    @SerialName("creado_en") val creadoEn: String = ""
)

@Serializable
private data class DriverDocumentUpsert(
    @SerialName("repartidor_id") val repartidorId: String,
    val tipo: String,
    @SerialName("ruta_storage") val rutaStorage: String,
    val estado: String = "subido"
)

@Serializable
private data class DriverProfileSyncRow(
    @SerialName("full_name")            val fullName: String?      = null,
    @SerialName("is_available")         val isAvailable: Boolean   = false,
    val plate: String?                                              = null,
    @SerialName("vehicle_type")         val vehicleType: String?   = null,
    @SerialName("base_zone_label")      val baseZoneLabel: String? = null,
    @SerialName("base_zone_lat")        val baseZoneLat: Double?   = null,
    @SerialName("base_zone_lng")        val baseZoneLng: Double?   = null,
    @SerialName("estado_verificacion")  val estadoVerificacion: String = "activo",
    @SerialName("motivo_verificacion")  val motivoVerificacion: String? = null
)

@Serializable
private data class RestaurantCoordsRow(
    val lat: Double? = null,
    val lng: Double? = null
)

class DriverRepartidorViewModel(application: Application) : AndroidViewModel(application) {

    private val supabase = SupabaseClient.client
    private val auth     = supabase.auth
    private var realtimeChannel: RealtimeChannel? = null
    private var primeraCarga = true

    private val _isAvailable = MutableStateFlow(false)
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _driverName = MutableStateFlow("Repartidor Jagoo")
    val driverName: StateFlow<String> = _driverName.asStateFlow()

    private val _driverPlate = MutableStateFlow("")
    val driverPlate: StateFlow<String> = _driverPlate.asStateFlow()

    private val _vehicleType = MutableStateFlow("moto")
    val vehicleType: StateFlow<String> = _vehicleType.asStateFlow()

    private val _baseZoneLabel = MutableStateFlow("")
    val baseZoneLabel: StateFlow<String> = _baseZoneLabel.asStateFlow()

    private val _baseZoneLatLng = MutableStateFlow<Pair<Double, Double>?>(null)
    val baseZoneLatLng: StateFlow<Pair<Double, Double>?> = _baseZoneLatLng.asStateFlow()

    private val _estadoVerificacion = MutableStateFlow("activo")
    val estadoVerificacion: StateFlow<String> = _estadoVerificacion.asStateFlow()

    private val _motivoVerificacion = MutableStateFlow<String?>(null)
    val motivoVerificacion: StateFlow<String?> = _motivoVerificacion.asStateFlow()

    private val _documentos = MutableStateFlow<List<DriverDocumentDto>>(emptyList())
    val documentos: StateFlow<List<DriverDocumentDto>> = _documentos.asStateFlow()

    private val _mensajesVerificacion = MutableStateFlow<List<VerificationMessageDto>>(emptyList())
    val mensajesVerificacion: StateFlow<List<VerificationMessageDto>> = _mensajesVerificacion.asStateFlow()

    private val _pedidosDisponibles = MutableStateFlow<List<DriverOrderDto>>(emptyList())
    val pedidosDisponibles: StateFlow<List<DriverOrderDto>> = _pedidosDisponibles.asStateFlow()

    private val _misPedidos = MutableStateFlow<List<DriverOrderDto>>(emptyList())
    val misPedidos: StateFlow<List<DriverOrderDto>> = _misPedidos.asStateFlow()

    private val _historialEntregas = MutableStateFlow<List<DriverOrderDto>>(emptyList())
    val historialEntregas: StateFlow<List<DriverOrderDto>> = _historialEntregas.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _earnings = MutableStateFlow<DriverEarningsDto?>(null)
    val earnings: StateFlow<DriverEarningsDto?> = _earnings.asStateFlow()

    private val _pendingOpenOrderId = MutableStateFlow<String?>(null)
    val pendingOpenOrderId: StateFlow<String?> = _pendingOpenOrderId.asStateFlow()

    private val offlinePrefs by lazy {
        getApplication<Application>().getSharedPreferences("jagoo_driver_offline_queue", android.content.Context.MODE_PRIVATE)
    }
    private val _pendingSyncCount = MutableStateFlow(0)
    val pendingSyncCount: StateFlow<Int> = _pendingSyncCount.asStateFlow()

    init {
        actualizarContadorCola()
        cargarEstadoInicial()
        cargarPedidos()
        suscribirRealtime()
        refrescoPeriodico()
        sincronizarColaPendiente()
    }

    private fun actualizarContadorCola() {
        _pendingSyncCount.value = offlinePrefs.all.size
    }

    private fun encolarCambioOffline(orderId: String, nuevoStatus: String) {
        offlinePrefs.edit().putString(orderId, nuevoStatus).apply()
        actualizarContadorCola()
    }

    fun sincronizarColaPendiente() {
        val pendientes = offlinePrefs.all.entries.mapNotNull { (k, v) ->
            (v as? String)?.let { k to it }
        }
        if (pendientes.isEmpty()) {
            _pendingSyncCount.value = 0
            return
        }
        viewModelScope.launch {
            val uid = auth.currentUserOrNull()?.id ?: return@launch
            var anySynced = false
            for ((orderId, status) in pendientes) {
                try {
                    kotlinx.coroutines.withTimeout(15_000L) {
                        supabase.from("orders")
                            .update({ set("status", status) }) {
                                filter {
                                    eq("id", orderId)
                                    eq("courier_id", uid)
                                }
                            }
                    }
                    offlinePrefs.edit().remove(orderId).apply()
                    if (status == "delivered") stopLocationTracking()
                    anySynced = true
                } catch (_: Exception) {
                    // Permanece en cola hasta que vuelva la señal
                }
            }
            actualizarContadorCola()
            if (anySynced) cargarPedidos()
        }
    }

    /**
     * El realtime ya no avisa de pedidos libres (la RLS no se los muestra al
     * repartidor), así que mientras esté disponible se refresca la lista cada 30 s.
     * Además llega el push de notify-repartidores.
     */
    private fun refrescoPeriodico() {
        viewModelScope.launch {
            while (true) {
                val intervalMs = if (_isAvailable.value || _misPedidos.value.isNotEmpty() || _pendingSyncCount.value > 0) 12_000L else 30_000L
                kotlinx.coroutines.delay(intervalMs)
                if (_pendingSyncCount.value > 0) sincronizarColaPendiente()
                if (_isAvailable.value || _misPedidos.value.isNotEmpty()) cargarPedidos()
                cargarVerificacion()
            }
        }
    }

    fun cargarEstadoInicial() {
        viewModelScope.launch {
            val userId = auth.currentUserOrNull()?.id ?: return@launch
            try {
                val row = supabase.from("profiles")
                    .select { filter { eq("id", userId) } }
                    .decodeSingle<DriverProfileSyncRow>()
                _isAvailable.value = row.isAvailable
                row.fullName?.takeIf { it.isNotBlank() }?.let { _driverName.value = it }
                row.plate?.takeIf { it.isNotBlank() }?.let { _driverPlate.value = it.uppercase() }
                row.vehicleType?.takeIf { it.isNotBlank() }?.let { _vehicleType.value = it.lowercase() }
                row.baseZoneLabel?.takeIf { it.isNotBlank() }?.let { _baseZoneLabel.value = it }
                if (row.baseZoneLat != null && row.baseZoneLng != null) {
                    _baseZoneLatLng.value = row.baseZoneLat to row.baseZoneLng
                }
                _estadoVerificacion.value = row.estadoVerificacion.ifBlank { "pendiente" }
                _motivoVerificacion.value = row.motivoVerificacion
                cargarVerificacion()
            } catch (_: Exception) {}
        }
    }

    fun cargarVerificacion() {
        viewModelScope.launch {
            val userId = auth.currentUserOrNull()?.id ?: return@launch
            try {
                val prof = supabase.from("profiles")
                    .select { filter { eq("id", userId) } }
                    .decodeSingle<DriverProfileSyncRow>()
                prof.fullName?.takeIf { it.isNotBlank() }?.let { _driverName.value = it }
                prof.plate?.takeIf { it.isNotBlank() }?.let { _driverPlate.value = it.uppercase() }
                prof.vehicleType?.takeIf { it.isNotBlank() }?.let { _vehicleType.value = it.lowercase() }
                _estadoVerificacion.value = prof.estadoVerificacion.ifBlank { "pendiente" }
                _motivoVerificacion.value = prof.motivoVerificacion
                if (prof.estadoVerificacion != "activo") _isAvailable.value = false
            } catch (_: Exception) {}
            try {
                _documentos.value = supabase.from("documentos_repartidor")
                    .select { filter { eq("repartidor_id", userId) } }
                    .decodeList<DriverDocumentDto>()
            } catch (_: Exception) {}
            try {
                _mensajesVerificacion.value = supabase.from("mensajes_verificacion")
                    .select { filter { eq("repartidor_id", userId) } }
                    .decodeList<VerificationMessageDto>()
                    .sortedBy { it.creadoEn }
            } catch (_: Exception) {}
        }
    }

    fun subirDocumento(tipo: String, jpegBytes: ByteArray, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val userId = auth.currentUserOrNull()?.id
            if (userId == null) {
                onResult("Sesión expirada. Vuelve a iniciar sesión.")
                return@launch
            }
            val storagePath = "$userId/$tipo.jpg"
            var lastErr: Exception? = null
            for (attempt in 1..2) {
                try {
                    kotlinx.coroutines.withTimeout(30_000L) {
                        supabase.storage["driver-documents"].upload(storagePath, jpegBytes) {
                            contentType = io.ktor.http.ContentType.Image.JPEG
                            upsert = true
                        }
                        supabase.from("documentos_repartidor").upsert(
                            DriverDocumentUpsert(
                                repartidorId = userId,
                                tipo = tipo,
                                rutaStorage = storagePath,
                                estado = "subido"
                            )
                        ) { onConflict = "repartidor_id,tipo" }
                    }
                    cargarVerificacion()
                    onResult(null)
                    return@launch
                } catch (e: Exception) {
                    lastErr = e
                    if (attempt < 2) kotlinx.coroutines.delay(1_500L)
                }
            }
            onResult("No se pudo subir el documento. Revisa tu conexión e intenta de nuevo.")
        }
    }

    fun enviarAvisoResubida(documentoTipo: String? = null, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                kotlinx.coroutines.withTimeout(15_000L) {
                    supabase.postgrest.rpc(
                        "driver_enviar_aviso_resubida",
                        buildJsonObject {
                            if (documentoTipo != null) put("p_documento_tipo", documentoTipo)
                        }
                    )
                }
                cargarVerificacion()
                onResult(null)
            } catch (_: Exception) {
                onResult("No se pudo enviar el aviso. Intenta nuevamente.")
            }
        }
    }

    fun enviarMensajeAdmin(texto: String, onResult: (String?) -> Unit) {
        val clean = texto.trim()
        if (clean.isBlank()) {
            onResult("Escribe un mensaje antes de enviar.")
            return
        }
        viewModelScope.launch {
            try {
                kotlinx.coroutines.withTimeout(15_000L) {
                    supabase.postgrest.rpc(
                        "driver_enviar_mensaje_admin",
                        buildJsonObject { put("p_contenido", clean) }
                    )
                }
                cargarVerificacion()
                onResult(null)
            } catch (_: Exception) {
                onResult("No se pudo enviar el mensaje. Revisa tu conexión.")
            }
        }
    }

    fun guardarZonaBaseEnSupabase(label: String, lat: Double, lng: Double) {
        val clean = label.trim().ifBlank { "Zona base" }
        _baseZoneLabel.value = clean
        _baseZoneLatLng.value = lat to lng
        viewModelScope.launch {
            val userId = auth.currentUserOrNull()?.id ?: return@launch
            try {
                supabase.from("profiles")
                    .update({
                        set("base_zone_label", clean)
                        set("base_zone_lat", lat)
                        set("base_zone_lng", lng)
                    }) { filter { eq("id", userId) } }
            } catch (_: Exception) {
                // Conserva la zona seleccionada en memoria si no hay conexión
            }
        }
    }

    fun guardarPlacaEnSupabase(placa: String) {
        val cleanPlate = placa.trim().uppercase()
        if (cleanPlate.isBlank()) return
        _driverPlate.value = cleanPlate
        viewModelScope.launch {
            val userId = auth.currentUserOrNull()?.id ?: return@launch
            try {
                supabase.from("profiles")
                    .update({
                        set("plate", cleanPlate)
                        set("vehicle_type", "moto")
                    }) { filter { eq("id", userId) } }
            } catch (_: Exception) {
                // Conserva la placa guardada localmente aunque no haya red
            }
        }
    }

    private fun suscribirRealtime() {
        viewModelScope.launch {
            try {
                realtimeChannel = supabase.realtime.channel("driver_orders_channel")
                val flow = realtimeChannel?.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = "orders"
                }
                realtimeChannel?.subscribe()
                // Solo llegan cambios de pedidos propios (RLS); sirve para refrescar la lista
                flow?.collect { cargarPedidos() }
            } catch (_: Exception) {}
        }
    }

    fun toggleDisponible() {
        if (_estadoVerificacion.value != "activo") {
            _error.value = "Tu cuenta debe estar aprobada y activa antes de conectarte."
            return
        }
        viewModelScope.launch {
            val userId = auth.currentUserOrNull()?.id ?: return@launch
            val nuevo  = !_isAvailable.value
            try {
                supabase.from("profiles")
                    .update({ set("is_available", nuevo) }) { filter { eq("id", userId) } }
                _isAvailable.value = nuevo
                if (nuevo) cargarPedidos()
            } catch (e: Exception) {
                _error.value = "Error al actualizar disponibilidad"
            }
        }
    }

    fun openOrderFromNotification(orderId: String) {
        _pendingOpenOrderId.value = orderId
        cargarPedidos()
    }

    fun consumePendingOrderId() {
        _pendingOpenOrderId.value = null
    }

    fun cargarPedidos() {
        viewModelScope.launch {
            refreshOrders()
        }
    }

    private suspend fun refreshOrders() {
        _loading.value = true
        val userId = auth.currentUserOrNull()?.id
        try {
            // 1. Pedidos libres: la RLS ya no deja leer la tabla orders para ellos.
            //    list_available_orders devuelve solo datos mínimos (sin dirección ni total)
            //    y solo a repartidores activos y disponibles.
            val nuevos = try {
                supabase.postgrest.rpc("list_available_orders").decodeList<DriverOrderDto>()
            } catch (e: Exception) { emptyList() }
            val vistos = _pedidosDisponibles.value.map { it.id }.toSet()
            if (_isAvailable.value && nuevos.any { it.id !in vistos } && !primeraCarga) {
                DriverNotificationManager.showNewOrderNotification(
                    getApplication(),
                    "Nuevo Pedido Disponible",
                    "Hay una nueva entrega lista en Jagoo Driver",
                    nuevos.firstOrNull { it.id !in vistos }?.id
                )
            }
            primeraCarga = false
            _pedidosDisponibles.value = nuevos

            // 2. Mis pedidos en curso (con contacto real e ítems)
            if (userId != null) {
                val miosAnteriores = _misPedidos.value.map { it.id }.toSet()
                val mios = supabase.from("orders")
                    .select { filter {
                        eq("courier_id", userId)
                        neq("status", "delivered")
                        neq("status", "cancelled")
                    }}
                    .decodeList<DriverOrderDto>()
                    .map { enriquecer(it) }
                val recienAsignado = mios.firstOrNull { it.id !in miosAnteriores }
                if (recienAsignado != null && !primeraCarga) {
                    DriverNotificationManager.showNewOrderNotification(
                        getApplication(),
                        "Pedido Asignado",
                        "Te asignaron una entrega en ${recienAsignado.restaurantName}",
                        recienAsignado.id
                    )
                }
                _misPedidos.value = mios

                // 3. Historial de entregas completadas
                val completados = supabase.from("orders")
                    .select { filter {
                        eq("courier_id", userId)
                        eq("status", "delivered")
                    }}
                    .decodeList<DriverOrderDto>()
                _historialEntregas.value = completados
            }
        } catch (e: Exception) {
            _error.value = "Error al cargar pedidos: ${e.message}"
        } finally {
            _loading.value = false
        }
    }

    /**
     * Completa un pedido propio con el contacto real (get_order_contact) y sus
     * ítems (order_items). Si algo falla se deja en null: nunca se inventan datos.
     */
    private suspend fun enriquecer(p: DriverOrderDto): DriverOrderDto {
        var out = p
        try {
            val c = supabase.postgrest
                .rpc("get_order_contact", buildJsonObject { put("p_order_id", p.id) })
                .decodeList<OrderContactRow>()
                .firstOrNull()
            if (c != null) out = out.copy(
                restaurantPhone = c.restaurantPhone,
                customerName    = c.customerName,
                customerPhone   = c.customerPhone
            )
        } catch (_: Exception) {}
        try {
            val items = supabase.from("order_items")
                .select { filter { eq("order_id", p.id) } }
                .decodeList<DriverOrderItemDto>()
            out = out.copy(items = items)
        } catch (_: Exception) {}
        if (p.restaurantId.isNotBlank()) {
            try {
                val rc = supabase.from("restaurants")
                    .select { filter { eq("id", p.restaurantId) } }
                    .decodeSingleOrNull<RestaurantCoordsRow>()
                if (rc != null) {
                    out = out.copy(restaurantLat = rc.lat, restaurantLng = rc.lng)
                }
            } catch (_: Exception) {}
        }
        if (p.status == "ready" && p.pickupPinVerifiedAt == null && !p.courierId.isNullOrBlank()) {
            try {
                val pinRes = supabase.postgrest
                    .rpc("get_driver_pickup_pin", buildJsonObject { put("p_order_id", p.id) })
                    .decodeAs<DriverPickupPinResponse>()
                out = out.copy(
                    pickupPin = pinRes.pickupPin ?: out.pickupPin,
                    pickupPinLocked = pinRes.locked
                )
            } catch (_: Exception) {}
        }
        return out
    }

    fun aceptarPedido(orderId: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val params = buildJsonObject { put("p_order_id", orderId) }
                supabase.postgrest.rpc("accept_order", params)
                // Arrancar GPS tracking cuando acepta un pedido
                startLocationTracking()
                refreshOrders()
                onSuccess()
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                val friendly = if (msg.contains("ya fue tomado", ignoreCase = true) ||
                    msg.contains("no está disponible", ignoreCase = true)
                ) {
                    "Este pedido ya fue tomado por otro repartidor o ya no está disponible."
                } else {
                    "No se pudo aceptar el pedido. Verifica tu conexión e intenta de nuevo."
                }
                refreshOrders()
                onError(friendly)
            }
        }
    }

    fun cambiarEstado(orderId: String, nuevoStatus: String) {
        viewModelScope.launch {
            var lastError: Exception? = null
            for (attempt in 1..3) {
                try {
                    kotlinx.coroutines.withTimeout(12_000L) {
                        supabase.from("orders")
                            .update({ set("status", nuevoStatus) }) {
                                filter {
                                    eq("id", orderId)
                                    eq("courier_id", auth.currentUserOrNull()?.id ?: "")
                                }
                            }
                    }
                    // Si entregado, detener GPS
                    if (nuevoStatus == "delivered") stopLocationTracking()
                    refreshOrders()
                    return@launch
                } catch (e: Exception) {
                    lastError = e
                    val msg = e.message.orEmpty()
                    // No reintentar errores de regla de negocio
                    if (msg.contains("EDAD_NO_VERIFICADA", ignoreCase = true) ||
                        msg.contains("PIN_RECOGIDA_REQUERIDO", ignoreCase = true) ||
                        msg.contains("PIN_ENTREGA_REQUERIDO", ignoreCase = true) ||
                        msg.contains("SOLO_", ignoreCase = true) ||
                        msg.contains("TRANSICION", ignoreCase = true)
                    ) {
                        break
                    }
                    if (attempt < 3) kotlinx.coroutines.delay(1_500L)
                }
            }
            val msg = lastError?.message.orEmpty()
            val isNetworkErr = msg.contains("timeout", ignoreCase = true) ||
                msg.contains("network", ignoreCase = true) ||
                msg.contains("unable to resolve", ignoreCase = true) ||
                msg.contains("connect", ignoreCase = true)
            if (isNetworkErr) {
                encolarCambioOffline(orderId, nuevoStatus)
                _misPedidos.value = _misPedidos.value.map {
                    if (it.id == orderId) it.copy(status = nuevoStatus) else it
                }
                if (nuevoStatus == "delivered") {
                    _misPedidos.value = _misPedidos.value.filterNot { it.id == orderId }
                    stopLocationTracking()
                }
                return@launch
            }
            _error.value = when {
                msg.contains("EDAD_NO_VERIFICADA", ignoreCase = true) ->
                    "Verifica la mayoría de edad (+18) del cliente antes de entregar."
                msg.contains("PIN_RECOGIDA_REQUERIDO", ignoreCase = true) ->
                    "El comercio debe validar tu PIN de 4 dígitos para marcar el pedido como Recogido."
                msg.contains("PIN_ENTREGA_REQUERIDO", ignoreCase = true) ->
                    "Debes ingresar el PIN de entrega de 4 dígitos del cliente para completar el pedido."
                else -> "Transición de estado no permitida"
            }
        }
    }

    /**
     * Valida en servidor el PIN de 4 dígitos de entrega al cliente.
     * En pago en efectivo: valida primero el PIN y luego confirma el cobro (p_confirm_cash = true).
     */
    fun verifyDeliveryPin(
        orderId: String,
        pin: String? = null,
        confirmCash: Boolean = false,
        onResult: (VerifyDeliveryPinResponse) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = supabase.postgrest
                    .rpc(
                        "verify_order_delivery_pin",
                        buildJsonObject {
                            put("p_order_id", orderId)
                            if (!pin.isNullOrBlank()) put("p_pin", pin)
                            put("p_confirm_cash", confirmCash)
                        }
                    )
                    .decodeAs<VerifyDeliveryPinResponse>()
                if (res.status == "delivered") {
                    stopLocationTracking()
                }
                if (res.ok || res.locked) {
                    refreshOrders()
                }
                onResult(res)
            } catch (e: Exception) {
                onResult(
                    VerifyDeliveryPinResponse(
                        ok = false,
                        error = e.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudo validar el PIN. Verifica tu conexión."
                    )
                )
            }
        }
    }

    /** El repartidor confirma que verificó visualmente que quien recibe es mayor de edad (+18). */
    fun confirmarEdad(orderId: String, onFinished: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                supabase.postgrest.rpc("confirm_age_verification", buildJsonObject { put("p_order_id", orderId) })
                refreshOrders()
                onFinished(true)
            } catch (e: Exception) {
                _error.value = "No se pudo registrar la verificación: ${e.message ?: "revisa tu conexión"}"
                onFinished(false)
            }
        }
    }

    /** El repartidor rechaza/suelta un envío asignado para devolverlo a la cola disponible. */
    fun soltarPedido(orderId: String, motivo: String? = null, onFinished: (String?) -> Unit = {}) {
        viewModelScope.launch {
            try {
                supabase.postgrest.rpc(
                    "release_order",
                    buildJsonObject {
                        put("p_order_id", orderId)
                        if (!motivo.isNullOrBlank()) put("p_reason", motivo)
                    }
                )
                _misPedidos.value = _misPedidos.value.filterNot { it.id == orderId }
                if (_misPedidos.value.isEmpty()) stopLocationTracking()
                cargarPedidos()
                onFinished(null)
            } catch (e: Exception) {
                val msg = e.message ?: "No se pudo rechazar el envío"
                _error.value = msg
                onFinished(msg)
            }
        }
    }

    fun clearError() { _error.value = null }

    fun startLocationTracking() {
        val ctx = getApplication<Application>().applicationContext
        val intent = Intent(ctx, DriverLocationService::class.java)
        ctx.startForegroundService(intent)
    }

    fun stopLocationTracking() {
        val ctx = getApplication<Application>().applicationContext
        ctx.stopService(Intent(ctx, DriverLocationService::class.java))
    }

    fun cargarGanancias(period: String = "all") {
        viewModelScope.launch {
            val userId = auth.currentUserOrNull()?.id ?: return@launch
            try {
                val result = supabase.postgrest
                    .rpc("get_driver_earnings", buildJsonObject {
                        put("p_driver_id", userId)
                        put("p_period", period)
                    })
                    .decodeList<DriverEarningsDto>()
                _earnings.value = result.firstOrNull()
            } catch (e: Exception) {
                // Fallback: calcular local con tarifa 1.50
                _earnings.value = DriverEarningsDto(
                    totalDeliveries = _historialEntregas.value.size.toLong(),
                    feePerDelivery  = 1.50,
                    totalEarnings   = _historialEntregas.value.size * 1.50,
                    period          = period
                )
            }
        }
    }
}
