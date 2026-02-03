package com.example.passwordlessauth.viewmodel

import android.app.Application
import androidx.lifecycle.AbstractSavedStateViewModelFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.savedstate.SavedStateRegistryOwner
import com.example.passwordlessauth.MyAppApplication

class AuthViewModelFactory(
    application: Application,
    owner: SavedStateRegistryOwner,
    defaultArgs: android.os.Bundle?
) : AbstractSavedStateViewModelFactory(owner, defaultArgs) {

    private val app = application as MyAppApplication

    override fun <T : ViewModel> create(
        key: String,
        modelClass: Class<T>,
        handle: SavedStateHandle
    ): T {
        return AuthViewModel(
            otpManager = app.otpManager,
            analytics = app.analyticsLogger,
            savedStateHandle = handle
        ) as T
    }
}
