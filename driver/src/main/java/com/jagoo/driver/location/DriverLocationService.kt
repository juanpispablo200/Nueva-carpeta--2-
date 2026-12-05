package com.jagoo.driver.location

import com.jagoo.driver.BuildConfig

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.jagoo.driver.data.remote.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class DriverLiveLocationUpsert(
    @SerialName("driver_id") val driverId: String,
    val lat: Double,
    val lng: Double,
    val heading: Double? = null
)

/**
 * Foreground Service que actualiza la ubicación del repartidor en Supabase
 * cada 5 segundos mientras tiene un pedido activo.
 *
 * Se inicia desde DriverRepartidorViewModel cuando el repartidor acepta un pedido
 * y se detiene cuando marca el pedido como entregado.
 */
class DriverLocationService : Service() {

    private val tag = "DriverLocationService"
    private val channelId = "jagoo_driver_location"
    private val notifId = 9001
    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)

    private lateinit var fusedClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var lastSentLocation: android.location.Location? = null
    private var lastSentAtMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        val hasFine = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            if (BuildConfig.DEBUG) Log.w(tag, "Sin permiso de ubicación; deteniendo servicio")
            stopSelf()
            return
        }
        createNotificationChannel()
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                0
            }
            ServiceCompat.startForeground(this, notifId, buildNotification(), fgsType)
        } catch (e: SecurityException) {
            if (BuildConfig.DEBUG) Log.w(tag, "No se pudo iniciar foreground service de ubicación", e)
            stopSelf()
            return
        }
        startLocationUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        locationCallback?.let { fusedClient.removeLocationUpdates(it) }
        job.cancel()
    }

    private fun startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            if (BuildConfig.DEBUG) Log.w(tag, "Operación fallida")
            stopSelf()
            return
        }

        val request = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            15_000L  // cada 15 segundos para ahorrar batería y datos
        )
            .setMinUpdateIntervalMillis(10_000L)
            .setWaitForAccurateLocation(false)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val now = System.currentTimeMillis()
                val prev = lastSentLocation
                val movedMeters = if (prev != null) prev.distanceTo(loc) else Float.MAX_VALUE
                if (prev == null || movedMeters >= 10f || now - lastSentAtMs >= 20_000L) {
                    lastSentLocation = loc
                    lastSentAtMs = now
                    publishLocation(loc.latitude, loc.longitude, if (loc.hasBearing()) loc.bearing.toDouble() else null)
                }
            }
        }

        fusedClient.requestLocationUpdates(
            request,
            locationCallback!!,
            Looper.getMainLooper()
        )
    }

    private fun publishLocation(lat: Double, lng: Double, heading: Double? = null) {
        scope.launch {
            var attempt = 0
            while (attempt < 2) {
                try {
                    val client = SupabaseClient.client
                    client.postgrest.rpc(
                        "update_driver_location",
                        buildJsonObject {
                            put("p_lat", lat)
                            put("p_lng", lng)
                        }
                    )
                    val uid = client.auth.currentUserOrNull()?.id
                    if (uid != null) {
                        runCatching {
                            client.from("driver_live_locations").upsert(
                                DriverLiveLocationUpsert(
                                    driverId = uid,
                                    lat = lat,
                                    lng = lng,
                                    heading = heading
                                )
                            )
                        }
                    }
                    return@launch
                } catch (e: Exception) {
                    attempt++
                    if (BuildConfig.DEBUG) Log.w(tag, "Reintentando envío de ubicación ($attempt/2)")
                    if (attempt < 2) kotlinx.coroutines.delay(1_500L)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            channelId,
            "Tracking de entrega",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Jagoo Driver está compartiendo tu ubicación" }

        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Jagoo Driver")
            .setContentText("Compartiendo ubicación con el cliente")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
}