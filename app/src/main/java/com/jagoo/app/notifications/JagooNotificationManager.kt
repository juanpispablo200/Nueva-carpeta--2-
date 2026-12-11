package com.jagoo.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.jagoo.app.MainActivity

object JagooNotificationManager {

    // Canal para actualizaciones de estado del pedido
    const val CHANNEL_ORDER = "jagoo_order_status"
    // Canal prioritario cuando el repartidor está en camino o por llegar
    const val CHANNEL_DELIVERY = "jagoo_delivery_live"
    // Canal para promociones (baja prioridad)
    const val CHANNEL_PROMO = "jagoo_promos"

    private const val BRAND_GREEN = 0xFF00AF57.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ORDER,
                "Estado del pedido",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Actualizaciones de tu pedido: confirmado, preparando, pago verificado"
                enableVibration(true)
                setSound(soundUri, audioAttrs)
            }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_DELIVERY,
                "Seguimiento en ruta",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos cuando el repartidor sale en camino o está cerca de tu dirección"
                enableVibration(true)
                setSound(soundUri, audioAttrs)
            }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROMO,
                "Promociones",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Ofertas y descuentos de Jagoo" }
        )
    }

    fun showOrderNotification(context: Context, title: String, body: String, orderId: String? = null) {
        showNotification(
            context = context,
            channelId = CHANNEL_ORDER,
            category = NotificationCompat.CATEGORY_STATUS,
            priority = NotificationCompat.PRIORITY_HIGH,
            title = title,
            body = body,
            orderId = orderId,
            actionLabel = if (orderId != null) "Ver pedido" else null
        )
    }

    fun showDeliveryNotification(context: Context, title: String, body: String, orderId: String? = null) {
        showNotification(
            context = context,
            channelId = CHANNEL_DELIVERY,
            category = NotificationCompat.CATEGORY_TRANSPORT,
            priority = NotificationCompat.PRIORITY_HIGH,
            title = title,
            body = body,
            orderId = orderId,
            actionLabel = if (orderId != null) "Seguir en mapa" else null
        )
    }

    fun showPromoNotification(context: Context, title: String, body: String) {
        showNotification(
            context = context,
            channelId = CHANNEL_PROMO,
            category = NotificationCompat.CATEGORY_PROMO,
            priority = NotificationCompat.PRIORITY_LOW,
            title = title,
            body = body,
            orderId = null,
            actionLabel = null
        )
    }

    private fun showNotification(
        context: Context,
        channelId: String,
        category: String,
        priority: Int,
        title: String,
        body: String,
        orderId: String?,
        actionLabel: String?
    ) {
        createChannels(context)
        val requestCode = orderId?.hashCode() ?: title.hashCode()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (orderId != null) putExtra("navigate_to_order", orderId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setColor(BRAND_GREEN)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(category)
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (priority >= NotificationCompat.PRIORITY_HIGH) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        }
        if (!actionLabel.isNullOrBlank()) {
            builder.addAction(0, actionLabel, pendingIntent)
        }

        val notifId = if (orderId != null) orderId.hashCode() else (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, builder.build())
    }
}
