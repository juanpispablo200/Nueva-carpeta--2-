package com.jagoo.driver.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jagoo.core.data.UserRole
import com.jagoo.driver.data.remote.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed class DriverAuthState {
    object Idle       : DriverAuthState()
    object Loading    : DriverAuthState()
    object Repartidor : DriverAuthState()
    data class Error(val message: String) : DriverAuthState()
    object LoggedOut  : DriverAuthState()
}

@Serializable
private data class DriverProfileRole(
    val role: String = UserRole.REPARTIDOR,
    @SerialName("is_active") val isActive: Boolean = true
)

class DriverAuthViewModel(application: Application) : AndroidViewModel(application) {

    private val supabase = SupabaseClient.client
    private val auth     = supabase.auth

    private val _state    = MutableStateFlow<DriverAuthState>(DriverAuthState.LoggedOut)
    val state: StateFlow<DriverAuthState> = _state.asStateFlow()

    private val _email    = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password.asStateFlow()

    fun onEmailChange(v: String)    { _email.value    = v }
    fun onPasswordChange(v: String) { _password.value = v }

    init { checkExistingSession() }

    private fun checkExistingSession() {
        viewModelScope.launch {
            _state.value = DriverAuthState.Loading
            try {
                withTimeout(5_000L) {
                    auth.awaitInitialization()
                }
                if (auth.currentSessionOrNull() == null) {
                    _state.value = DriverAuthState.LoggedOut
                    return@launch
                }
                try {
                    withTimeout(5_000L) {
                        auth.refreshCurrentSession()
                    }
                } catch (_: Exception) {}
                resolveDriverRole(isResumeCheck = true)
            } catch (_: Exception) {
                if (auth.currentUserOrNull() != null) {
                    _state.value = DriverAuthState.Repartidor
                } else {
                    _state.value = DriverAuthState.LoggedOut
                }
            }
        }
    }

    fun validateSessionOnResume() {
        if (auth.currentUserOrNull() == null) return
        viewModelScope.launch {
            try {
                withTimeout(5_000L) {
                    auth.refreshCurrentSession()
                }
            } catch (_: Exception) {}
            resolveDriverRole(isResumeCheck = true)
        }
    }

    fun login() {
        if (_email.value.isBlank() || _password.value.isBlank()) {
            _state.value = DriverAuthState.Error("Ingresa tu email y contraseña de repartidor")
            return
        }
        viewModelScope.launch {
            _state.value = DriverAuthState.Loading
            try {
                withTimeout(10_000L) {
                    auth.signInWith(Email) {
                        email    = _email.value.trim()
                        password = _password.value
                    }
                }
                resolveDriverRole()
            } catch (e: TimeoutCancellationException) {
                _state.value = DriverAuthState.Error("Sin conexión. Verifica tu internet")
            } catch (e: Exception) {
                _state.value = DriverAuthState.Error(friendlyError(e))
            }
        }
    }

    // ── Crear / Registrar Repartidor en Supabase ─────────────────────────────
    fun registerDriver(
        fullName: String = "",
        phone: String = "",
        vehicleType: String = "moto",
        plate: String = ""
    ) {
        val cleanName  = fullName.trim()
        val cleanPhone = phone.trim()
        val cleanEmail = _email.value.trim()
        val cleanPass  = _password.value
        val cleanPlate = plate.trim().uppercase()

        if (cleanName.length < 3) {
            _state.value = DriverAuthState.Error("Ingresa tu nombre completo (mínimo 3 caracteres)")
            return
        }
        val normalizedPhone = com.jagoo.driver.util.PhoneRules.dialable(cleanPhone)
        if (cleanPhone.isNotBlank() && normalizedPhone == null) {
            _state.value = DriverAuthState.Error("Ingresa un número celular válido (ej. 0991234567)")
            return
        }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            _state.value = DriverAuthState.Error("Ingresa un correo electrónico válido")
            return
        }
        if (cleanPass.length < 6) {
            _state.value = DriverAuthState.Error("La contraseña debe tener al menos 6 caracteres")
            return
        }
        viewModelScope.launch {
            _state.value = DriverAuthState.Loading
            try {
                withTimeout(12_000L) {
                    auth.signUpWith(Email) {
                        email    = cleanEmail
                        password = cleanPass
                        data     = kotlinx.serialization.json.buildJsonObject {
                            put("full_name", kotlinx.serialization.json.JsonPrimitive(cleanName))
                            put("phone", kotlinx.serialization.json.JsonPrimitive(normalizedPhone ?: cleanPhone))
                            put("role", kotlinx.serialization.json.JsonPrimitive("repartidor"))
                            put("vehicle_type", kotlinx.serialization.json.JsonPrimitive(vehicleType.lowercase().ifBlank { "moto" }))
                            if (cleanPlate.isNotBlank()) {
                                put("plate", kotlinx.serialization.json.JsonPrimitive(cleanPlate))
                            }
                        }
                    }
                }
                // Si Supabase no inició sesión automáticamente tras signUp, iniciar sesión
                if (auth.currentSessionOrNull() == null) {
                    try {
                        withTimeout(10_000L) {
                            auth.signInWith(Email) {
                                email    = cleanEmail
                                password = cleanPass
                            }
                        }
                    } catch (_: Exception) {}
                }

                if (auth.currentUserOrNull() == null) {
                    _state.value = DriverAuthState.Error("Cuenta creada. Revisa tu correo para confirmarla e inicia sesión.")
                    return@launch
                }

                // Esperar brevemente al trigger handle_new_user si aún está creando el perfil
                var resolved = false
                for (attempt in 0..2) {
                    val userId = auth.currentUserOrNull()?.id ?: break
                    val hasProfile = try {
                        withTimeout(5_000L) {
                            supabase.from("profiles")
                                .select { filter { eq("id", userId) } }
                                .decodeSingleOrNull<DriverProfileRole>()
                        } != null
                    } catch (_: Exception) { false }
                    if (hasProfile) {
                        resolved = true
                        break
                    }
                    kotlinx.coroutines.delay(500L)
                }

                if (resolved || auth.currentUserOrNull() != null) {
                    resolveDriverRole()
                }
            } catch (e: TimeoutCancellationException) {
                _state.value = DriverAuthState.Error("Sin conexión. Verifica tu internet")
            } catch (e: Exception) {
                _state.value = DriverAuthState.Error(friendlyError(e))
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            try { auth.signOut() } catch (_: Exception) {}
            _state.value    = DriverAuthState.LoggedOut
            _email.value    = ""
            _password.value = ""
        }
    }

    private suspend fun resolveDriverRole(isResumeCheck: Boolean = false) {
        val userId = auth.currentUserOrNull()?.id ?: run {
            _state.value = DriverAuthState.LoggedOut
            return
        }
        try {
            val profile = withTimeout(8_000L) {
                supabase.from("profiles")
                    .select { filter { eq("id", userId) } }
                    .decodeSingle<DriverProfileRole>()
            }

            if (!profile.isActive) {
                try { auth.signOut() } catch (_: Exception) {}
                _state.value = DriverAuthState.Error("Tu cuenta de repartidor ha sido desactivada")
                return
            }

            if (profile.role != UserRole.REPARTIDOR) {
                try { auth.signOut() } catch (_: Exception) {}
                _state.value = DriverAuthState.Error("Acceso exclusivo para repartidores Jagoo")
                return
            }

            com.jagoo.driver.notifications.DriverFcmTokenSync.syncIfLoggedIn(getApplication())
            _state.value = DriverAuthState.Repartidor
        } catch (e: Exception) {
            // Solo conservar sesión si ya estaba validada en pantalla (resume con señal débil)
            if (isResumeCheck && _state.value is DriverAuthState.Repartidor && auth.currentUserOrNull() != null) {
                return
            }
            // Fail-closed: nunca conceder rol sin verificar profiles (rol e is_active)
            _state.value = DriverAuthState.Error(
                if (auth.currentUserOrNull() != null)
                    "No se pudo verificar tu cuenta de repartidor. Revisa tu conexión e intenta de nuevo."
                else
                    friendlyError(e)
            )
        }
    }

    fun clearError() { _state.value = DriverAuthState.LoggedOut }

    fun resetPassword(emailAddress: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        if (emailAddress.isBlank()) {
            onError("Ingresa tu correo")
            return
        }
        viewModelScope.launch {
            try {
                auth.resetPasswordForEmail(emailAddress.trim())
                onSuccess()
            } catch (e: Exception) {
                onError("No se pudo enviar el correo. Verifica tu email e intenta de nuevo.")
            }
        }
    }

    private fun friendlyError(e: Exception): String {
        val msg = e.message?.lowercase() ?: ""
        return when {
            msg.contains("invalid login credentials") ||
            msg.contains("invalid login")            -> "Correo o contraseña incorrectos."
            msg.contains("email not confirmed")      -> "Tu correo aún no ha sido confirmado. Revisa tu bandeja de entrada o contacta al administrador."
            msg.contains("already registered") ||
            msg.contains("already in use")          -> "Este correo ya está registrado."
            msg.contains("user not found")           -> "Cuenta no encontrada. Solicita tu alta al administrador de Jagoo."
            msg.contains("network") ||
            msg.contains("unable to resolve") ||
            msg.contains("timeout") ||
            msg.contains("connection")              -> "Sin conexión a internet"
            else                                     -> e.message ?: "Credenciales incorrectas o error de conexión"
        }
    }
}
