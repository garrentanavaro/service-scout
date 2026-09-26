package com.servicescout.app.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(
    viewModel: AuthViewModel,
    onFinishOnboarding: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Welcome to ServiceScout")
        Spacer(modifier = Modifier.height(16.dp))
        Text("Find verified technicians easily.")
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = {
            viewModel.setOnboardingDone()
            onFinishOnboarding()
        }) {
            Text("Skip / Let's Start")
        }
    }
}
