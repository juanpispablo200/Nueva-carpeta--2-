package com.jagoo.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jagoo.app.data.EcuadorCedulaValidator
import com.jagoo.core.data.UserRole
import com.jagoo.app.data.remote.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.OTP
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed class AuthState {
    object Idle       : AuthState()
    object Loading    : AuthState()
    object Customer   : AuthState()
    /** Cuenta creada; falta confirmar el correo antes de poder entrar. */
    data class ConfirmEmail(val email: String) : AuthState()
    data class WrongRole(val role: String) : AuthState()
    data class Error(val message: String)  : AuthState()
    object LoggedOut  : AuthState()
}

sealed class DeleteAccountState {
    object Idle    : DeleteAccountState()
    object Loading : DeleteAccountState()
    object Done    : DeleteAccountState()
    data class Error(val message: String) : DeleteAccountState()
}

@Serializable
private data class OrderStatusRow(val status: String = "")

@Serializable
private data class ProfileRole(
    val role: String = UserRole.CUSTOMER,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("full_name") val fullName: String = "",
    val phone: String = ""
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val supabase = SupabaseClient.client
    private val auth     = supabase.auth

    private val _state    = MutableStateFlow<AuthState>(AuthState.LoggedOut)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private val _email    = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password.asStateFlow()

    private val _fullName = MutableStateFlow("")
    val fullName: StateFlow<String> = _fullName.asStateFlow()

    companion object {
        const val POLICY_VERSION = "2026-12-v1"
    }

    private val _phone = MutableStateFlow("")
    val phone: StateFlow<String> = _phone.asStateFlow()

    private val _cedula = MutableStateFlow("")
    val cedula: StateFlow<String> = _cedula.asStateFlow()

    private val _birthDate = MutableStateFlow("")
    val birthDate: StateFlow<String> = _birthDate.asStateFlow()

    private val _cedulaPhotoBytes = MutableStateFlow<ByteArray?>(null)
    val cedulaPhotoBytes: StateFlow<ByteArray?> = _cedulaPhotoBytes.asStateFlow()

    fun onCedulaPhotoChange(bytes: ByteArray?) { _cedulaPhotoBytes.value = bytes }

    private val _termsAccepted = MutableStateFlow(false)
    val termsAccepted: StateFlow<Boolean> = _termsAccepted.asStateFlow()

    private val _phoneOtpSent = MutableStateFlow(false)
    val phoneOtpSent: StateFlow<Boolean> = _phoneOtpSent.asStateFlow()

    private val _phoneOtpVerified = MutableStateFlow(false)
    val phoneOtpVerified: StateFlow<Boolean> = _phoneOtpVerified.asStateFlow()

    private val _otpLoading = MutableStateFlow(false)
    val otpLoading: StateFlow<Boolean> = _otpLoading.asStateFlow()

    private val _otpMessage = MutableStateFlow<String?>(null)
    val otpMessage: StateFlow<String?> = _otpMessage.asStateFlow()

    fun onEmailChange(v: String)      { _email.value         = v }
    fun onPasswordChange(v: String)   { _password.value      = v }
    fun onFullNameChange(v: String)   { _fullName.value      = v }
    fun onPhoneChange(v: String) {
        if (v != _phone.value) {
            _phoneOtpSent.value = false
            _phoneOtpVerified.value = false
            _otpMessage.value = null
        }
        _phone.value = v
    }
    fun onCedulaChange(v: String)     { _cedula.value        = v.filter { it.isDigit() }.take(10) }
    fun onBirthDateChange(v: String)  { _birthDate.value     = v }
    fun onTermsAcceptedChange(v: Boolean) { _termsAccepted.value = v }

    private fun normalizeEcuadorPhoneE164(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 && digits.startsWith("09") -> "+593${digits.drop(1)}"
            digits.length == 12 && digits.startsWith("5939") -> "+$digits"
            else -> null
        }
    }

    fun sendPhoneOtp() {
        val e164 = normalizeEcuadorPhoneE164(_phone.value)
        if (e164 == null) {
            _otpMessage.value = "Ingresa un celular ecuatoriano válido (ej. 0991234567)."
            return
        }
        viewModelScope.launch {
            _otpLoading.value = true
            _otpMessage.value = null
            try {
                withTimeout(15_000L) {
                    auth.signInWith(OTP) {
                        phone = e164
                    }
                }
                _phoneOtpSent.value = true
                _otpMessage.value = "Código enviado a $e164. Ingrésalo para verificar tu teléfono."
            } catch (e: TimeoutCancellationException) {
                _otpMessage.value = "Conexión lenta. Intenta reenviar el código nuevamente."
            } catch (e: Exception) {
                _otpMessage.value = "No se pudo enviar el SMS OTP (verifica proveedor SMS en Supabase): ${e.message?.take(80) ?: ""}"
            } finally {
                _otpLoading.value = false
            }
        }
    }

    fun verifyPhoneOtp(code: String) {
        val e164 = normalizeEcuadorPhoneE164(_phone.value)
        val cleanCode = code.filter { it.isDigit() }
        if (e164 == null || cleanCode.length < 6) {
            _otpMessage.value = "Ingresa el código de 6 dígitos que recibiste."
            return
        }
        viewModelScope.launch {
            _otpLoading.value = true
            _otpMessage.value = null
            try {
                withTimeout(15_000L) {
                    auth.verifyPhoneOtp(
                        type = OtpType.Phone.SMS,
                        phone = e164,
                        token = cleanCode
                    )
                }
                // Cerrar sesión temporal OTP para continuar con el registro por correo+contraseña
                try { auth.signOut() } catch (_: Exception) {}
                _phoneOtpVerified.value = true
                _otpMessage.value = "Teléfono verificado correctamente."
            } catch (e: TimeoutCancellationException) {
                _otpMessage.value = "Tiempo agotado por internet lento. Intenta de nuevo."
            } catch (_: Exception) {
                _otpMessage.value = "Código incorrecto o expirado. Solicita uno nuevo."
            } finally {
                _otpLoading.value = false
            }
        }
    }

    fun parseBirthDate(raw: String): LocalDate? {
        val clean = raw.trim()
        val formats = listOf("dd/MM/yyyy", "yyyy-MM-dd")
        for (pattern in formats) {
            try {
                val parsed = LocalDate.parse(clean, DateTimeFormatter.ofPattern(pattern))
                val today = LocalDate.now()
                if (!parsed.isAfter(today) && parsed.year >= 1910) return parsed
            } catch (_: Exception) {}
        }
        return null
    }

    fun calculateAge(birthDate: LocalDate): Int =
        Period.between(birthDate, LocalDate.now()).years

    init { checkExistingSession() }

    private fun checkExistingSession() {
        viewModelScope.launch {
            _state.value = AuthState.Loading
            try {
                // Esperar a que Supabase cargue la sesión guardada en disco
                withTimeout(5_000L) {
                    auth.awaitInitialization()
                }
                val session = auth.currentSessionOrNull()
                if (session == null) {
                    _state.value = AuthState.LoggedOut
                    return@launch
                }
                try {
                    withTimeout(5_000L) {
                        auth.refreshCurrentSession()
                    }
                } catch (_: Exception) {
                    // Si falla el refresh por red momentánea, continuamos con la sesión local
                }
                resolveRole(isResumeCheck = true)
            } catch (_: Exception) {
                if (auth.currentUserOrNull() != null) {
                    _state.value = AuthState.Customer
                } else {
                    _state.value = AuthState.LoggedOut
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
            } catch (_: Exception) {
                // No cerrar sesión por microcortes al volver de otra app
            }
            resolveRole(isResumeCheck = true)
        }
    }

    fun login() {
        if (_email.value.isBlank() || _password.value.isBlank()) {
            _state.value = AuthState.Error("Completa email y contraseña")
            return
        }
        viewModelScope.launch {
            _state.value = AuthState.Loading
            try {
                withTimeout(10_000L) {
                    auth.signInWith(Email) {
                        email    = _email.value.trim()
                        password = _password.value
                    }
                }
                resolveRole()
            } catch (e: TimeoutCancellationException) {
                _state.value = AuthState.Error("Sin conexión. Verifica tu internet")
            } catch (e: Exception) {
                _state.value = AuthState.Error(friendlyError(e))
            }
        }
    }

    fun register() {
        val cleanPhone = _phone.value.trim()
        if (_fullName.value.trim().length < 3 || !_fullName.value.trim().contains(" ")) {
            _state.value = AuthState.Error("Ingresa tus nombres y apellidos completos")
            return
        }
        if (normalizeEcuadorPhoneE164(cleanPhone) == null) {
            _state.value = AuthState.Error("Ingresa un celular ecuatoriano válido (ej. 0991234567)")
            return
        }
        val cleanCedula = _cedula.value.filter { it.isDigit() }
        if (!EcuadorCedulaValidator.isValidEcuadorCedula(cleanCedula)) {
            _state.value = AuthState.Error("Número de cédula ecuatoriana inválido (verifica los 10 dígitos)")
            return
        }
        val parsedBirth = parseBirthDate(_birthDate.value)
        if (parsedBirth == null) {
            _state.value = AuthState.Error("Ingresa una fecha de nacimiento válida (DD/MM/AAAA)")
            return
        }
        if (_email.value.isBlank() || _password.value.isBlank()) {
            _state.value = AuthState.Error("Completa correo y contraseña")
            return
        }
        val pwd = _password.value
        if (pwd.length < 8 || !pwd.any { it.isLetter() } || !pwd.any { it.isDigit() }) {
            _state.value = AuthState.Error("La contraseña debe tener al menos 8 caracteres, letras y números")
            return
        }
        if (!_termsAccepted.value) {
            _state.value = AuthState.Error("Debes aceptar los términos y la política de privacidad")
            return
        }
        val isAdult = calculateAge(parsedBirth) >= 18
        val birthIso = parsedBirth.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val acceptedAtIso = Instant.now().toString()

        viewModelScope.launch {
            _state.value = AuthState.Loading
            try {
                val redirect = com.jagoo.app.BuildConfig.WEB_BASE_URL
                    .takeIf { it.isNotBlank() }?.let { "$it/email-confirmado" }
                withTimeout(15_000L) {
                    auth.signUpWith(Email, redirectUrl = redirect) {
                        email    = _email.value.trim()
                        password = _password.value
                        data     = kotlinx.serialization.json.buildJsonObject {
                            put("full_name",         kotlinx.serialization.json.JsonPrimitive(_fullName.value.trim()))
                            put("phone",             kotlinx.serialization.json.JsonPrimitive(cleanPhone))
                            put("cedula",            kotlinx.serialization.json.JsonPrimitive(cleanCedula))
                            put("birth_date",        kotlinx.serialization.json.JsonPrimitive(birthIso))
                            put("es_mayor_de_edad",  kotlinx.serialization.json.JsonPrimitive(isAdult))
                            put("terms_accepted_at", kotlinx.serialization.json.JsonPrimitive(acceptedAtIso))
                            put("policy_version",    kotlinx.serialization.json.JsonPrimitive(POLICY_VERSION))
                            put("phone_verified",    kotlinx.serialization.json.JsonPrimitive(_phoneOtpVerified.value))
                        }
                    }
                }
                if (auth.currentSessionOrNull() == null) {
                    _state.value = AuthState.ConfirmEmail(_email.value.trim())
                    return@launch
                }

                auth.currentUserOrNull()?.id?.let { uid ->
                    try {
                        supabase.from("profiles").update({
                            set("full_name", _fullName.value.trim())
                            set("phone", cleanPhone)
                            set("cedula", cleanCedula)
                            set("birth_date", birthIso)
                            set("terms_accepted_at", acceptedAtIso)
                            set("policy_version", POLICY_VERSION)
                            set("phone_verified", _phoneOtpVerified.value)
                        }) { filter { eq("id", uid) } }
                    } catch (_: Exception) {}

                    // Subir foto de cédula al bucket privado customer-id-verifications si fue capturada
                    val photoBytes = _cedulaPhotoBytes.value
                    if (photoBytes != null && photoBytes.isNotEmpty()) {
                        try {
                            val storagePath = "$uid/cedula.jpg"
                            supabase.storage.from("customer-id-verifications").upload(
                                path = storagePath,
                                data = photoBytes
                            ) { upsert = true }
                            supabase.postgrest.rpc(
                                function = "submit_customer_age_verification",
                                parameters = kotlinx.serialization.json.buildJsonObject {
                                    put("p_cedula", kotlinx.serialization.json.JsonPrimitive(cleanCedula))
                                    put("p_birth_date", kotlinx.serialization.json.JsonPrimitive(birthIso))
                                    put("p_photo_path", kotlinx.serialization.json.JsonPrimitive(storagePath))
                                    put("p_consent_accepted", kotlinx.serialization.json.JsonPrimitive(true))
                                }
                            )
                            _cedulaPhotoBytes.value = null
                        } catch (_: Exception) {
                            // Si falla por red, podrá reintentarla en su primera compra de licorería
                        }
                    }
                }

                resolveRole()
            } catch (e: TimeoutCancellationException) {
                _state.value = AuthState.Error("Conexión lenta o sin internet. Intenta nuevamente.")
            } catch (e: Exception) {
                val raw = e.message.orEmpty().lowercase()
                if (raw.contains("idx_profiles_cedula_unique") || raw.contains("cedula")) {
                    _state.value = AuthState.Error("Esa cédula ya está registrada en otra cuenta.")
                } else {
                    _state.value = AuthState.Error(friendlyError(e))
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            try { auth.signOut() } catch (_: Exception) {}
            _state.value    = AuthState.LoggedOut
            _email.value    = ""
            _password.value = ""
            _fullName.value = ""
        }
    }

    fun resetPassword(emailAddress: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        if (emailAddress.isBlank()) { onError("Ingresa tu email"); return }
        viewModelScope.launch {
            try {
                auth.resetPasswordForEmail(emailAddress.trim())
                onSuccess()
            } catch (e: Exception) {
                onError("No se pudo enviar el correo. Verifica tu email e intenta de nuevo.")
            }
        }
    }

    fun updateProfile(newName: String, newPhone: String, onDone: (Boolean) -> Unit) {
        if (newName.isBlank()) { onDone(false); return }
        viewModelScope.launch {
            try {
                val userId = auth.currentUserOrNull()?.id ?: return@launch
                supabase.from("profiles")
                    .update({
                        set("full_name", newName.trim())
                        set("phone",     newPhone.trim())
                    }) { filter { eq("id", userId) } }
                _fullName.value = newName.trim()
                onDone(true)
            } catch (_: Exception) { onDone(false) }
        }
    }

    fun loadProfile(onResult: (name: String, phone: String) -> Unit) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUserOrNull()?.id ?: return@launch
                val row = supabase.from("profiles")
                    .select { filter { eq("id", userId) } }
                    .decodeSingle<ProfileRole>()
                onResult(row.fullName, row.phone)
            } catch (_: Exception) { onResult("", "") }
        }
    }

    private suspend fun resolveRole(isResumeCheck: Boolean = false) {
        val userId = auth.currentUserOrNull()?.id ?: run {
            _state.value = AuthState.LoggedOut
            return
        }
        try {
            val profile = withTimeout(8_000L) {
                supabase.from("profiles")
                    .select { filter { eq("id", userId) } }
                    .decodeSingle<ProfileRole>()
            }

            if (!profile.isActive) {
                try { auth.signOut() } catch (_: Exception) {}
                _state.value = AuthState.Error("Tu cuenta ha sido desactivada")
                return
            }

            if (profile.role == UserRole.REPARTIDOR) {
                try { auth.signOut() } catch (_: Exception) {}
                _state.value = AuthState.Error("Acceso reservado a la aplicación Jagoo Driver")
                return
            }

            _state.value = when (profile.role) {
                UserRole.CUSTOMER -> {
                    com.jagoo.app.notifications.FcmTokenSync.syncIfLoggedIn(getApplication())
                    AuthState.Customer
                }
                else              -> AuthState.WrongRole(profile.role)
            }
        } catch (e: Exception) {
            // Solo conservar sesión si ya estaba validada en pantalla (resume con señal débil)
            if (isResumeCheck && _state.value is AuthState.Customer && auth.currentUserOrNull() != null) {
                return
            }
            // Fail-closed: nunca conceder rol sin verificar profiles (rol e is_active)
            _state.value = AuthState.Error(
                if (auth.currentUserOrNull() != null)
                    "No se pudo verificar tu cuenta. Revisa tu conexión e intenta de nuevo."
                else
                    friendlyError(e)
            )
        }
    }

    private val _deleteState = MutableStateFlow<DeleteAccountState>(DeleteAccountState.Idle)
    val deleteState: StateFlow<DeleteAccountState> = _deleteState.asStateFlow()

    fun resetDeleteState() { _deleteState.value = DeleteAccountState.Idle }

    fun deleteAccount() {
        if (_deleteState.value is DeleteAccountState.Loading) return
        viewModelScope.launch {
            _deleteState.value = DeleteAccountState.Loading
            try {
                val userId = auth.currentUserOrNull()?.id
                if (userId == null) {
                    _deleteState.value = DeleteAccountState.Error("Tu sesión expiró. Inicia sesión de nuevo.")
                    return@launch
                }

                // Pre-chequeo de pedidos en curso (el servidor vuelve a validar)
                val active = withTimeout(10_000L) {
                    supabase.from("orders")
                        .select {
                            filter {
                                eq("customer_id", userId)
                                neq("status", "delivered")
                                neq("status", "cancelled")
                            }
                        }
                        .decodeList<OrderStatusRow>()
                }
                if (active.isNotEmpty()) {
                    _deleteState.value = DeleteAccountState.Error(
                        "Tienes pedidos en curso. Podrás eliminar tu cuenta cuando terminen."
                    )
                    return@launch
                }

                val response = withTimeout(30_000L) {
                    supabase.functions.invoke(
                        function = "delete-account",
                        body = buildJsonObject {}
                    )
                }
                if (!response.status.isSuccess()) {
                    _deleteState.value = DeleteAccountState.Error(
                        serverMessage(response.bodyAsText()) ?: "No se pudo eliminar la cuenta. Intenta de nuevo."
                    )
                    return@launch
                }

                try { auth.clearSession() } catch (_: Exception) {}
                _email.value    = ""
                _password.value = ""
                _fullName.value = ""
                _state.value    = AuthState.LoggedOut
                _deleteState.value = DeleteAccountState.Done
            } catch (e: TimeoutCancellationException) {
                _deleteState.value = DeleteAccountState.Error("Sin conexión. Verifica tu internet e intenta de nuevo.")
            } catch (e: Exception) {
                _deleteState.value = DeleteAccountState.Error(friendlyDeleteError(e))
            }
        }
    }

    private fun serverMessage(body: String): String? = try {
        Json.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.contentOrNull
    } catch (_: Exception) { null }

    private fun friendlyDeleteError(e: Exception): String {
        val msg = e.message ?: ""
        serverMessage(msg.substringAfter("\n", msg).trim())?.let { return it }
        val lower = msg.lowercase()
        return when {
            lower.contains("pedidos_en_curso") || lower.contains("409") ->
                "Tienes pedidos en curso. Podrás eliminar tu cuenta cuando terminen."
            lower.contains("unable to resolve") || lower.contains("network") ||
            lower.contains("timeout") || lower.contains("connect") ->
                "Sin conexión. Verifica tu internet e intenta de nuevo."
            else -> "No se pudo eliminar la cuenta. Intenta de nuevo."
        }
    }

    fun clearError() { _state.value = AuthState.LoggedOut }

    fun setValidationError(message: String) {
        _state.value = AuthState.Error(message)
    }

    private fun friendlyError(e: Exception): String {
        val msg = e.message?.lowercase() ?: ""
        return when {
            msg.contains("invalid login credentials") ||
            msg.contains("invalid login")            -> "Email o contraseña incorrectos"
            msg.contains("user already registered") ||
            msg.contains("already registered")      -> "Este email ya está registrado"
            msg.contains("email not confirmed")      -> "Confirma tu email antes de entrar"
            msg.contains("network") ||
            msg.contains("unable to resolve") ||
            msg.contains("timeout") ||
            msg.contains("connection")              -> "Sin conexión a internet"
            msg.contains("rate limit")               -> "Demasiados intentos. Espera un momento"
            msg.contains("password")                 -> "Contraseña muy corta (mínimo 6 caracteres)"
            msg.contains("signup")                   -> "No se pudo crear la cuenta. Intenta de nuevo"
            else                                     -> "Error al conectar. Intenta de nuevo"
        }
    }
}
