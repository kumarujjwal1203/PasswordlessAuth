package com.example.passwordlessauth.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.passwordlessauth.viewmodel.AuthEvent
import com.example.passwordlessauth.viewmodel.AuthState
import com.example.passwordlessauth.viewmodel.AuthUserAction
import com.example.passwordlessauth.viewmodel.AuthViewModel

const val ROUTE_LOGIN = "login"
const val ROUTE_OTP = "otp"
const val ROUTE_SESSION = "session"

@Composable
fun AppNavGraph(
    viewModel: AuthViewModel,
    navController: NavHostController = rememberNavController(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AuthEvent.NavigateToOtp -> navController.navigate(ROUTE_OTP) {
                    popUpTo(ROUTE_LOGIN) { inclusive = false }
                    launchSingleTop = true
                }
                is AuthEvent.NavigateToSession -> navController.navigate(ROUTE_SESSION) {
                    popUpTo(ROUTE_LOGIN) { inclusive = false }
                    popUpTo(ROUTE_OTP) { inclusive = true }
                    launchSingleTop = true
                }
                is AuthEvent.NavigateToLogin -> navController.navigate(ROUTE_LOGIN) {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    launchSingleTop = true
                }
                is AuthEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short
                    )
                    viewModel.onAction(AuthUserAction.OnSnackbarShown)
                }
            }
        }
    }

    val startDestination = if (state.isLoggedIn) ROUTE_SESSION else ROUTE_LOGIN

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(ROUTE_LOGIN) {
            LoginScreen(state = state, onAction = viewModel::onAction)
        }
        composable(ROUTE_OTP) {
            OtpScreen(state = state, onAction = viewModel::onAction)
        }
        composable(ROUTE_SESSION) {
            SessionScreen(state = state, onAction = viewModel::onAction)
        }
    }
}
