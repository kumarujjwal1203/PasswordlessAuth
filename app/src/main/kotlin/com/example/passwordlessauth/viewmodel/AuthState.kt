package com.example.passwordlessauth.viewmodel

data class AuthState(
    val emailInput: String = "",
    val otpInput: String = "",
    val maskedEmail: String = "",
    val otpRemainingSeconds: Int = 0,
    val attemptsLeft: Int = 3,
    val isSendOtpLoading: Boolean = false,
    val isVerifyOtpLoading: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val sessionStartMillis: Long? = null,
    val isLoggedIn: Boolean = false
)


sealed class AuthEvent {
    data object NavigateToOtp : AuthEvent()
    data object NavigateToSession : AuthEvent()
    data object NavigateToLogin : AuthEvent()
    data class ShowSnackbar(val message: String) : AuthEvent()
}

sealed class AuthUserAction {
    data class OnEmailChanged(val value: String) : AuthUserAction()
    data object OnSendOtp : AuthUserAction()
    data class OnOtpChanged(val value: String) : AuthUserAction()
    data object OnVerifyOtp : AuthUserAction()
    data object OnResendOtp : AuthUserAction()
    data object OnLogout : AuthUserAction()
    data object OnSnackbarShown : AuthUserAction()
    data object OnErrorDismissed : AuthUserAction()
}
