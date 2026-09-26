package com.servicescout.app.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun SplashScreen(
    viewModel: AuthViewModel,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToCustomerHome: () -> Unit,
    onNavigateToTechnicianHome: () -> Unit,
    onNavigateToAdminHome: () -> Unit
) {
    val isOnboardingDone by viewModel.isOnboardingDone.collectAsState(initial = null)
    val authToken by viewModel.authToken.collectAsState(initial = null)

    LaunchedEffect(isOnboardingDone, authToken) {
        if (isOnboardingDone == null) return@LaunchedEffect

        if (isOnboardingDone == false) {
            onNavigateToOnboarding()
        } else if (authToken.isNullOrEmpty()) {
            onNavigateToLogin()
        } else {
            viewModel.getMe(
                onSuccess = { user ->
                    when (user.role) {
                        "CUSTOMER" -> onNavigateToCustomerHome()
                        "TECHNICIAN" -> onNavigateToTechnicianHome()
                        "ADMIN" -> onNavigateToAdminHome()
                        else -> onNavigateToLogin()
                    }
                },
                onError = {
                    viewModel.logout { onNavigateToLogin() }
                }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
