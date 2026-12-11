package com.jagoo.app.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.ui.components.CategoryItem
import com.jagoo.app.ui.components.DishCard
import com.jagoo.app.ui.components.FilterChip
import com.jagoo.app.ui.components.JagooHeader
import com.jagoo.app.ui.components.RestaurantCard
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.CartViewModel
import com.jagoo.app.viewmodel.ProductViewModel
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    productViewModel: ProductViewModel,
    cartViewModel: CartViewModel,
    onNavigateToRestaurant: (String) -> Unit
) {
    val restaurants      by productViewModel.visibleRestaurants.collectAsState()
    val favoriteIds      by productViewModel.favoriteRestaurantIds.collectAsState()
    val categories       by productViewModel.categories.collectAsState()
    val dishes           by productViewModel.dishes.collectAsState()
    val cartItems        by cartViewModel.cartItems.collectAsState()
    val searchQuery      by productViewModel.searchQuery.collectAsState()
    val selectedFilter   by productViewModel.selectedFilterChip.collectAsState()
    val selectedCategory by productViewModel.selectedCategory.collectAsState()

    var showFilterDialog by remember { mutableStateOf(false) }

    // Cargar todos los productos de Supabase al entrar para buscar en todo el catálogo
    LaunchedEffect(Unit) {
        productViewModel.loadAllDishesIfNeeded()
    }

    // Debounce local: esperar 250ms después de dejar de escribir
    var debouncedQuery by remember { mutableStateOf(searchQuery) }
    var isDebouncing   by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        isDebouncing = searchQuery.isNotBlank()
        delay(250)
        debouncedQuery = searchQuery
        isDebouncing = false
    }

    val searchFilters = listOf("Todos", "Negocios", "Platos", "Mejor Evaluados", "< 30 min", "Ofertas")

    // Filtrado real de restaurantes aplicando búsqueda + chip de filtro activo
    val baseRestaurants = if (debouncedQuery.isBlank()) {
        restaurants
    } else {
        restaurants.filter {
            it.name.contains(debouncedQuery, ignoreCase = true) ||
            it.category.contains(debouncedQuery, ignoreCase = true) ||
            it.description.contains(debouncedQuery, ignoreCase = true)
        }
    }

    val matchingRestaurants = when (selectedFilter) {
        "Mejor Evaluados" -> baseRestaurants.filter { it.rating >= 4.6 }.sortedByDescending { it.rating }
        "< 30 min"        -> baseRestaurants.filter {
            val firstNum = Regex("\\d+").find(it.deliveryTime)?.value?.toIntOrNull() ?: 30
            firstNum <= 25
        }
        "Ofertas"         -> baseRestaurants.filter { it.isOffer }
        else              -> baseRestaurants
    }

    // Filtrado real de platos/productos (también visible cuando se elige el chip "Platos" u "Ofertas")
    val matchingDishes = when {
        debouncedQuery.isNotBlank() -> dishes.filter {
            it.name.contains(debouncedQuery, ignoreCase = true) ||
            it.description.contains(debouncedQuery, ignoreCase = true) ||
            it.menuSection.contains(debouncedQuery, ignoreCase = true)
        }
        selectedFilter == "Platos" -> dishes
        selectedFilter == "Ofertas" -> dishes.filter { it.isOffer }
        else -> emptyList()
    }

    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("Filtrar búsqueda", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    searchFilters.forEach { f ->
                        val active = selectedFilter == f
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    productViewModel.selectFilterChip(f)
                                    showFilterDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = f,
                                fontFamily = HelveticaFontFamily,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp,
                                color = if (active) JagooGreen else JagooTextPrimary
                            )
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFilterDialog = false }) {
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
        JagooHeader(
            showSearchBar       = true,
            showAddressPill     = false,
            showGreeting        = false,
            searchQuery         = searchQuery,
            placeholderText     = "Busca negocios o productos...",
            onSearchQueryChange = { productViewModel.updateSearchQuery(it) },
            onFilterClick       = { showFilterDialog = true }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filtros interactivos
        LazyRow(
            contentPadding        = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier              = Modifier.fillMaxWidth()
        ) {
            items(searchFilters) { filter ->
                FilterChip(
                    text       = filter,
                    isSelected = selectedFilter == filter,
                    onClick    = { productViewModel.selectFilterChip(filter) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isDebouncing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
                    .semantics { contentDescription = "Buscando negocios y platos" },
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = JagooGreen, modifier = Modifier.padding(4.dp))
            }
            return@Column
        }

        val showDishesSection = matchingDishes.isNotEmpty() && selectedFilter != "Negocios"
        val showRestaurantsSection = selectedFilter != "Platos" && matchingRestaurants.isNotEmpty()

        if (!showDishesSection && !showRestaurantsSection && (debouncedQuery.isNotBlank() || selectedFilter != "Todos")) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(JagooGreenLight)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SearchOff,
                            contentDescription = null,
                            tint = JagooGreen,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (debouncedQuery.isNotBlank()) "Sin resultados para \"$debouncedQuery\""
                        else "No hay resultados con el filtro \"$selectedFilter\"",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = JagooTextPrimary
                    )
                    Text(
                        text       = "Intenta con otro término o limpia el filtro",
                        fontFamily = HelveticaFontFamily,
                        fontSize   = 13.sp,
                        color      = JagooTextMuted
                    )
                }
            }
            return@Column
        }

        LazyColumn(
            contentPadding        = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement   = Arrangement.spacedBy(14.dp),
            modifier              = Modifier.fillMaxSize()
        ) {
            // Explorar categorías cuando no hay búsqueda ni filtro de solo platos
            if (debouncedQuery.isBlank() && selectedFilter == "Todos" && categories.isNotEmpty()) {
                item {
                    Text(
                        text       = "Explorar categorías",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 16.sp,
                        color      = JagooTextPrimary,
                        modifier   = Modifier
                            .padding(top = 4.dp)
                            .semantics { heading() }
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categories) { category ->
                            CategoryItem(
                                category   = category,
                                isSelected = selectedCategory == category.name,
                                onClick    = { productViewModel.updateSearchQuery(category.name) }
                            )
                        }
                    }
                }
            }

            // Productos / Platos encontrados (con actualización reactiva de cantidad)
            if (showDishesSection) {
                item {
                    Text(
                        text       = "Productos (${matchingDishes.size})",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 16.sp,
                        color      = JagooGreen,
                        modifier   = Modifier.semantics { heading() }
                    )
                }
                items(matchingDishes, key = { it.id }) { dish ->
                    val qty = cartItems.filter { it.dish.id == dish.id }.sumOf { it.quantity }
                    DishCard(
                        dish             = dish,
                        quantityInCart   = qty,
                        onAddToCart      = { cartViewModel.addToCart(dish) },
                        onQuantityChange = { newQty -> cartViewModel.updateQuantity(dish.id, newQty) },
                        onClickDish      = { onNavigateToRestaurant(dish.restaurantId) }
                    )
                }
            }

            // Negocios
            if (showRestaurantsSection) {
                item {
                    Text(
                        text = if (debouncedQuery.isBlank() && selectedFilter == "Todos")
                            "Negocios destacados"
                        else
                            "Negocios (${matchingRestaurants.size})",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 16.sp,
                        color      = JagooTextPrimary,
                        modifier   = Modifier
                            .padding(top = 8.dp)
                            .semantics { heading() }
                    )
                }
                items(matchingRestaurants, key = { it.id }) { restaurant ->
                    RestaurantCard(
                        restaurant       = restaurant,
                        isFavorite       = favoriteIds.contains(restaurant.id),
                        onFavoriteToggle = { productViewModel.toggleFavorite(restaurant.id) },
                        onClick          = { onNavigateToRestaurant(restaurant.id) }
                    )
                }
            }
        }
    }
}
