package com.jagoo.driver.notifications

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.jagoo.driver.BuildConfig
import com.jagoo.driver.data.remote.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Sincroniza el token FCM del repartidor con `profiles.fcm_token` al rotar o al iniciar sesión.
 */
object DriverFcmTokenSync {

    private const val TAG = "DriverFcmSync"
    private const val PREFS = "jagoo_driver_fcm_prefs"
    private const val KEY_TOKEN = "pending_fcm_token"
    private const val KEY_SYNCED_USER = "synced_user_id"

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun onTokenRotated(context: Context, token: String) {
        if (token.isBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOKEN, token)
            .remove(KEY_SYNCED_USER)
            .apply()
        uploadIfAuthenticated(context, token)
    }

    fun syncIfLoggedIn(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_TOKEN, null)
        if (!cached.isNullOrBlank()) {
            uploadIfAuthenticated(context, cached)
        }
        try {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    val existing = prefs.getString(KEY_TOKEN, null)
                    val userId = SupabaseClient.client.auth.currentUserOrNull()?.id
                    val syncedUser = prefs.getString(KEY_SYNCED_USER, null)
                    if (token != existing || (userId != null && syncedUser != userId)) {
                        onTokenRotated(context, token)
                    }
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "FirebaseMessaging no disponible", e)
        }
    }

    fun clearOnSignOut(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SYNCED_USER)
            .apply()
    }

    private fun uploadIfAuthenticated(context: Context, token: String) {
        scope.launch {
            try {
                val userId = SupabaseClient.client.auth.currentUserOrNull()?.id ?: return@launch
                SupabaseClient.client
                    .from("profiles")
                    .update({ set("fcm_token", token) }) {
                        filter { eq("id", userId) }
                    }
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_TOKEN, token)
                    .putString(KEY_SYNCED_USER, userId)
                    .apply()
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "No se pudo guardar token FCM del repartidor", e)
            }
        }
    }
}
