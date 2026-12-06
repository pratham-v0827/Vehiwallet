package com.pratha.vehiwallet.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.os.Build
import com.pratha.vehiwallet.core.common.AppDiagnostics
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.core.preferences.SessionPreferences
import com.pratha.vehiwallet.domain.model.UserProfile
import com.pratha.vehiwallet.domain.repository.AuthRepository
import com.pratha.vehiwallet.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val sessionPreferences: SessionPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val remember = sessionPreferences.rememberMeFlow.first()
            updateState { it.copy(rememberMe = remember) }
        }
    }

    fun onModeChanged(mode: AuthMode) = updateState {
        it.copy(mode = mode, message = null, isError = false)
    }

    fun onEmailChanged(value: String) = updateState { it.copy(email = value, message = null, isError = false) }
    fun onPasswordChanged(value: String) = updateState { it.copy(password = value, message = null, isError = false) }
    fun onConfirmPasswordChanged(value: String) = updateState { it.copy(confirmPassword = value, message = null, isError = false) }
    fun onFirstNameChanged(value: String) = updateState { it.copy(firstName = value, message = null, isError = false) }
    fun onLastNameChanged(value: String) = updateState { it.copy(lastName = value, message = null, isError = false) }
    fun onGenderChanged(value: String) = updateState { it.copy(gender = value, message = null, isError = false) }
    fun onVehicleTypeChanged(value: String) = updateState { it.copy(vehicleType = value, message = null, isError = false) }
    fun onVehicleModelChanged(value: String) = updateState { it.copy(vehicleModel = value, message = null, isError = false) }
    fun onFuelTypeChanged(value: String) = updateState { it.copy(fuelType = value, message = null, isError = false) }
    fun onRegistrationNumberChanged(value: String) = updateState { it.copy(registrationNumber = value, message = null, isError = false) }
    fun onRememberMeChanged(value: Boolean) = updateState { it.copy(rememberMe = value) }

    fun consumeSuccessRoute() = updateState { it.copy(successRoute = null) }

    fun submit() {
        val state = uiState.value
        val email = state.email.trim()
        if (email.isBlank()) {
            updateState { it.copy(message = "Email is required.", isError = true) }
            return
        }

        when (state.mode) {
            AuthMode.LOGIN -> login(email, state.password)
            AuthMode.REGISTER -> register()
            AuthMode.RESET -> resetPassword(email)
        }
    }

    fun loginPreviewUser() {
        updateState {
            it.copy(
                mode = AuthMode.LOGIN,
                email = AppConstants.PREVIEW_EMAIL,
                password = AppConstants.PREVIEW_PASSWORD,
                rememberMe = false,
                message = null,
                isError = false
            )
        }
        login(AppConstants.PREVIEW_EMAIL, AppConstants.PREVIEW_PASSWORD)
    }

    private fun login(email: String, password: String) {
        if (password.isBlank()) {
            updateState { it.copy(message = "Password is required.", isError = true) }
            return
        }

        viewModelScope.launch {
            updateState { it.copy(isLoading = true, message = null, isError = false) }
            runCatching {
                sessionPreferences.setRememberMe(uiState.value.rememberMe)
                val session = authRepository.signIn(email, password)
                val installId = sessionPreferences.getOrCreateInstallId()
                userRepository.updateAppActivity(
                    uid = session.uid,
                    source = "app",
                    installId = installId,
                    deviceSummary = "Android ${Build.VERSION.RELEASE} | ${Build.MANUFACTURER} ${Build.MODEL}",
                    deviceModel = Build.MODEL ?: "Unknown",
                    userAgent = "Native Android App"
                )
                if (session.uid == AppConstants.ADMIN_UID) {
                    AuthSuccessRoute.ADMIN
                } else {
                    val profile = userRepository.getUserProfile(session.uid)
                    if (profile?.status == "restricted") {
                        authRepository.signOut()
                        error("Admin has restricted your access. Please contact site admin.")
                    }
                    AuthSuccessRoute.DASHBOARD
                }
            }.onSuccess { route ->
                updateState {
                    it.copy(
                        isLoading = false,
                        message = "Signed in successfully.",
                        isError = false,
                        successRoute = route
                    )
                }
            }.onFailure { err ->
                AppDiagnostics.error("Login failure: ${err.message}", page = "auth")
                updateState {
                    it.copy(
                        isLoading = false,
                        message = err.toReadableMessage(),
                        isError = true
                    )
                }
            }
        }
    }

    private fun register() {
        val state = uiState.value
        val email = state.email.trim()
        if (state.password.isBlank()) {
            updateState { it.copy(message = "Password is required.", isError = true) }
            return
        }
        if (state.password != state.confirmPassword) {
            updateState { it.copy(message = "Passwords do not match.", isError = true) }
            return
        }

        viewModelScope.launch {
            updateState { it.copy(isLoading = true, message = null, isError = false) }
            runCatching {
                sessionPreferences.setRememberMe(true)
                val session = authRepository.register(email, state.password)
                val installId = sessionPreferences.getOrCreateInstallId()
                userRepository.upsertUserProfile(
                    UserProfile(
                        uid = session.uid,
                        firstName = state.firstName,
                        lastName = state.lastName,
                        email = email,
                        gender = state.gender,
                        vehicleType = state.vehicleType,
                        vehicleModel = state.vehicleModel,
                        fuelType = state.fuelType,
                        registrationNumber = state.registrationNumber,
                        status = "active"
                    )
                )
                userRepository.updateAppActivity(
                    uid = session.uid,
                    source = "app",
                    installId = installId,
                    deviceSummary = "Android ${Build.VERSION.RELEASE} | ${Build.MANUFACTURER} ${Build.MODEL}",
                    deviceModel = Build.MODEL ?: "Unknown",
                    userAgent = "Native Android App"
                )
                AuthSuccessRoute.DASHBOARD
            }.onSuccess { route ->
                updateState {
                    it.copy(
                        isLoading = false,
                        message = "Account created successfully.",
                        isError = false,
                        successRoute = route
                    )
                }
            }.onFailure { err ->
                AppDiagnostics.error("Registration failure: ${err.message}", page = "auth")
                updateState {
                    it.copy(
                        isLoading = false,
                        message = err.toReadableMessage(),
                        isError = true
                    )
                }
            }
        }
    }

    private fun resetPassword(email: String) {
        viewModelScope.launch {
            updateState { it.copy(isLoading = true, message = null, isError = false) }
            // No "does this account exist?" pre-check: fetchSignInMethodsForEmail is disabled when
            // Firebase email-enumeration protection is on, which made every reset fail with
            // "Account not found". Firebase sends the email only if the account exists, so the
            // confirmation is deliberately neutral (matching the web client).
            runCatching {
                authRepository.sendPasswordReset(email)
            }.recoverCatching { err ->
                if (!err.isUnknownAccount()) throw err
            }.onSuccess {
                updateState {
                    it.copy(
                        isLoading = false,
                        message = PASSWORD_RESET_SENT_MESSAGE,
                        isError = false,
                        mode = AuthMode.LOGIN
                    )
                }
            }.onFailure { err ->
                updateState {
                    it.copy(
                        isLoading = false,
                        message = err.toReadableMessage(),
                        isError = true
                    )
                }
            }
        }
    }

    private fun Throwable.toReadableMessage(): String {
        val messageText = message.orEmpty()
        if (messageText.contains("badly formatted", ignoreCase = true)) return "Please enter a valid email address."
        if (messageText.contains("password is invalid", ignoreCase = true)) return "Invalid password."
        if (messageText.contains("no user record", ignoreCase = true)) return "Account not found. Please register first."
        return if (messageText.isBlank()) "Request failed. Try again." else messageText
    }

    private inline fun updateState(transform: (AuthUiState) -> AuthUiState) {
        _uiState.value = transform(_uiState.value)
    }
}

internal const val PASSWORD_RESET_SENT_MESSAGE =
    "If an account exists for this email, a reset link is on its way. Check your inbox and spam folder."

/** Firebase reports an unknown email only when email-enumeration protection is off. */
internal fun Throwable.isUnknownAccount(): Boolean =
    (this is com.google.firebase.auth.FirebaseAuthInvalidUserException && errorCode == "ERROR_USER_NOT_FOUND") ||
        message.orEmpty().contains("no user record", ignoreCase = true)
