package com.pratha.vehiwallet.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.os.Build
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.core.preferences.SessionPreferences
import com.pratha.vehiwallet.domain.repository.AuthRepository
import com.pratha.vehiwallet.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class RootViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionPreferences: SessionPreferences,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RootUiState())
    val uiState: StateFlow<RootUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Keep splash visible long enough to avoid startup flicker.
            delay(2000)
            val rememberMe = sessionPreferences.rememberMeFlow.first()
            if (!rememberMe && authRepository.currentSession() != null) {
                authRepository.signOut()
            }
            val session = authRepository.currentSession()
            if (session != null) {
                runCatching {
                    userRepository.updateAppActivity(
                        uid = session.uid,
                        source = "app",
                        installId = sessionPreferences.getOrCreateInstallId(),
                        deviceSummary = "Android ${Build.VERSION.RELEASE} | ${Build.MANUFACTURER} ${Build.MODEL}",
                        deviceModel = Build.MODEL ?: "Unknown",
                        userAgent = "Native Android App"
                    )
                }
            }
            val destination = when {
                session == null -> AppRoute.Auth
                session.uid == AppConstants.ADMIN_UID -> AppRoute.Admin
                else -> AppRoute.Dashboard
            }
            _uiState.value = RootUiState(isLoading = false, destination = destination)
        }
    }
}
