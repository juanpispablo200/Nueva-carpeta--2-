package com.jagoo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.jagoo.app.data.Dish
import com.jagoo.app.ui.components.DishCard
import com.jagoo.app.ui.components.DishDetailDialog
import com.jagoo.app.ui.components.FilterChip
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooTextSecondary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.CartViewModel
import com.jagoo.app.viewmodel.ProductViewModel
import java.util.Locale

@Composable
fun RestaurantDetailScreen(
    restaurantId: String,
    productViewModel: ProductViewModel,
    cartViewModel: CartViewModel,
    onNavigateToCart: () -> Unit = {},
    onBackClick: () -> Unit
) {
    val restaurants by productViewModel.restaurants.collectAsState()
    val restaurant = restaurants.find { it.id == restaurantId } ?: productViewModel.getRestaurantById(restaurantId)
    val allDishes by productViewModel.dishes.collectAsState()
    val dishesLoading by productViewModel.dishesLoading.collectAsState()
    val dishes = remember(allDishes, restaurantId) {
        allDishes.filter { it.restaurantId == restaurantId }
    }

    LaunchedEffect(restaurantId) {
        if (restaurant == null) {
            productViewModel.retryLoad()
        }
        productViewModel.loadDishesForRestaurant(restaurantId)
    }

    val favoriteIds by productViewModel.favoriteRestaurantIds.collectAsState()
    val promotions by productViewModel.promotions.collectAsState()
    val activePromo = remember(promotions, restaurantId) {
        promotions.firstOrNull { it.restaurantId == restaurantId }
    }
    val cartItems by cartViewModel.cartItems.collectAsState()

    val isFav = favoriteIds.contains(restaurantId)

    // Mostrar todos los ítems del carrito (soporta compras en múltiples negocios)
    val cartItemCount = cartItems.sumOf { it.quantity }
    val cartSubtotal = cartItems.sumOf { it.totalPrice }

    var selectedSection by remember { mutableStateOf("Todos") }
    var selectedDishForDetail by remember { mutableStateOf<Dish?>(null) }
    var dishQuery by remember { mutableStateOf("") }
    var showPharmacyChat by remember { mutableStateOf(false) }

    if (showPharmacyChat && restaurant != null) {
        PharmacyChatScreen(
            restaurantId = restaurant.id,
            restaurantName = restaurant.name,
            productViewModel = productViewModel,
            onBackClick = { showPharmacyChat = false }
        )
        return
    }

    if (restaurant == null) {
        val isLoading by productViewModel.isLoading.collectAsState()
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(JagooBackground)
                .padding(JagooSpacing.xl)
        ) {
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(color = JagooGreen)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Cargando negocio…",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 14.sp,
                    color = JagooTextMuted
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Store,
                    contentDescription = null,
                    tint = JagooGreen,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "No se pudo cargar este negocio",
                    fontFamily = PoppinsFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = JagooTextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Verifica tu conexión a internet e intenta de nuevo.",
                    fontFamily = HelveticaFontFamily,
                    fontSize = 13.sp,
                    color = JagooTextMuted
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onBackClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        shape = PillShape
                    ) {
                        Text("Volver", color = JagooGreen, fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            productViewModel.retryLoad()
                            productViewModel.loadDishesForRestaurant(restaurantId)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = JagooGreen),
                        shape = PillShape
                    ) {
                        Text("Reintentar", color = Color.White, fontFamily = HelveticaFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    val menuSections = listOf("Todos", "Populares") + dishes.map { it.menuSection }.distinct()

    val sectionDishes = when (selectedSection) {
        "Todos" -> dishes
        "Populares" -> dishes.filter { it.isPopular }
        else -> dishes.filter { it.menuSection == selectedSection }
    }


    // Búsqueda dentro del negocio (nombre o descripción), sin distinguir tildes ni mayúsculas
    val filteredDishes = if (dishQuery.isBlank()) sectionDishes else sectionDishes.filter {
        it.name.contains(dishQuery.trim(), ignoreCase = true) ||
        it.description.contains(dishQuery.trim(), ignoreCase = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Portada superior con botón de regreso y botón favorito
            var coverState by remember(restaurant.coverUrl) {
                mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(JagooGreenLight)
            ) {
                if (coverState is AsyncImagePainter.State.Error || restaurant.coverUrl.isBlank()) {
                    Icon(
                        imageVector = Icons.Default.Store,
                        contentDescription = null,
                        tint = JagooTextMuted,
                        modifier = Modifier.size(44.dp)
                    )
                }
                AsyncImage(
                    model = restaurant.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onState = { coverState = it },
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                )

                // Botón regresar
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.2.dp, JagooInkBlack, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Regresar",
                        tint = JagooInkBlack,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Botón Favorito
                IconButton(
                    onClick = { productViewModel.toggleFavorite(restaurantId) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.2.dp, JagooInkBlack, CircleShape)
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFav) "Quitar ${restaurant.name} de favoritos" else "Agregar ${restaurant.name} a favoritos",
                        tint = if (isFav) JagooRed else JagooInkBlack,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Logo circular superpuesto
                var logoState by remember(restaurant.logoUrl) {
                    mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 16.dp, bottom = 12.dp)
                        .size(64.dp)
                        .align(Alignment.BottomStart)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(3.dp)
                ) {
                    if (logoState is AsyncImagePainter.State.Error || restaurant.logoUrl.isBlank()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(JagooGreenLight)
                        ) {
                            Text(
                                text = restaurant.name.take(1).uppercase(),
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = JagooGreen
                            )
                        }
                    }
                    AsyncImage(
                        model = restaurant.logoUrl,
                        contentDescription = restaurant.name,
                        contentScale = ContentScale.Crop,
                        onState = { logoState = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            // Info del Restaurante
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(JagooCardWhite)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = restaurant.name,
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = JagooTextPrimary,
                        modifier = Modifier.semantics { heading() }
                    )

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White,
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .semantics(mergeDescendants = true) {}
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Calificación",
                                tint = JagooYellow,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${restaurant.rating} (${restaurant.reviewCount})",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = JagooInkBlack
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = restaurant.description,
                    fontFamily = HelveticaFontFamily,
                    fontSize = 12.sp,
                    color = JagooTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (activePromo != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = if (activePromo.promoType == "free_delivery") Icons.Default.LocalShipping else Icons.Default.LocalOffer,
                                contentDescription = null,
                                tint = com.jagoo.app.ui.theme.JagooGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activePromo.promoType == "free_delivery") {
                                        if (activePromo.minOrder > 0.0) {
                                            "Envío gratis en pedidos desde $${String.format(Locale.US, "%.2f", activePromo.minOrder)}"
                                        } else {
                                            "¡Envío gratis en este negocio!"
                                        }
                                    } else {
                                        "${activePromo.title} (-${activePromo.discountPercent}%)"
                                    },
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = JagooInkBlack
                                )
                                Text(
                                    text = if (activePromo.minOrder > 0.0 && activePromo.promoType != "free_delivery") {
                                        "Aplica automáticamente desde $${String.format(Locale.US, "%.2f", activePromo.minOrder)} al confirmar."
                                    } else {
                                        "Se aplica automáticamente en el total de tu pedido."
                                    },
                                    fontFamily = HelveticaFontFamily,
                                    fontSize = 11.5.sp,
                                    color = JagooTextSecondary
                                )
                            }
                        }
                    }
                }

                if (restaurant.businessType.equals("farmacia", ignoreCase = true)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showPharmacyChat = true },
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(containerColor = JagooInkBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Pedir por chat con esta farmacia",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = "Tiempo",
                            tint = JagooInkBlack,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = restaurant.deliveryTime,
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = JagooInkBlack
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocalShipping,
                            contentDescription = "Envío",
                            tint = JagooInkBlack,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (restaurant.deliveryFee == 0.0) "Envío gratis" else "$${String.format(Locale.US, "%.2f", restaurant.deliveryFee).replace('.', ',')}",
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = JagooInkBlack
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Buscador minimalista tipo pill (sin bordes duros)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                OutlinedTextField(
                    value = dishQuery,
                    onValueChange = { dishQuery = it },
                    placeholder = {
                        Text(
                            "Buscar en ${restaurant.name}...",
                            fontFamily = HelveticaFontFamily,
                            fontSize = 13.sp,
                            color = JagooTextMuted
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = JagooInkBlack, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (dishQuery.isNotEmpty()) {
                            IconButton(onClick = { dishQuery = "" }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Borrar búsqueda", tint = JagooTextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            // Selector de secciones del menú en scroll horizontal
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(menuSections) { section ->
                    FilterChip(
                        text = section,
                        isSelected = selectedSection == section,
                        onClick = { selectedSection = section }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Lista de platos filtrados (con indicador de carga o estado vacío, nunca pantalla blanca)
            if (dishesLoading && dishes.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(32.dp)
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = JagooGreen)
                }
            } else if (filteredDishes.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(32.dp)
                ) {
                    Text(
                        text = if (dishQuery.isNotBlank()) "No encontramos productos con \"$dishQuery\""
                        else "Este negocio aún no tiene productos disponibles",
                        fontFamily = HelveticaFontFamily,
                        fontSize = 14.sp,
                        color = JagooTextMuted
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 4.dp,
                        bottom = if (cartItemCount > 0) 96.dp else 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredDishes, key = { it.id }) { dish ->
                        val qtyInCart = cartViewModel.getItemQuantity(dish.id)

                        DishCard(
                            dish = dish,
                            quantityInCart = qtyInCart,
                            onAddToCart = {
                                // Agregado directo en 1 toque, sin ventanas de recomendaciones
                                cartViewModel.addToCart(dish)
                            },
                            onQuantityChange = { newQty ->
                                cartViewModel.updateQuantity(dish.id, newQty)
                            },
                            onClickDish = {
                                cartViewModel.addToCart(dish)
                            }
                        )
                    }
                }
            }
        }

        // Barra Flotante Inferior de Ver Carrito si hay productos en el carrito (CTA principal amarillo #FFD600)
        if (cartItemCount > 0) {
            Surface(
                shadowElevation = 8.dp,
                color = Color.Transparent,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Button(
                    onClick = onNavigateToCart,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(JagooInkBlack)
                            ) {
                                Text(
                                    text = "$cartItemCount",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Ver mi carrito",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = JagooInkBlack
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", cartSubtotal).replace('.', ',')}",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = JagooInkBlack
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Ver Carrito",
                                tint = JagooInkBlack,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Botón flotante de chat (siempre visible al entrar a una farmacia)
        if (restaurant.businessType.equals("farmacia", ignoreCase = true)) {
            Surface(
                onClick = { showPharmacyChat = true },
                shape = PillShape,
                color = JagooGreen,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        end = 16.dp,
                        bottom = if (cartItemCount > 0) 92.dp else 18.dp
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Chatear con la farmacia",
                        tint = JagooYellow,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Chatear",
                        fontFamily = HelveticaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Diálogo de detalle del plato
    selectedDishForDetail?.let { dish ->
        DishDetailDialog(
            dish = dish,
            onDismiss = { selectedDishForDetail = null },
            onAddToCart = { selectedDish, options, notes, qty ->
                cartViewModel.addToCart(selectedDish, options, notes, qty)
            }
        )
    }
}
