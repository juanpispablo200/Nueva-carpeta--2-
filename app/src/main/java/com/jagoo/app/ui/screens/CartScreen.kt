package com.jagoo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.app.ui.components.JagooHeader
import com.jagoo.app.ui.components.SwipeToDeleteItem
import com.jagoo.app.ui.theme.CouponShape
import com.jagoo.app.ui.theme.JagooBackground
import com.jagoo.app.ui.theme.JagooCardWhite
import com.jagoo.app.ui.theme.JagooDivider
import com.jagoo.app.ui.theme.JagooGreen
import com.jagoo.app.ui.theme.JagooGreenLight
import com.jagoo.app.ui.theme.JagooInkBlack
import com.jagoo.app.ui.theme.JagooRed
import com.jagoo.app.ui.theme.JagooSpacing
import com.jagoo.app.ui.theme.JagooTextMuted
import com.jagoo.app.ui.theme.JagooTextPrimary
import com.jagoo.app.ui.theme.JagooYellow
import com.jagoo.app.ui.theme.PillShape
import com.jagoo.app.ui.theme.PoppinsFontFamily
import com.jagoo.app.ui.theme.HelveticaFontFamily
import com.jagoo.app.viewmodel.CartViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import java.util.Locale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

@Composable
fun CartScreen(
    cartViewModel: CartViewModel,
    onContinueClick: () -> Unit,
    onExploreClick: () -> Unit = onContinueClick,
    onSelectCategory: (String) -> Unit = { onExploreClick() }
) {
    val cartItems by cartViewModel.cartItems.collectAsState()

    val restaurantName = cartViewModel.currentRestaurantName ?: "Negocio"
    val promo by cartViewModel.promo.collectAsState()
    val storePromos by cartViewModel.storePromos.collectAsState()
    val subtotal = cartViewModel.getSubtotal()
    val promoDiscount = cartViewModel.promoDiscount()
    val isFreeDelivery = cartViewModel.isFreeDeliveryApplied()
    val promoMissing = cartViewModel.promoMissingAmount()
    val total = cartViewModel.getTotal()
    val deliveryFee = cartViewModel.effectiveDeliveryFee()
    val baseDeliveryFee = cartViewModel.deliveryFee
    LaunchedEffect(cartItems) {
        cartViewModel.refreshPromo()
        if (cartItems.isNotEmpty()) {
            cartViewModel.loadCheckoutConfig()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JagooBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tu Carrito",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = JagooInkBlack,
                        modifier = Modifier
                            .padding(vertical = JagooSpacing.sm)
                            .semantics { heading() }
                    )

                    if (cartItems.isNotEmpty()) {
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White,
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Restaurant,
                                    contentDescription = "Negocio",
                                    tint = JagooGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = restaurantName,
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = JagooInkBlack
                                )
                            }
                        }
                    }
                }

                if (cartItems.isEmpty()) {
                    EmptyCartState(
                        onStartShopping = onExploreClick,
                        onSelectCategory = onSelectCategory
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(cartItems) { index, cartItem ->
                            val isDemoDelete = index == 1

                            SwipeToDeleteItem(
                                cartItem = cartItem,
                                showDeleteButton = isDemoDelete,
                                onQuantityChange = { newQty ->
                                    cartViewModel.updateQuantity(cartItem.dish.id, newQty)
                                },
                                onDelete = {
                                    cartViewModel.removeItem(cartItem.dish.id)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(JagooSpacing.lg))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(JagooSpacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Subtotal",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = JagooTextPrimary
                            )
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", subtotal).replace('.', ',')}",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = JagooTextPrimary
                            )
                        }

                        if (promoDiscount > 0) {
                            val pctText = promo?.discountPercent?.takeIf { it > 0 }?.let { " (-$it%)" } ?: ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Promoción$pctText",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = JagooGreen
                                )
                                Text(
                                    text = "-$${String.format(Locale.US, "%.2f", promoDiscount).replace('.', ',')}",
                                    fontFamily = HelveticaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = JagooGreen
                                )
                            }
                        }
                        if (promoMissing != null) {
                            Text(
                                text = "Agrega $${String.format(Locale.US, "%.2f", promoMissing.second)} más para activar ${promoMissing.first}",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = JagooGreen
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isFreeDelivery) "Envío del negocio (Promoción)" else "Envío del negocio",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = if (isFreeDelivery) JagooGreen else JagooTextPrimary
                            )
                            Text(
                                text = if (isFreeDelivery) "GRATIS" else "$${String.format(Locale.US, "%.2f", deliveryFee).replace('.', ',')}",
                                fontFamily = HelveticaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isFreeDelivery) JagooGreen else JagooTextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(JagooSpacing.xs))
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = JagooDivider
                        )
                        Spacer(modifier = Modifier.height(JagooSpacing.xs))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total a pagar",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = JagooInkBlack
                            )
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", total).replace('.', ',')}",
                                fontFamily = PoppinsFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = JagooInkBlack
                            )
                        }
                    }
                }
            }

            if (cartItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(JagooSpacing.md))

                val haptic = LocalHapticFeedback.current
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onContinueClick()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "Continuar al Pago",
                        fontFamily = PoppinsFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = JagooInkBlack
                    )
                }
            }
        }
    }

}

@Composable
private fun EmptyCartState(
    onStartShopping: () -> Unit,
    onSelectCategory: (String) -> Unit
) {
    val quickCats = listOf(
        Triple("restaurante", "Comida", Icons.Default.Restaurant),
        Triple("tienda", "Tiendas", Icons.Default.ShoppingCart),
        Triple("farmacia", "Farmacia", Icons.Default.CheckCircle),
        Triple("licoreria", "Licores", Icons.Default.LocalOffer)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .background(JagooGreenLight)
                .border(1.2.dp, JagooInkBlack, CircleShape)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(JagooYellow)
                    .border(1.dp, JagooInkBlack, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.ShoppingCart,
                    contentDescription = "Carrito vacío",
                    tint = JagooInkBlack,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Tu carrito está vacío",
            fontFamily = PoppinsFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = JagooTextPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "¿Qué tal si agregamos algo delicioso?\nExplora tus negocios favoritos y encuentra tus productos preferidos",
            fontFamily = HelveticaFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            color = JagooTextMuted,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onStartShopping,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = JagooYellow),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = "Explorar tiendas y restaurantes ↗",
                fontFamily = PoppinsFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = JagooInkBlack
            )
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = "Explorar por categoría",
            fontFamily = PoppinsFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = JagooTextPrimary,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        androidx.compose.foundation.lazy.LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(quickCats.size) { idx ->
                val (key, label, icon) = quickCats[idx]
                androidx.compose.material3.Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White,
                    shadowElevation = 3.dp,
                    modifier = Modifier.clickable { onSelectCategory(key) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(JagooGreen.copy(alpha = 0.12f))
                        ) {
                            Icon(icon, contentDescription = null, tint = JagooGreen, modifier = Modifier.size(15.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            fontFamily = HelveticaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = JagooInkBlack
                        )
                    }
                }
            }
        }
    }
}
