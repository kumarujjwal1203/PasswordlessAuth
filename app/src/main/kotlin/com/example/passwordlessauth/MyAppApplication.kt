package com.example.passwordlessauth

import android.app.Application
import android.content.pm.ApplicationInfo
import com.example.passwordlessauth.analytics.AnalyticsLogger
import com.example.passwordlessauth.analytics.TimberAnalyticsLogger
import com.example.passwordlessauth.data.OtpManager
import timber.log.Timber

class MyAppApplication : Application() {

    val otpManager: OtpManager by lazy { OtpManager() }
    val analyticsLogger: AnalyticsLogger by lazy { TimberAnalyticsLogger() }

    override fun onCreate() {
        super.onCreate()
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            Timber.plant(Timber.DebugTree())
        }
    }
}
