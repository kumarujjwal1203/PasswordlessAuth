package com.example.passwordlessauth.data

import android.content.Context
import android.content.SharedPreferences

class AuthPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun setEmailForLink(email: String) {
        prefs.edit().putString(KEY_EMAIL_FOR_LINK, email).apply()
    }

    fun getEmailForLink(): String? = prefs.getString(KEY_EMAIL_FOR_LINK, null)

    fun clearEmailForLink() {
        prefs.edit().remove(KEY_EMAIL_FOR_LINK).apply()
    }

    companion object {
        private const val PREFS_NAME = "auth_prefs"
        private const val KEY_EMAIL_FOR_LINK = "email_for_link"
    }
}
