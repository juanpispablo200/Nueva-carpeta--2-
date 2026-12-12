package com.jagoo.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.core.content.ContextCompat
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.ui.components.BusinessTypeTiles
import com.jagoo.app.ui.components.CategoryItem
import com.jagoo.app.ui.components.JagooHeader
import com.jagoo.app.ui.components.PromoBanner
import com.jagoo.app.ui.components.RestaurantCard
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.CartViewModel
import com.jagoo.app.viewmodel.ProductViewModel

@Serializable
private data class HomeProfileNameRow(@SerialName("full_name") val fullName: String = "")

@Composable
fun HomeScreen(
    productViewModel: ProductViewModel,
    cartViewModel: CartViewModel,
    onNavigateToRestaurant: (String) -> Unit,
    onNavigateToCategory: (String) -> Unit,
    onNavigateToAddresses: () -> Unit = {}
) {
    val categories by productViewModel.categories.collectAsState()
    val restaurants by productViewModel.visibleRestaurants.collectAsState()
    val favoriteIds by productViewModel.favoriteRestaurantIds.collectAsState()
    val selectedType by productViewModel.selectedType.collectAsState()
    val searchQuery by productViewModel.searchQuery.collectAsState()
    val selectedCategory by productViewModel.selectedCategory.collectAsState()
    val addresses by productViewModel.addresses.collectAsState()
    val loadError by productViewModel.loadError.collectAsState()
    val isLoading by productViewModel.isLoading.collectAsState()
    val isOnline by productViewModel.isOnline.collectAsState()

    val primaryAddress = addresses.find { it.isPrimary }?.fullAddress ?: "Detectando tu ubicación..."
    val promotions by productViewModel.promotions.collectAsState()

    // Cargar primer nombre real del usuario para el saludo personalizado ("Buenos días, Juan")
    var userFirstName by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            val user = com.jagoo.app.data.remote.SupabaseClient.client.auth.currentUserOrNull()
            val metaName = user?.userMetadata?.get("full_name")?.toString()?.trim('"')?.trim()
            if (!metaName.isNullOrBlank()) {
                userFirstName = metaName.substringBefore(" ")
            } else if (user != null) {
                val row = com.jagoo.app.data.remote.SupabaseClient.client
                    .from("profiles")
                    .select { filter { eq("id", user.id) } }
                    .decodeSingleOrNull<HomeProfileNameRow>()
                val dbName = row?.fullName?.trim()
                if (!dbName.isNullOrBlank()) {
                    userFirstName = dbName.substringBefore(" ")
                }
            }
        } catch (_: Exception) {}
    }

    // ── Actualización automática de ubicación GPS al abrir la app ─────────────
    val context = LocalContext.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectGpsAddressWithCoords(context) { addr, lat, lng ->
                if (!addr.isNullOrBlank()) {
                    productViewModel.updateCurrentGpsAddress(addr, lat, lng)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            detectGpsAddressWithCoords(context) { addr, lat, lng ->
                if (!addr.isNullOrBlank()) {
                    productViewModel.updateCurrentGpsAddress(addr, lat, lng)
                }
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    var showHomeFilterDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    if (showHomeFilterDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showHomeFilterDialog = false },
            title = { Text("Filtrar negocios", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val opts = listOf(
                        null to "Todos los negocios",
                        "restaurante" to "Comida y Restaurantes",
                        "tienda" to "Tiendas y Supermercado",
                        "farmacia" to "Farmacias OTC",
                        "licoreria" to "Licorerías (+18)"
                    )
                    opts.forEach { (key, label) ->
                        val active = selectedType == key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (key == null) {
                                        selectedType?.let { productViewModel.selectType(it) }
                                    } else if (selectedType != key) {
                                        productViewModel.selectType(key)
                                    }
                                    showHomeFilterDialog = false
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                fontFamily = HelveticaFontFamily,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp,
                                color = if (active) JagooGreen else JagooTextPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHomeFilterDialog = false }) {
                    Text("Cerrar", color = JagooGreen, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        // Header verde compacto con buscador "¿Qué se te antoja hoy?", filtros y dirección GPS
        JagooHeader(
            showSearchBar = true,
            searchQuery = searchQuery,
            deliveryAddress = primaryAddress,
            greetingName = userFirstName,
            placeholderText = "¿Qué se te antoja hoy?",
            onSearchQueryChange = { productViewModel.updateSearchQuery(it) },
            onAddressClick = onNavigateToAddresses,
            onFilterClick = { showHomeFilterDialog = true }
        )

        // Banner de modo sin conexión (si aún no hay error explícito arriba)
        if (!isOnline && loadError == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF3F5F4))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Sin conexión · Mostrando catálogo guardado",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = com.jagoo.app.ui.theme.JagooInkBlack
                )
            }
        }

        // Banner de error con retry
        if (loadError != null) {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color(0xFFFFF3E0))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = loadError ?: "",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 12.sp,
                        color = androidx.compose.ui.graphics.Color(0xFF795548)
                    )
                    androidx.compose.material3.TextButton(
                        onClick = {
                            productViewModel.clearError()
                            productViewModel.retryLoad()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Reintentar", color = com.jagoo.app.ui.theme.JagooGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Indicador de carga inicial
        if (isLoading && restaurants.isEmpty()) {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
                    .semantics { contentDescription = "Cargando negocios" },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator(color = com.jagoo.app.ui.theme.JagooGreen)
            }
            return@Column
        }

        val isSearching = searchQuery.isNotBlank()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp, bottom = 24.dp)
        ) {
            if (!isSearching) {
                // 1. 4 tarjetas blancas limpias (Comida, Tiendas, Farmacia, Licores)
                BusinessTypeTiles(
                    selectedType = selectedType,
                    onSelect = { productViewModel.selectType(it) }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 2. Categorías con "Ver todo >"
                if (selectedType == null || selectedType == "restaurante") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = JagooSpacing.screenHorizontal),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Categorías",
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = JagooTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Ver todo >",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = JagooGreen,
                            modifier = Modifier.clickable { onNavigateToCategory("Todos") }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = JagooSpacing.screenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categories) { category ->
                            CategoryItem(
                                category = category,
                                isSelected = selectedCategory == category.name,
                                onClick = {
                                    productViewModel.selectCategory(category.name)
                                    onNavigateToCategory(category.name)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }

                // 3. Única sección de ofertas: "Ofertas de hoy"
                if (promotions.isNotEmpty()) {
                    PromoBanner(promotions = promotions, onClick = onNavigateToRestaurant)
                    Spacer(modifier = Modifier.height(22.dp))
                }
            }

            // Sección "Negocios cerca de ti" o resultados de búsqueda
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JagooSpacing.screenHorizontal),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSearching) {
                        "Resultados para \"$searchQuery\" (${restaurants.size})"
                    } else {
                        (com.jagoo.app.data.BusinessType.entries.firstOrNull { it.key == selectedType }?.label ?: "Negocios") + " cerca de ti"
                    },
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isSearching) 16.sp else 18.sp,
                    color = JagooTextPrimary,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )

                Text(
                    text = if (isSearching) "Limpiar" else "Ver todos",
                    fontFamily = HelveticaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = JagooGreen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(role = Role.Button, onClickLabel = if (isSearching) "Limpiar búsqueda" else "Ver todos los negocios") {
                            if (isSearching) productViewModel.updateSearchQuery("")
                            else onNavigateToCategory("Todos")
                        }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isSearching && restaurants.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = JagooSpacing.md, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No encontramos resultados para \"$searchQuery\"",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = JagooTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Prueba con otro plato, categoría o nombre de negocio.",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 13.sp,
                        color = com.jagoo.app.ui.theme.JagooTextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = { productViewModel.updateSearchQuery("") }) {
                        Text(
                            text = "Ver todos los negocios",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = JagooGreen
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = JagooSpacing.screenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val promoByRest = androidx.compose.runtime.remember(promotions) {
                        promotions.associateBy { it.restaurantId }
                    }
                    restaurants.forEach { restaurant ->
                        val activePromo = promoByRest[restaurant.id]
                        val syncedRestaurant = when {
                            activePromo != null -> {
                                val badgeLabel = if (activePromo.promoType == "free_delivery") {
                                    if (activePromo.minOrder > 0.0) {
                                        "Envío gratis desde $${String.format(java.util.Locale.US, "%.0f", activePromo.minOrder)}"
                                    } else {
                                        "Envío gratis"
                                    }
                                } else {
                                    activePromo.title.ifBlank { "${activePromo.discountPercent}% OFF" }
                                }
                                restaurant.copy(isOffer = true, offerText = badgeLabel)
                            }
                            promotions.isNotEmpty() -> restaurant.copy(isOffer = false, offerText = null)
                            else -> restaurant
                        }
                        RestaurantCard(
                            restaurant = syncedRestaurant,
                            isFavorite = favoriteIds.contains(restaurant.id),
                            onFavoriteToggle = { productViewModel.toggleFavorite(restaurant.id) },
                            onClick = { onNavigateToRestaurant(restaurant.id) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(JagooSpacing.md))
        }
    }
}
