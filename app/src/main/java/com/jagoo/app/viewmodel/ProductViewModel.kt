package com.jagoo.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jagoo.app.data.Category
import com.jagoo.app.data.Dish
import com.jagoo.app.data.Restaurant
import com.jagoo.app.data.RestaurantData
import com.jagoo.app.data.network.ConnectivityObserver
import com.jagoo.app.data.remote.SupabaseClient
import com.jagoo.app.data.remote.toDish
import com.jagoo.app.data.repository.AddressItem
import com.jagoo.app.data.repository.LocalJagooRepository
import com.jagoo.app.data.repository.SupabaseJagooRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ProductViewModel(application: Application) : AndroidViewModel(application) {

    private val localRepo            = LocalJagooRepository(application)
    private val supabaseRepo         = SupabaseJagooRepository(localRepo)
    private val connectivityObserver = ConnectivityObserver(application)

    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline

    private val _isOfflineCache = MutableStateFlow(false)
    val isOfflineCache: StateFlow<Boolean> = _isOfflineCache.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(RestaurantData.categories)
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()

    private val _restaurants = MutableStateFlow<List<Restaurant>>(localRepo.getRestaurants())
    val restaurants: StateFlow<List<Restaurant>> = _restaurants.asStateFlow()

    private val _dishes = MutableStateFlow<List<Dish>>(emptyList())
    val dishes: StateFlow<List<Dish>> = _dishes.asStateFlow()

    private val _selectedFilterChip = MutableStateFlow("Todos")
    val selectedFilterChip: StateFlow<String> = _selectedFilterChip.asStateFlow()

    // Tipo de negocio (restaurante, tienda, farmacia, licoreria); null = todos
    private val _selectedType = MutableStateFlow<String?>(null)
    val selectedType: StateFlow<String?> = _selectedType.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Negocios activos filtrados por tipo y búsqueda (incluye coincidencia en platos). */
    val visibleRestaurants: StateFlow<List<Restaurant>> =
        kotlinx.coroutines.flow.combine(_restaurants, _selectedType, _searchQuery, _dishes) { list, type, query, allDishes ->
            val q = query.trim().lowercase()
            val matchingRestaurantIdsByDish = if (q.isNotEmpty()) {
                allDishes.filter { d ->
                    d.isAvailable && (
                        d.name.lowercase().contains(q) ||
                            d.description.lowercase().contains(q)
                        )
                }.map { it.restaurantId }.toSet()
            } else {
                emptySet()
            }
            list.filter { r ->
                r.isActive &&
                    (type == null || r.businessType == type) &&
                    (q.isEmpty() ||
                        r.name.lowercase().contains(q) ||
                        r.category.lowercase().contains(q) ||
                        r.description.lowercase().contains(q) ||
                        matchingRestaurantIdsByDish.contains(r.id))
            }
        }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, RestaurantData.restaurants)

    fun selectType(key: String?) {
        _selectedType.value = if (_selectedType.value == key) null else key
        _selectedCategory.value = null
    }

    private val _favoriteRestaurantIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteRestaurantIds: StateFlow<Set<String>> = _favoriteRestaurantIds.asStateFlow()

    private val _favoritesLoading = MutableStateFlow(false)
    val favoritesLoading: StateFlow<Boolean> = _favoritesLoading.asStateFlow()

    // Estado de carga global — para mostrar errores con retry
    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Promociones vigentes de los negocios (banner del home). Vacío = no se muestra banner.
    private val _promotions = MutableStateFlow<List<com.jagoo.app.data.remote.PromotionDto>>(emptyList())
    val promotions: StateFlow<List<com.jagoo.app.data.remote.PromotionDto>> = _promotions.asStateFlow()

    private val _addresses = MutableStateFlow<List<AddressItem>>(
        filterOutLegacySeedAddresses(localRepo.getAddresses())
    )
    val addresses: StateFlow<List<AddressItem>> = _addresses.asStateFlow()

    // ── Al iniciar: carga datos desde Supabase, cae a caché local y re-sincroniza al reconectar
    init {
        loadRestaurantsFromSupabase()
        loadAddressesFromSupabase()
        loadFavoritesFromSupabase()
        loadPromotions()
        setupSearchDebounce()
        observeConnectivityChanges()
    }

    private fun observeConnectivityChanges() {
        viewModelScope.launch {
            var wasOnline = isOnline.value
            isOnline.collect { nowOnline ->
                if (!wasOnline && nowOnline) {
                    retryLoad()
                }
                wasOnline = nowOnline
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        connectivityObserver.close()
    }

    @OptIn(FlowPreview::class)
    private fun setupSearchDebounce() {
        viewModelScope.launch {
            _searchQuery
                .debounce(300)
                .distinctUntilChanged()
                .collect { /* El filtrado es reactivo vía getFilteredRestaurants() */ }
        }
    }

    /** true cuando la lista viene del servidor (no del caché local). */
    private var loadedFromServer = false

    private fun loadRestaurantsFromSupabase() {
        viewModelScope.launch {
            _isLoading.value = true
            _loadError.value = null
            try {
                // Con internet lento no se queda cargando para siempre
                val result = kotlinx.coroutines.withTimeout(15_000L) { supabaseRepo.getRestaurantsOrThrow() }
                _restaurants.value = result
                loadedFromServer = true
                _isOfflineCache.value = false
            } catch (e: Exception) {
                if (!loadedFromServer) {
                    _restaurants.value = localRepo.getRestaurants()
                }
                if (!isOnline.value) {
                    _isOfflineCache.value = true
                    _loadError.value = "Sin conexión · Mostrando catálogo guardado"
                } else {
                    // Con Wi-Fi/datos activos no mostramos "Sin conexión": reintentamos silenciosamente en 2s
                    _isOfflineCache.value = false
                    _loadError.value = null
                    kotlinx.coroutines.delay(2_000L)
                    try {
                        val retryResult = kotlinx.coroutines.withTimeout(15_000L) { supabaseRepo.getRestaurantsOrThrow() }
                        _restaurants.value = retryResult
                        loadedFromServer = true
                        _isOfflineCache.value = false
                        _loadError.value = null
                    } catch (_: Exception) {
                        // Mantiene catálogo cargado sin molestar al usuario con banners falsos de "Sin conexión"
                    }
                }
            } finally {
                _isLoading.value = false
            }
        }
    }
    fun retryLoad() {
        loadRestaurantsFromSupabase()
        loadAddressesFromSupabase()
        loadFavoritesFromSupabase()
        loadPromotions()
    }

    fun clearError() { _loadError.value = null }

    private fun filterOutLegacySeedAddresses(list: List<AddressItem>): List<AddressItem> =
        list.filterNot {
            (it.id == "addr_1" && it.fullAddress.contains("República del Salvador", ignoreCase = true)) ||
                (it.id == "addr_2" && it.fullAddress.contains("Amazonas y Eloy Alfaro", ignoreCase = true))
        }

    fun loadAddressesFromSupabase() {
        viewModelScope.launch {
            val result = filterOutLegacySeedAddresses(supabaseRepo.getAddressesSuspend())
            if (result.isNotEmpty()) {
                _addresses.value = result
            } else {
                _addresses.update { filterOutLegacySeedAddresses(it) }
            }
        }
    }

    fun refreshData() {
        loadRestaurantsFromSupabase()
        loadAddressesFromSupabase()
        loadPromotions()
    }

    /** Promociones reales y vigentes (list_active_promotions_v2). Si falla, cae a v1. */
    fun loadPromotions() {
        viewModelScope.launch {
            try {
                _promotions.value = kotlinx.coroutines.withTimeout(10_000L) {
                    try {
                        SupabaseClient.client.postgrest
                            .rpc("list_active_promotions_v2")
                            .decodeList<com.jagoo.app.data.remote.PromotionDto>()
                    } catch (_: Exception) {
                        SupabaseClient.client.postgrest
                            .rpc("list_active_promotions")
                            .decodeList<com.jagoo.app.data.remote.PromotionDto>()
                    }
                }
            } catch (_: Exception) {
                // Mantiene promociones previas si falla la red
            }
        }
    }

    // ── Filtros y búsqueda ────────────────────────────────────────────────────
    fun selectFilterChip(chip: String)      { _selectedFilterChip.value = chip }
    fun selectCategory(name: String?)       { _selectedCategory.value = name }
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isNotBlank()) loadAllDishesIfNeeded()
    }

    // ── Favoritos persistentes en Supabase ───────────────────────────────────
    private fun loadFavoritesFromSupabase() {
        viewModelScope.launch {
            try {
                val userId = SupabaseClient.client.auth.currentUserOrNull()?.id ?: return@launch
                val rows = SupabaseClient.client
                    .from("favorites")
                    .select { filter { eq("user_id", userId) } }
                    .decodeList<FavoriteRow>()
                _favoriteRestaurantIds.value = rows.map { it.restaurantId }.toSet()
            } catch (_: Exception) { /* Mantiene favoritos en memoria si falla */ }
        }
    }

    fun toggleFavorite(restaurantId: String) {
        viewModelScope.launch {
            _favoritesLoading.value = true
            try {
                val isFav = SupabaseClient.client.postgrest
                    .rpc("toggle_favorite", buildJsonObject { put("p_restaurant_id", restaurantId) })
                    .decodeAs<Boolean>()
                _favoriteRestaurantIds.update { current ->
                    if (isFav) current + restaurantId else current - restaurantId
                }
            } catch (_: Exception) {
                // Fallback optimista si Supabase falla
                _favoriteRestaurantIds.update { current ->
                    if (current.contains(restaurantId)) current - restaurantId
                    else current + restaurantId
                }
            } finally {
                _favoritesLoading.value = false
            }
        }
    }

    fun isFavorite(restaurantId: String) = _favoriteRestaurantIds.value.contains(restaurantId)

    // ── Restaurantes ──────────────────────────────────────────────────────────
    fun getRestaurantById(restaurantId: String): Restaurant? =
        _restaurants.value.find { it.id == restaurantId }

    // ── Platos — carga reactiva desde Supabase con fallback a local ──────────
    private val _dishesLoading = MutableStateFlow(false)
    val dishesLoading: StateFlow<Boolean> = _dishesLoading.asStateFlow()

    private var allDishesLoaded = false

    fun loadAllDishesIfNeeded() {
        if (allDishesLoaded && _dishes.value.size > 20) return
        viewModelScope.launch {
            try {
                val all = kotlinx.coroutines.withTimeout(12_000L) {
                    SupabaseClient.client.from("dishes")
                        .select()
                        .decodeList<com.jagoo.app.data.remote.DishDto>()
                        .map { it.toDish() }
                }
                if (all.isNotEmpty()) {
                    _dishes.value = all
                    allDishesLoaded = true
                }
            } catch (_: Exception) {
                // Conserva los platos ya cargados en memoria
            }
        }
    }

    fun loadDishesForRestaurant(restaurantId: String) {
        viewModelScope.launch {
            _dishesLoading.value = true
            try {
                val remote = supabaseRepo.getDishesSuspend(restaurantId)
                val finalDishes = remote.ifEmpty { localRepo.getDishesForRestaurant(restaurantId) }
                _dishes.update { current ->
                    current.filterNot { it.restaurantId == restaurantId } + finalDishes
                }
            } catch (_: Exception) {
                val local = localRepo.getDishesForRestaurant(restaurantId)
                if (local.isNotEmpty()) {
                    _dishes.update { current ->
                        current.filterNot { it.restaurantId == restaurantId } + local
                    }
                }
            } finally {
                _dishesLoading.value = false
            }
        }
    }

    fun getDishesForRestaurant(restaurantId: String): List<Dish> {
        loadDishesForRestaurant(restaurantId)
        val cached = _dishes.value.filter { it.restaurantId == restaurantId }
        return cached.ifEmpty { localRepo.getDishesForRestaurant(restaurantId) }
    }

    // ── Estado del restaurante (admin) ────────────────────────────────────────
    fun updateRestaurantStatus(restaurantId: String, isOpen: Boolean) {
        viewModelScope.launch {
            supabaseRepo.updateRestaurantStatusSuspend(restaurantId, isOpen)
            loadRestaurantsFromSupabase()
        }
    }

    // ── CRUD platos (admin) ───────────────────────────────────────────────────
    fun saveDish(dish: Dish) {
        viewModelScope.launch {
            supabaseRepo.saveDishSuspend(dish)
            getDishesForRestaurant(dish.restaurantId)
        }
    }

    fun deleteDish(dishId: String, restaurantId: String) {
        viewModelScope.launch {
            supabaseRepo.deleteDishSuspend(dishId)
            getDishesForRestaurant(restaurantId)
        }
    }

    fun toggleDishAvailability(dishId: String, restaurantId: String, isAvailable: Boolean) {
        viewModelScope.launch {
            supabaseRepo.toggleDishAvailabilitySuspend(dishId, isAvailable)
            getDishesForRestaurant(restaurantId)
        }
    }

    // ── CRUD direcciones ──────────────────────────────────────────────────────
    fun saveAddress(
        id: String,
        label: String,
        fullAddress: String,
        isPrimary: Boolean,
        reference: String = "",
        lat: Double? = null,
        lng: Double? = null
    ) {
        val validId = runCatching { java.util.UUID.fromString(id).toString() }
            .getOrElse { java.util.UUID.randomUUID().toString() }
        // Actualización optimista inmediata para redes lentas
        _addresses.update { current ->
            val others = current.filterNot { it.id == validId }
                .map { if (isPrimary) it.copy(isPrimary = false) else it }
            listOf(
                AddressItem(
                    id = validId,
                    label = label,
                    fullAddress = fullAddress,
                    isPrimary = isPrimary,
                    reference = reference,
                    lat = lat,
                    lng = lng
                )
            ) + others
        }
        viewModelScope.launch {
            supabaseRepo.saveAddressSuspend(validId, label, fullAddress, isPrimary, reference, lat, lng)
            loadAddressesFromSupabase()
        }
    }

    fun deleteAddress(id: String) {
        viewModelScope.launch {
            supabaseRepo.deleteAddressSuspend(id)
            loadAddressesFromSupabase()
        }
    }

    fun setPrimaryAddress(id: String) {
        // Actualización optimista inmediata para que cambiar de ubicación responda al instante
        _addresses.update { current ->
            current.map { it.copy(isPrimary = it.id == id) }
        }
        viewModelScope.launch {
            supabaseRepo.setPrimaryAddressSuspend(id)
            loadAddressesFromSupabase()
        }
    }

    /**
     * Actualiza o crea la dirección automática por GPS al abrir la app sin sobrescribir
     * una ubicación personalizada que el usuario haya seleccionado o modificado manualmente.
     */
    fun updateCurrentGpsAddress(fullAddress: String, lat: Double? = null, lng: Double? = null) {
        val clean = fullAddress.trim()
        if (clean.isBlank()) return
        val currentList = _addresses.value
        val currentPrimary = currentList.find { it.isPrimary }
        val isCustomPrimary = currentPrimary != null &&
            !currentPrimary.label.equals("Ubicación actual (GPS)", ignoreCase = true)
        // Nunca pisar una dirección personalizada (Casa, Trabajo, punto en mapa) ya elegida por el usuario
        if (isCustomPrimary) return

        val existingGps = currentList.find {
            it.label.equals("Ubicación actual (GPS)", ignoreCase = true)
        }
        val targetId = existingGps?.id?.let { raw ->
            runCatching { java.util.UUID.fromString(raw).toString() }.getOrNull()
        } ?: java.util.UUID.nameUUIDFromBytes("jagoo_gps_current".toByteArray()).toString()

        if (existingGps != null && existingGps.isPrimary && existingGps.fullAddress == clean &&
            (lat == null || existingGps.lat == lat)
        ) {
            return
        }
        _addresses.update { current ->
            val others = current.filterNot {
                it.id == targetId || it.label.equals("Ubicación actual (GPS)", ignoreCase = true)
            }.map { it.copy(isPrimary = false) }
            listOf(
                AddressItem(
                    id = targetId,
                    label = "Ubicación actual (GPS)",
                    fullAddress = clean,
                    isPrimary = true,
                    reference = existingGps?.reference.orEmpty(),
                    lat = lat ?: existingGps?.lat,
                    lng = lng ?: existingGps?.lng
                )
            ) + others
        }
        viewModelScope.launch {
            try {
                supabaseRepo.saveAddressSuspend(
                    id = targetId,
                    label = "Ubicación actual (GPS)",
                    fullAddress = clean,
                    isPrimary = true,
                    reference = existingGps?.reference.orEmpty(),
                    lat = lat ?: existingGps?.lat,
                    lng = lng ?: existingGps?.lng
                )
                loadAddressesFromSupabase()
            } catch (_: Exception) {
                // Mantiene la actualización local optimista si no hay red
            }
        }
    }

    fun getPrimaryAddress(): String =
        filterOutLegacySeedAddresses(_addresses.value).find { it.isPrimary }?.fullAddress ?: ""

    // ── Filtrar restaurantes ───────────────────────────────────────────────────
    fun getFilteredRestaurants(): List<Restaurant> {
        val query  = _searchQuery.value.trim()
        val filter = _selectedFilterChip.value
        val cat    = _selectedCategory.value

        var list = visibleRestaurants.value

        if (cat != null && cat != "Todas" && cat != "Todos") {
            list = list.filter {
                it.category.contains(cat, ignoreCase = true) ||
                cat.contains(it.category, ignoreCase = true)
            }
        }

        if (query.isNotBlank()) {
            list = list.filter {
                it.name.contains(query, ignoreCase = true) ||
                it.category.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
            }
        }

        return when (filter) {
            "Ofertas"         -> list.filter { it.isOffer }
            "Mejor Evaluados" -> list.filter { it.rating >= 4.7 }.sortedByDescending { it.rating }
            "< 30 min"        -> list.filter {
                it.deliveryTime.split("-").firstOrNull()?.trim()?.toIntOrNull() ?: 30 <= 30
            }
            "Envío Gratis"    -> list.filter { it.deliveryFee == 0.0 }
            "Abiertos"        -> list.filter { it.isOpen }
            "Populares"       -> list.filter { it.isFeatured || it.rating >= 4.8 }
            "Favoritos"       -> list.filter { _favoriteRestaurantIds.value.contains(it.id) }
            else              -> list
        }
    }
}

@kotlinx.serialization.Serializable
private data class FavoriteRow(
    @kotlinx.serialization.SerialName("restaurant_id") val restaurantId: String
)
