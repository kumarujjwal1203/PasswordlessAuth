package com.example.passwordlessauth.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordlessauth.analytics.AnalyticsLogger
import com.example.passwordlessauth.data.OtpManager
import com.example.passwordlessauth.data.ValidationResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val KEY_EMAIL = "email"
private const val KEY_SESSION_START_MILLIS = "session_start_millis"

class AuthViewModel(
    private val otpManager: OtpManager,
    private val analytics: AnalyticsLogger,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _state = MutableStateFlow(
        AuthState(
            emailInput = savedStateHandle.get<String>(KEY_EMAIL).orEmpty(),
            sessionStartMillis = savedStateHandle.get<Long>(KEY_SESSION_START_MILLIS),
            isLoggedIn = savedStateHandle.get<Long>(KEY_SESSION_START_MILLIS) != null
        )
    )
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>(extraBufferCapacity = 10)
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    private var countdownJob: Job? = null

    init {
        val email = savedStateHandle.get<String>(KEY_EMAIL)
        if (!email.isNullOrBlank()) {
            startOtpCountdown(email)
        }
    }

    fun onAction(action: AuthUserAction) {
        when (action) {
            is AuthUserAction.OnEmailChanged -> {
                _state.update {
                    it.copy(emailInput = action.value, errorMessage = null)
                }
            }
            AuthUserAction.OnSendOtp -> sendOtp()
            is AuthUserAction.OnOtpChanged -> {
                val filtered = action.value.filter { it.isDigit() }.take(6)
                _state.update {
                    it.copy(otpInput = filtered, errorMessage = null)
                }
            }
            AuthUserAction.OnVerifyOtp -> verifyOtp()
            AuthUserAction.OnResendOtp -> resendOtp()
            AuthUserAction.OnLogout -> logout()
            AuthUserAction.OnSnackbarShown -> _state.update { it.copy(snackbarMessage = null) }
            AuthUserAction.OnErrorDismissed -> _state.update { it.copy(errorMessage = null) }
        }
    }

    private fun sendOtp() {
        val email = otpManager.normalizeEmail(_state.value.emailInput)
        if (email == null) {
            _state.update {
                it.copy(errorMessage = "Please enter a valid email address")
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSendOtpLoading = true, errorMessage = null) }
            val info = otpManager.generateOtp(email)
            _state.update {
                it.copy(
                    isSendOtpLoading = false,
                    maskedEmail = otpManager.maskEmail(email),
                    otpRemainingSeconds = otpManager.getRemainingSeconds(email),
                    attemptsLeft = otpManager.getAttemptsLeft(email),
                    otpInput = ""
                )
            }
            if (info != null) {
                savedStateHandle.set(KEY_EMAIL, email)
                analytics.logOtpGenerated(email)
                startOtpCountdown(email)
                viewModelScope.launch {
                    _events.emit(AuthEvent.ShowSnackbar("OTP (for testing): ${info.codeAsSixDigits()}"))
                }
                viewModelScope.launch { _events.emit(AuthEvent.NavigateToOtp) }
            }
        }
    }

    private fun startOtpCountdown(email: String) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (true) {
                val remaining = otpManager.getRemainingSeconds(email)
                _state.update {
                    it.copy(
                        otpRemainingSeconds = remaining,
                        attemptsLeft = otpManager.getAttemptsLeft(email)
                    )
                }
                if (remaining <= 0) break
                delay(1000)
            }
        }
    }

    private fun verifyOtp() {
        val email = otpManager.normalizeEmail(_state.value.emailInput)
        if (email == null) {
            _state.update { it.copy(errorMessage = "Email missing") }
            return
        }
        val input = _state.value.otpInput
        if (input.length != 6) {
            _state.update { it.copy(errorMessage = "Enter 6-digit OTP") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isVerifyOtpLoading = true, errorMessage = null) }
            val result = otpManager.validateOtp(email, input)
            _state.update {
                it.copy(
                    isVerifyOtpLoading = false,
                    attemptsLeft = otpManager.getAttemptsLeft(email),
                    otpRemainingSeconds = otpManager.getRemainingSeconds(email)
                )
            }
            when (result) {
                is ValidationResult.Success -> {
                    analytics.logOtpSuccess(email)
                    val startMillis = System.currentTimeMillis()
                    savedStateHandle.set(KEY_SESSION_START_MILLIS, startMillis)
                    _state.update {
                        it.copy(
                            sessionStartMillis = startMillis,
                            isLoggedIn = true,
                            errorMessage = null
                        )
                    }
                    viewModelScope.launch { _events.emit(AuthEvent.NavigateToSession) }
                    viewModelScope.launch { _events.emit(AuthEvent.ShowSnackbar("Welcome!")) }
                }
                is ValidationResult.InvalidOtp -> {
                    analytics.logOtpFailure(email, "Invalid OTP (attempts left: ${result.attemptsLeft})")
                    _state.update {
                        it.copy(errorMessage = "Invalid OTP. Attempts left: ${result.attemptsLeft}")
                    }
                    viewModelScope.launch { _events.emit(AuthEvent.ShowSnackbar("Invalid OTP")) }
                }
                ValidationResult.Expired -> {
                    analytics.logOtpFailure(email, "OTP expired")
                    _state.update {
                        it.copy(errorMessage = "OTP expired. Please request a new one.")
                    }
                    viewModelScope.launch { _events.emit(AuthEvent.ShowSnackbar("OTP expired")) }
                }
                ValidationResult.Locked -> {
                    analytics.logOtpFailure(email, "Locked - too many attempts")
                    _state.update {
                        it.copy(errorMessage = "Too many attempts. Please request a new OTP.")
                    }
                    viewModelScope.launch { _events.emit(AuthEvent.ShowSnackbar("Too many attempts. Request a new OTP.")) }
                }
                ValidationResult.NoOtp -> {
                    _state.update {
                        it.copy(errorMessage = "No OTP found. Please request one first.")
                    }
                }
            }
        }
    }

    private fun resendOtp() {
        val email = otpManager.normalizeEmail(_state.value.emailInput)
        if (email == null) {
            _state.update { it.copy(errorMessage = "Email missing") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(errorMessage = null) }
            val info = otpManager.generateOtp(email)
            _state.update {
                it.copy(
                    maskedEmail = otpManager.maskEmail(email),
                    otpRemainingSeconds = otpManager.getRemainingSeconds(email),
                    attemptsLeft = otpManager.getAttemptsLeft(email),
                    otpInput = ""
                )
            }
            if (info != null) {
                analytics.logOtpGenerated(email)
                startOtpCountdown(email)
                viewModelScope.launch {
                    _events.emit(AuthEvent.ShowSnackbar("New OTP: ${info.codeAsSixDigits()}"))
                }
            }
        }
    }

    private fun logout() {
        val email = _state.value.emailInput.trim().lowercase().takeIf { it.isNotEmpty() }
        countdownJob?.cancel()
        savedStateHandle.remove<Long>(KEY_SESSION_START_MILLIS)
        _state.update {
            AuthState(
                emailInput = it.emailInput,
                sessionStartMillis = null,
                isLoggedIn = false
            )
        }
        email?.let { analytics.logLogout(it) }
        viewModelScope.launch { _events.emit(AuthEvent.NavigateToLogin) }
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
    }
}
