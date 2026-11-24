package com.jagoo.driver.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Recibe notificaciones push para el repartidor y sincroniza tokens FCM.
 */
class DriverFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = data["title"] ?: message.notification?.title ?: "Jagoo Driver"
        val body = data["body"] ?: message.notification?.body ?: ""
        val orderId = data["order_id"]

        DriverNotificationManager.showNewOrderNotification(this, title, body, orderId)
    }

    override fun onNewToken(token: String) {
        DriverFcmTokenSync.onTokenRotated(applicationContext, token)
    }
}
