package com.jagoo.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jagoo.app.navigation.NavGraph
import com.jagoo.app.navigation.Screen
import com.jagoo.app.notifications.JagooNotificationManager
import com.jagoo.app.ui.components.JagooBottomBar
import com.jagoo.app.ui.theme.JagooTheme
import com.jagoo.app.viewmodel.AuthState
import com.jagoo.app.ui.components.CartDialogs
import com.jagoo.app.viewmodel.AuthViewModel
import com.jagoo.app.viewmodel.CartViewModel
import com.jagoo.app.viewmodel.ProductViewModel
import com.jagoo.app.viewmodel.RatingViewModel
import com.jagoo.app.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {

    private val authViewModel:     AuthViewModel     by viewModels()
    private val productViewModel:  ProductViewModel  by viewModels()
    private val cartViewModel:     CartViewModel     by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val ratingViewModel:   RatingViewModel   by viewModels()

    // Solicitar permiso de notificaciones en Android 13+
    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Silencioso — el usuario puede denegarlas */ }

    private var pendingOrderId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JagooNotificationManager.createChannels(this)
        requestNotificationPermissionIfNeeded()

        pendingOrderId = extractOrderId(intent)

        setContent {
            JagooTheme {
                val navController = rememberNavController()
                val authState by authViewModel.state.collectAsState()

                LaunchedEffect(authState) {
                    if (authState is AuthState.Customer) {
                        cartViewModel.restoreActiveOrderIfNeeded()
                        cartViewModel.loadRatedOrderIds()
                        productViewModel.loadAddressesFromSupabase()
                        productViewModel.loadPromotions()
                    }
                    if (authState is AuthState.Error &&
                        (authState as AuthState.Error).message.contains("desactivada")) {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }

                // Observador global de pedido en curso (efectivo y transferencia):
                // dispara calificación al entregarse y ventana emergente al cancelarse desde cualquier pantalla.
                val trackedActiveOrder by cartViewModel.activeOrder.collectAsState()
                val pendingRatingOrder by cartViewModel.pendingRatingOrder.collectAsState()
                val cancelledOrderAlert by cartViewModel.cancelledOrderAlert.collectAsState()

                LaunchedEffect(authState, trackedActiveOrder?.id) {
                    if (authState !is AuthState.Customer) return@LaunchedEffect
                    while (true) {
                        cartViewModel.checkTrackedOrderNow()
                        kotlinx.coroutines.delay(8_000L)
                    }
                }

                // Esperar a que termine la verificación de sesión guardada antes de montar NavGraph
                if (authState is AuthState.Loading) {
                    androidx.compose.foundation.layout.Box(
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = com.jagoo.app.ui.theme.JagooGreen
                        )
                    }
                    return@JagooTheme
                }

                val startDestination = when (authState) {
                    is AuthState.Customer -> Screen.Home.route
                    else                  -> Screen.Login.route
                }

                // Si hay pedido pendiente (toque en notificación o deep link), ir al tracking
                LaunchedEffect(authState, pendingOrderId) {
                    if (authState is AuthState.Customer && pendingOrderId != null) {
                        navController.navigate(Screen.Orders.route) {
                            popUpTo(Screen.Home.route) { inclusive = false }
                        }
                        pendingOrderId = null
                    }
                }

                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                // Navegar automáticamente a RatingScreen al entregarse cualquier pedido (efectivo o transferencia)
                LaunchedEffect(pendingRatingOrder?.id, currentRoute) {
                    val toRate = pendingRatingOrder ?: return@LaunchedEffect
                    if (currentRoute?.startsWith(Screen.Rating.route.substringBefore("{")) == true) {
                        cartViewModel.consumePendingRatingOrder()
                        return@LaunchedEffect
                    }
                    cartViewModel.consumePendingRatingOrder()
                    navController.navigate(
                        Screen.Rating.createRoute(
                            orderId = toRate.id,
                            restaurantName = toRate.restaurantName,
                            courierName = toRate.courier?.name ?: ""
                        )
                    )
                }

                val routesWithoutBottomBar = setOf(
                    Screen.Login.route,
                    Screen.Register.route,
                    Screen.RestaurantDetail.route,
                    Screen.Category.route,
                    Screen.OrderHistory.route,
                    Screen.Addresses.route,
                    Screen.PaymentInstructions.route,
                    Screen.Rating.route,
                    Screen.Checkout.route
                )

                val showBottomBar = currentRoute != null &&
                    routesWithoutBottomBar.none {
                        currentRoute.startsWith(it.substringBefore("{"))
                    }

                val cartItems by cartViewModel.cartItems.collectAsState()
                val cartItemCount = cartItems.sumOf { it.quantity }

                Scaffold(
                    bottomBar = {
                        if (showBottomBar) {
                            JagooBottomBar(
                                currentRoute  = currentRoute,
                                cartItemCount = cartItemCount,
                                onNavigate    = { route ->
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState    = true
                                    }
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
                        NavGraph(
                            navController     = navController,
                            authViewModel     = authViewModel,
                            productViewModel  = productViewModel,
                            cartViewModel     = cartViewModel,
                            settingsViewModel = settingsViewModel,
                            ratingViewModel   = ratingViewModel,
                            startDestination  = startDestination,
                            modifier          = Modifier.padding(innerPadding)
                        )
                        com.jagoo.app.ui.components.NetworkStatusBanner(
                            modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter)
                        )
                    }
                    // Avisos de "un pedido por negocio" y de edad (+18) desde cualquier pantalla
                    CartDialogs(cartViewModel)

                    // Ventana emergente cuando el restaurante cancela o no puede preparar el pedido
                    cancelledOrderAlert?.let { cancelled ->
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { cartViewModel.dismissCancelledOrderAlert(cancelled.id) },
                            containerColor = androidx.compose.ui.graphics.Color.White,
                            title = {
                                androidx.compose.material3.Text(
                                    text = "Pedido cancelado",
                                    fontFamily = com.jagoo.app.ui.theme.PoppinsFontFamily,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    color = com.jagoo.app.ui.theme.JagooGreen
                                )
                            },
                            text = {
                                androidx.compose.material3.Text(
                                    text = "Lo sentimos, esta vez no pudimos atender su pedido. El restaurante canceló o no pudo prepararlo. ¡Para la próxima será! Gracias por confiar en nosotros.",
                                    fontFamily = com.jagoo.app.ui.theme.HelveticaFontFamily,
                                    color = com.jagoo.app.ui.theme.JagooTextPrimary
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.Button(
                                    onClick = { cartViewModel.dismissCancelledOrderAlert(cancelled.id) },
                                    shape = com.jagoo.app.ui.theme.PillShape,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = com.jagoo.app.ui.theme.JagooGreen
                                    )
                                ) {
                                    androidx.compose.material3.Text(
                                        text = "Entendido",
                                        fontFamily = com.jagoo.app.ui.theme.HelveticaFontFamily,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = androidx.compose.ui.graphics.Color.White
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Llega cuando la app ya está abierta y el usuario toca la notificación
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingOrderId = extractOrderId(intent)
    }

    // Soporta el extra de la notificación push y el deep link jagoo://order/{orderId}
    private fun extractOrderId(intent: Intent?): String? {
        intent ?: return null
        intent.getStringExtra("navigate_to_order")?.takeIf { it.isNotBlank() }?.let { return it }
        intent.getStringExtra("order_id")?.takeIf { it.isNotBlank() }?.let { return it }
        val uri = intent.data ?: return null
        return if (uri.scheme == "jagoo" && uri.host == "order") uri.lastPathSegment else null
    }

    override fun onResume() {
        super.onResume()
        authViewModel.validateSessionOnResume()
        if (authViewModel.state.value is AuthState.Customer) {
            cartViewModel.checkTrackedOrderNow()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
