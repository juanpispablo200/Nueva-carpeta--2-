package com.jagoo.driver.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jagoo.driver.ui.theme.PoppinsFontFamily
import com.jagoo.driver.ui.theme.HelveticaFontFamily

@Composable
fun DriverNetworkBanner(
    pendingSyncCount: Int,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isOnline by remember { mutableStateOf(checkDriverOnline(context)) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !isOnline
                isOnline = true
                if (wasOffline) onReconnect()
            }
            override fun onLost(network: Network) {
                isOnline = checkDriverOnline(context)
            }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val nowOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val wasOffline = !isOnline
                isOnline = nowOnline
                if (wasOffline && nowOnline) onReconnect()
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }

    val show = !isOnline || pendingSyncCount > 0
    AnimatedVisibility(visible = show, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (!isOnline) Color(0xFFF59E0B) else Color(0xFF0B4624))
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (!isOnline) Icons.Rounded.WifiOff else Icons.Rounded.Sync,
                contentDescription = null,
                tint = if (!isOnline) Color(0xFF082A1A) else Color(0xFFFFD600),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    !isOnline && pendingSyncCount > 0 -> "Sin señal · $pendingSyncCount cambio(s) en cola (se enviarán al reconectar)"
                    !isOnline -> "Sin señal · Reconectando automáticamente..."
                    else -> "Sincronizando $pendingSyncCount cambio(s) pendiente(s)..."
                },
                fontFamily = HelveticaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = if (!isOnline) Color(0xFF082A1A) else Color.White
            )
        }
    }
}

private fun checkDriverOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
