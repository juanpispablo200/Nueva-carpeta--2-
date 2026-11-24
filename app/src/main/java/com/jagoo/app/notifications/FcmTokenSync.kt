package com.jagoo.app.notifications

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.jagoo.app.BuildConfig
import com.jagoo.app.data.remote.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Sincroniza el token FCM del dispositivo con `profiles.fcm_token`.
 * Si el token rota antes del inicio de sesión, lo guarda localmente y lo sube
 * apenas el usuario se autentica.
 */
object FcmTokenSync {

    private const val TAG = "JagooFcmSync"
    private const val PREFS = "jagoo_fcm_prefs"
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
            if (BuildConfig.DEBUG) Log.w(TAG, "FirebaseMessaging no disponible en este dispositivo", e)
        }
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
                if (BuildConfig.DEBUG) Log.w(TAG, "No se pudo guardar el token FCM", e)
            }
        }
    }
}
