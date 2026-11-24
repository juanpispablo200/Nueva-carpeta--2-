package com.jagoo.app.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Recibe notificaciones push de Firebase Cloud Messaging y las enruta
 * al canal correspondiente según `data["type"]`.
 */
class JagooFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val type = data["type"] ?: "order_status"
        val title = data["title"] ?: message.notification?.title ?: "Jagoo"
        val body = data["body"] ?: message.notification?.body ?: ""
        val orderId = data["order_id"]

        when (type) {
            "courier_arriving", "delivery" ->
                JagooNotificationManager.showDeliveryNotification(this, title, body, orderId)
            "order_status", "payment_verified" ->
                JagooNotificationManager.showOrderNotification(this, title, body, orderId)
            "promo" ->
                JagooNotificationManager.showPromoNotification(this, title, body)
            else ->
                JagooNotificationManager.showOrderNotification(this, title, body, orderId)
        }
    }

    override fun onNewToken(token: String) {
        FcmTokenSync.onTokenRotated(applicationContext, token)
    }
}
