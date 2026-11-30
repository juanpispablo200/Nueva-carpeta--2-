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
import androidx.compose.ui.Alignment
import androidx.core.content.ContextCompat
import androidx.compose.ui.Modifier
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
import com.jagoo.app.viewmodel.CartViewModel
import com.jagoo.app.viewmodel.ProductViewModel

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

    val primaryAddress = addresses.find { it.isPrimary }?.fullAddress ?: "Agrega tu dirección de entrega"
    val offerRestaurants = restaurants.filter { it.isOffer }
    val promotions by productViewModel.promotions.collectAsState()

    // ── Actualización automática de ubicación GPS al abrir la app ─────────────
    val context = LocalContext.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectGpsAddress(context) { addr ->
                if (!addr.isNullOrBlank()) {
                    productViewModel.updateCurrentGpsAddress(addr)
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
            detectGpsAddress(context) { addr ->
                if (!addr.isNullOrBlank()) {
                    productViewModel.updateCurrentGpsAddress(addr)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        // Header amarillo con buscador "¿Qué se te antoja hoy?" y dirección principal
        JagooHeader(
            showSearchBar = true,
            searchQuery = searchQuery,
            deliveryAddress = primaryAddress,
            placeholderText = "¿Qué se te antoja hoy?",
            onSearchQueryChange = { productViewModel.updateSearchQuery(it) },
            onAddressClick = onNavigateToAddresses
        )

        // Banner de modo sin conexión (si aún no hay error explícito arriba)
        if (!isOnline && loadError == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color(0xFFFFF8E1))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Sin conexión · Mostrando catálogo guardado",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = androidx.compose.ui.graphics.Color(0xFF795548)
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
                        fontFamily = PoppinsFontFamily,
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp)
        ) {
            // 1. 4 tarjetas blancas limpias (Comida, Tiendas, Farmacia, Licores)
            BusinessTypeTiles(
                selectedType = selectedType,
                onSelect = { productViewModel.selectType(it) }
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Categorías con "Ver todo >"
            if (selectedType == null || selectedType == "restaurante") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = JagooSpacing.md),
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
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = JagooGreen,
                        modifier = Modifier.clickable { onNavigateToCategory("Todos") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = JagooSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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

            // 3. Super Ofertas Flash (carrusel vibrante con contador regresivo)
            if (promotions.isNotEmpty()) {
                PromoBanner(promotions = promotions, onClick = onNavigateToRestaurant)
                Spacer(modifier = Modifier.height(22.dp))
            }

            // Seccion "Ofertas del día"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JagooSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalOffer,
                    contentDescription = null,
                    tint = JagooGreen,
                    modifier = Modifier.width(20.dp)
                )
                Text(
                    text = "Ofertas del día",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = JagooTextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = JagooSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(offerRestaurants) { restaurant ->
                    RestaurantCard(
                        restaurant = restaurant,
                        isFavorite = favoriteIds.contains(restaurant.id),
                        onFavoriteToggle = { productViewModel.toggleFavorite(restaurant.id) },
                        onClick = { onNavigateToRestaurant(restaurant.id) },
                        modifier = Modifier.width(280.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Sección "Restaurantes cerca de ti"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JagooSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = (com.jagoo.app.data.BusinessType.entries.firstOrNull { it.key == selectedType }?.label ?: "Negocios") + " cerca de ti",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = JagooTextPrimary,
                    modifier = Modifier.semantics { heading() }
                )

                Text(
                    text = "Ver todos",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = JagooGreen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(role = Role.Button, onClickLabel = "Ver todos los negocios") {
                            onNavigateToCategory("Todos")
                        }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JagooSpacing.md),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                restaurants.forEach { restaurant ->
                    RestaurantCard(
                        restaurant = restaurant,
                        isFavorite = favoriteIds.contains(restaurant.id),
                        onFavoriteToggle = { productViewModel.toggleFavorite(restaurant.id) },
                        onClick = { onNavigateToRestaurant(restaurant.id) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(JagooSpacing.md))
        }
    }
}
