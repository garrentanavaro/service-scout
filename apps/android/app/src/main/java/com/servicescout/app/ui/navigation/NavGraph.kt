package com.servicescout.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.servicescout.app.ui.auth.*
import com.servicescout.app.ui.customer.CustomerHomeScreen
import com.servicescout.app.ui.technician.TechnicianHomeScreen
import com.servicescout.app.ui.admin.AdminHomeScreen

@Composable
fun ServiceScoutNavGraph() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "splash") {
        
        composable("splash") {
            val viewModel: AuthViewModel = hiltViewModel()
            SplashScreen(
                viewModel = viewModel,
                onNavigateToOnboarding = { navController.navigate("onboarding") { popUpTo("splash") { inclusive = true } } },
                onNavigateToLogin = { navController.navigate("login") { popUpTo("splash") { inclusive = true } } },
                onNavigateToCustomerHome = { navController.navigate("customer_home") { popUpTo("splash") { inclusive = true } } },
                onNavigateToTechnicianHome = { navController.navigate("technician_home") { popUpTo("splash") { inclusive = true } } },
                onNavigateToAdminHome = { navController.navigate("admin_home") { popUpTo("splash") { inclusive = true } } }
            )
        }
        
        composable("onboarding") {
            val viewModel: AuthViewModel = hiltViewModel()
            OnboardingScreen(
                viewModel = viewModel,
                onFinishOnboarding = { navController.navigate("login") { popUpTo("onboarding") { inclusive = true } } }
            )
        }
        
        composable("login") {
            val viewModel: AuthViewModel = hiltViewModel()
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = { navController.navigate("register") },
                onLoginSuccess = { role ->
                    val dest = when(role) {
                        "CUSTOMER" -> "customer_home"
                        "TECHNICIAN" -> "technician_home"
                        else -> "admin_home"
                    }
                    navController.navigate(dest) { popUpTo("login") { inclusive = true } }
                }
            )
        }
        
        composable("register") {
            val viewModel: AuthViewModel = hiltViewModel()
            RegisterScreen(
                viewModel = viewModel,
                onNavigateToLogin = { navController.popBackStack() },
                onRegisterSuccess = { role ->
                    val dest = when(role) {
                        "CUSTOMER" -> "customer_home"
                        "TECHNICIAN" -> "technician_home"
                        else -> "admin_home"
                    }
                    navController.navigate(dest) { popUpTo("login") { inclusive = true } } // Clear login from backstack
                }
            )
        }

        composable("customer_home") {
            val viewModel: AuthViewModel = hiltViewModel()
            CustomerHomeScreen(onLogout = { viewModel.logout { navController.navigate("login") { popUpTo(0) } } })
        }
        
        composable("technician_home") {
            val viewModel: AuthViewModel = hiltViewModel()
            TechnicianHomeScreen(onLogout = { viewModel.logout { navController.navigate("login") { popUpTo(0) } } })
        }
        
        composable("admin_home") {
            val viewModel: AuthViewModel = hiltViewModel()
            AdminHomeScreen(onLogout = { viewModel.logout { navController.navigate("login") { popUpTo(0) } } })
        }
    }
}
