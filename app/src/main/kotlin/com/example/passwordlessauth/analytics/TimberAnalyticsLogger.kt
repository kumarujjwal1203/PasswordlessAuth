package com.example.passwordlessauth.analytics

import timber.log.Timber

class TimberAnalyticsLogger : AnalyticsLogger {
    override fun logOtpGenerated(email: String) {
        Timber.d("OTP generated for email: %s", email)
    }

    override fun logOtpSuccess(email: String) {
        Timber.d("OTP validation success for email: %s", email)
    }

    override fun logOtpFailure(email: String, reason: String) {
        Timber.d("OTP validation failure for email: %s, reason: %s", email, reason)
    }

    override fun logLogout(email: String) {
        Timber.d("Logout for email: %s", email)
    }
}
