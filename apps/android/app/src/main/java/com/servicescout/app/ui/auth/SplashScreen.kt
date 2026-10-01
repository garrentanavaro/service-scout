package com.servicescout.app.ui.auth

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.servicescout.app.ui.components.BrandLogo
import com.servicescout.app.ui.components.PulsingDots
import com.servicescout.app.ui.components.canvasBackground
import kotlinx.coroutines.delay

/** Splash shows at least this long so the logo doesn't flash (A1: auto after 1.2s). */
private const val SPLASH_MIN_MS = 1_200L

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
    val startedAt = remember { SystemClock.uptimeMillis() }

    LaunchedEffect(isOnboardingDone, authToken) {
        if (isOnboardingDone == null) return@LaunchedEffect
        delay((SPLASH_MIN_MS - (SystemClock.uptimeMillis() - startedAt)).coerceAtLeast(0))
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

    SplashContent()
}

@Composable
private fun SplashContent() {
    Box(Modifier.fillMaxSize().canvasBackground(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandLogo(size = 200.dp)
            Spacer(Modifier.height(28.dp))
            PulsingDots()
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun SplashPreview() {
    SplashContent()
}
