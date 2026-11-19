package com.servicescout.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.servicescout.app.R
import com.servicescout.app.ui.help.HelpScreen
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.notifications.NotificationsList
import com.servicescout.app.ui.notifications.notificationRoute
import com.servicescout.app.push.PushRoute
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.ui.admin.*
import com.servicescout.app.ui.auth.*
import com.servicescout.app.ui.chat.ChatScreen
import com.servicescout.app.ui.customer.*
import com.servicescout.app.ui.technician.*
import kotlinx.serialization.json.Json

@Composable
fun ServiceScoutNavGraph() {
    val navController = rememberNavController()
    val json = remember { Json { ignoreUnknownKeys = true } }

    // Customer bottom-nav tabs: keep one copy of each tab on top of Home
    val navigateCustomerTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(CustomerRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openNewRequest: () -> Unit = { navController.navigate("repair_request_new") }
    val openChat: (String, String) -> Unit = { bookingId, name ->
        navController.navigate("chat/$bookingId?name=${android.net.Uri.encode(name)}")
    }
    // The same chat screen on a maintenance plan (My plan, T10)
    val openPlanChat: (String, String) -> Unit = { subscriptionId, name ->
        navController.navigate("chat/$subscriptionId?name=${android.net.Uri.encode(name)}&plan=true")
    }
    // Admin bottom-nav tabs and the technician review screen (FAB "Review next", queue rows)
    val navigateAdminTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(AdminRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openTechnicianReview: (String) -> Unit = { id -> navController.navigate("${AdminRoutes.TECHNICIAN}/$id") }
    // Technician bottom-nav tabs: same pattern on top of the technician home
    val navigateTechnicianTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(TechnicianRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val logoutToLogin: (AuthViewModel) -> Unit = { vm -> vm.logout { navController.navigate("login") { popUpTo(0) } } }

    // A tapped notification opens its screen on top of home, once the user is past splash and login
    val pushRoute by PushRoute.pending.collectAsState()
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    LaunchedEffect(pushRoute, currentRoute) {
        val target = pushRoute ?: return@LaunchedEffect
        val beforeHome = currentRoute == null || currentRoute in listOf("splash", "onboarding", "login", "register") ||
            currentRoute.startsWith("forgot_password")
        if (beforeHome) return@LaunchedEffect
        PushRoute.clear()
        navController.navigate(target) { launchSingleTop = true }
    }

    NavHost(
        navController = navController,
        startDestination = "splash",
        enterTransition = { ssEnter() },
        exitTransition = { ssExit() },
        popEnterTransition = { ssPopEnter() },
        popExitTransition = { ssPopExit() },
    ) {

        composable("splash") {
            val viewModel: AuthViewModel = hiltViewModel()
            SplashScreen(
                viewModel = viewModel,
                onNavigateToOnboarding = { navController.navigate("onboarding") { popUpTo("splash") { inclusive = true } } },
                onNavigateToLogin = { navController.navigate("login") { popUpTo("splash") { inclusive = true } } },
                onNavigateToCustomerHome = { navController.navigate("customer_home") { popUpTo("splash") { inclusive = true } } },
                onNavigateToTechnicianHome = { navController.navigate("tech_home") { popUpTo("splash") { inclusive = true } } },
                onNavigateToAdminHome = { navController.navigate("admin_home") { popUpTo("splash") { inclusive = true } } }
            )
        }

        composable("onboarding") {
            val viewModel: AuthViewModel = hiltViewModel()
            OnboardingScreen(viewModel = viewModel, onFinishOnboarding = {
                navController.navigate("login") { popUpTo("onboarding") { inclusive = true } }
            })
        }

        composable("login") { backStackEntry ->
            val viewModel: AuthViewModel = hiltViewModel()
            val resetEmail by backStackEntry.savedStateHandle.getStateFlow<String?>("resetEmail", null).collectAsState()
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = { navController.navigate("register") },
                onForgotPassword = { typed -> navController.navigate("forgot_password?email=" + java.net.URLEncoder.encode(typed, "UTF-8")) },
                resetEmail = resetEmail,
                onResetShown = { backStackEntry.savedStateHandle["resetEmail"] = null },
                onLoginSuccess = { role ->
                    val dest = when (role) { "CUSTOMER" -> "customer_home"; "TECHNICIAN" -> "tech_home"; else -> "admin_home" }
                    navController.navigate(dest) { popUpTo("login") { inclusive = true } }
                }
            )
        }

        composable("forgot_password?email={email}", arguments = listOf(navArgument("email") { type = NavType.StringType; defaultValue = "" })) { backStackEntry ->
            ForgotPasswordScreen(
                initialEmail = backStackEntry.arguments?.getString("email").orEmpty(),
                onBack = { navController.popBackStack() },
                onDone = { email ->
                    // Back to A3 with the email filled in and a "Password updated" toast
                    navController.previousBackStackEntry?.savedStateHandle?.set("resetEmail", email)
                    navController.popBackStack()
                },
            )
        }

        composable("register") {
            val viewModel: AuthViewModel = hiltViewModel()
            RegisterScreen(
                viewModel = viewModel,
                onNavigateToLogin = { navController.popBackStack() },
                onRegisterSuccess = { role ->
                    val dest = when (role) { "CUSTOMER" -> "customer_home"; "TECHNICIAN" -> "tech_home"; else -> "admin_home" }
                    navController.navigate(dest) { popUpTo("login") { inclusive = true } }
                }
            )
        }

        composable("customer_home") {
            CustomerHomeScreen(
                onCategorySelected = { cat ->
                    val catJson = java.net.URLEncoder.encode(json.encodeToString(ServiceCategory.serializer(), cat), "UTF-8")
                    navController.navigate("repair_request/$catJson")
                },
                onRequestSelected = { reqId ->
                    navController.navigate("repair_request_detail/$reqId")
                },
                onNavigateTab = navigateCustomerTab,
                onNewRequest = openNewRequest,
            )
        }

        // FAB "+" entry: same screen, category chosen inside the sheet
        composable("repair_request_new") {
            RepairRequestScreen(
                category = null,
                onBack = { navController.popBackStack() },
                onSuccess = { requestId -> navController.navigate("matching/$requestId") { popUpTo("customer_home") } }
            )
        }

        composable(CustomerRoutes.NOTIFICATIONS) {
            CustomerNotificationsScreen(
                onNavigateTab = navigateCustomerTab,
                onNewRequest = openNewRequest,
                onOpenRoute = { route -> navController.navigate(route) },
            )
        }

        composable(CustomerRoutes.PROFILE) {
            val authViewModel: AuthViewModel = hiltViewModel()
            CustomerProfileScreen(
                onNavigateTab = navigateCustomerTab,
                onNewRequest = openNewRequest,
                onLogout = { logoutToLogin(authViewModel) },
                onEditProfile = { navController.navigate(CustomerRoutes.EDIT_PROFILE) },
                onSavedTechnicians = { navController.navigate(CustomerRoutes.SAVED_TECHNICIANS) },
                onMaintenancePlan = { navController.navigate(CustomerRoutes.PLANS) },
                onHelp = { navController.navigate("help/customer") },
            )
        }

        composable(CustomerRoutes.EDIT_PROFILE) {
            EditProfileScreen(onBack = { navController.popBackStack() }, onSavedAddresses = { navController.navigate(CustomerRoutes.SAVED_ADDRESSES) })
        }

        composable(CustomerRoutes.SAVED_ADDRESSES) {
            SavedAddressesScreen(onBack = { navController.popBackStack() })
        }

        composable(CustomerRoutes.PLANS) {
            MaintenancePlansScreen(
                onBack = { navController.popBackStack() },
                onCheckout = { planId -> navController.navigate("${CustomerRoutes.PLAN_CHECKOUT}/$planId") },
                onChat = openPlanChat,
            )
        }

        composable("${CustomerRoutes.PLAN_CHECKOUT}/{planId}", arguments = listOf(navArgument("planId") { type = NavType.StringType })) { backStackEntry ->
            PlanCheckoutScreen(
                planId = backStackEntry.arguments?.getString("planId") ?: "",
                onBack = { navController.popBackStack() },
                onSubscribed = {
                    navController.navigate(CustomerRoutes.PLAN_SUBSCRIBED) { popUpTo(CustomerRoutes.PLANS) { inclusive = true } }
                },
            )
        }

        composable(CustomerRoutes.PLAN_SUBSCRIBED) {
            PlanSubscribedScreen(onGoToPlan = {
                navController.navigate(CustomerRoutes.PLANS) { popUpTo(CustomerRoutes.PLAN_SUBSCRIBED) { inclusive = true } }
            })
        }

        composable(CustomerRoutes.SAVED_TECHNICIANS) {
            SavedTechniciansScreen(
                onBack = { navController.popBackStack() },
                onOpenTechnician = { saved ->
                    // Same profile screen as from Matches, without a request: no distance and no booking
                    val match = TechnicianMatch(
                        id = saved.id, userId = saved.userId, name = saved.name, bio = saved.bio,
                        rating = saved.rating, totalReviews = saved.totalReviews, basePrice = saved.basePrice,
                        distanceKm = -1.0, serviceCategories = saved.serviceCategories, isFavorite = true, isCertified = saved.isCertified,
                    )
                    val matchJson = java.net.URLEncoder.encode(json.encodeToString(TechnicianMatch.serializer(), match), "UTF-8")
                    navController.navigate("technician_detail/${CustomerRoutes.NO_REQUEST}/$matchJson")
                },
                onBook = openNewRequest,
            )
        }

        composable("repair_request/{categoryJson}", arguments = listOf(navArgument("categoryJson") { type = NavType.StringType })) { backStackEntry ->
            val catJson = java.net.URLDecoder.decode(backStackEntry.arguments?.getString("categoryJson") ?: "", "UTF-8")
            val category = json.decodeFromString(ServiceCategory.serializer(), catJson)
            RepairRequestScreen(
                category = category,
                onBack = { navController.popBackStack() },
                onSuccess = { requestId -> navController.navigate("matching/$requestId") { popUpTo("customer_home") } }
            )
        }

        composable("repair_request_detail/{requestId}", arguments = listOf(navArgument("requestId") { type = NavType.StringType })) { backStackEntry ->
            val requestId = backStackEntry.arguments?.getString("requestId") ?: ""
            RepairRequestDetailScreen(
                requestId = requestId,
                onBack = { navController.popBackStack() },
                onFindTechnician = { id -> navController.navigate("matching/$id") },
                // Job stopped → a new request in the same category
                onBookAgain = { category ->
                    val catJson = java.net.URLEncoder.encode(json.encodeToString(ServiceCategory.serializer(), category), "UTF-8")
                    navController.navigate("repair_request/$catJson")
                },
                onOpenChat = openChat,
                onPaid = { id -> navController.navigate("payment_success/$id") },
            )
        }

        composable("payment_success/{requestId}", arguments = listOf(navArgument("requestId") { type = NavType.StringType })) { backStackEntry ->
            val requestId = backStackEntry.arguments?.getString("requestId") ?: ""
            PaymentSuccessScreen(
                requestId = requestId,
                onBackToBooking = { navController.popBackStack() },
                onBookAgain = { category ->
                    val catJson = java.net.URLEncoder.encode(json.encodeToString(ServiceCategory.serializer(), category), "UTF-8")
                    navController.navigate("repair_request/$catJson") { popUpTo("customer_home") }
                },
            )
        }

        // C13 / T5 chat, shared by both roles
        composable(
            "chat/{bookingId}?name={name}&plan={plan}",
            arguments = listOf(
                navArgument("bookingId") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" },
                navArgument("plan") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { backStackEntry ->
            ChatScreen(
                bookingId = backStackEntry.arguments?.getString("bookingId") ?: "",
                otherName = backStackEntry.arguments?.getString("name").orEmpty(),
                plan = backStackEntry.arguments?.getBoolean("plan") ?: false,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            "matching/{requestId}?widen={widen}",
            arguments = listOf(
                navArgument("requestId") { type = NavType.StringType },
                navArgument("widen") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { backStackEntry ->
            val requestId = backStackEntry.arguments?.getString("requestId") ?: ""
            MatchingScreen(
                requestId = requestId,
                startWidened = backStackEntry.arguments?.getBoolean("widen") ?: false,
                onBack = { navController.popBackStack() },
                onTechnicianSelected = { match ->
                    val matchJson = java.net.URLEncoder.encode(json.encodeToString(TechnicianMatch.serializer(), match), "UTF-8")
                    navController.navigate("technician_detail/$requestId/$matchJson")
                }
            )
        }

        composable("technician_detail/{requestId}/{matchJson}",
            arguments = listOf(
                navArgument("requestId") { type = NavType.StringType },
                navArgument("matchJson") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val requestId = backStackEntry.arguments?.getString("requestId")?.takeUnless { it == CustomerRoutes.NO_REQUEST } ?: ""
            val matchJson = java.net.URLDecoder.decode(backStackEntry.arguments?.getString("matchJson") ?: "", "UTF-8")
            val match = json.decodeFromString(TechnicianMatch.serializer(), matchJson)
            TechnicianDetailScreen(
                match = match,
                requestId = requestId,
                onBack = { navController.popBackStack() },
                // C6 is a sheet on this screen now; the "booking/..." route below stays available
                onBookingSent = { navController.navigate("booking_confirmation") { popUpTo("customer_home") } }
            )
        }

        composable("booking/{requestId}/{matchJson}",
            arguments = listOf(
                navArgument("requestId") { type = NavType.StringType },
                navArgument("matchJson") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val requestId = backStackEntry.arguments?.getString("requestId") ?: ""
            val matchJson = java.net.URLDecoder.decode(backStackEntry.arguments?.getString("matchJson") ?: "", "UTF-8")
            val match = json.decodeFromString(TechnicianMatch.serializer(), matchJson)
            BookingScreen(
                match = match,
                requestId = requestId,
                onBack = { navController.popBackStack() },
                onConfirmed = { navController.navigate("booking_confirmation") { popUpTo("customer_home") } }
            )
        }

        composable("booking_confirmation") {
            BookingConfirmationScreen(
                onGoHome = { navController.navigate("customer_home") { popUpTo(0) } },
                onSeeRequests = { navController.navigate("booking_history") { popUpTo("customer_home") } }
            )
        }

        composable("booking_history") {
            BookingHistoryScreen(
                onBookingSelected = { requestId ->
                    navController.navigate("repair_request_detail/$requestId")
                },
                onNavigateTab = navigateCustomerTab,
                onNewRequest = openNewRequest,
            )
        }

        composable("tech_home") {
            TechnicianHomeScreen(
                onRequestSelected = { reqId -> navController.navigate("tech_request_detail/$reqId") },
                // Scheduled / in-progress jobs open the job screen (Start / Mark complete live there)
                onJobSelected = { jobId -> navController.navigate("tech_job_detail/$jobId") },
                onViewAllRequests = { navController.navigate("tech_request_list") },
                onOpenNotifications = { navController.navigate("tech_notifications") },
                onNavigateTab = navigateTechnicianTab,
            )
        }

        composable("tech_jobs") {
            ActiveJobsScreen(
                onNavigate = navigateTechnicianTab,
                onJobSelected = { jobId -> navController.navigate("tech_job_detail/$jobId") },
                onPlanVisitSelected = { id -> navController.navigate("tech_plan_visit/$id") },
            )
        }

        composable("tech_earnings") {
            EarningsScreen(onNavigate = navigateTechnicianTab)
        }

        composable("tech_profile") {
            val authViewModel: AuthViewModel = hiltViewModel()
            TechnicianProfileScreen(
                onNavigate = navigateTechnicianTab,
                onLogout = { logoutToLogin(authViewModel) },
                onOpenDocuments = { navController.navigate("tech_documents") },
                onOpenBoost = { navController.navigate("tech_boost") },
                onOpenHelp = { navController.navigate("help/technician") },
            )
        }

        composable("help/{role}", arguments = listOf(navArgument("role") { type = NavType.StringType })) { backStackEntry ->
            HelpScreen(
                forTechnician = backStackEntry.arguments?.getString("role") == "technician",
                onBack = { navController.popBackStack() },
            )
        }

        composable("tech_plan_visit/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStackEntry ->
            PlanVisitDetailScreen(
                visitId = backStackEntry.arguments?.getString("id") ?: "",
                onBack = { navController.popBackStack() },
                onChat = openPlanChat,
            )
        }

        composable("tech_notifications") {
            Column(Modifier.fillMaxSize().canvasBackground()) {
                TopBar(stringResource(R.string.notifications_title), onBack = { navController.popBackStack() })
                // A new request opens its detail (accept / decline), a plan visit its visit, anything else the job
                NotificationsList(
                    forTechnician = true,
                    onOpen = { n -> navController.navigate(notificationRoute(n, forTechnician = true)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        composable("tech_documents") {
            VerificationDocumentsScreen(onBack = { navController.popBackStack() })
        }

        composable("tech_boost") {
            BoostScreen(onBack = { navController.popBackStack() })
        }

        composable("tech_request_list") {
            com.servicescout.app.ui.technician.RequestListScreen(
                onBack = { navController.popBackStack() },
                onRequestSelected = { reqId -> navController.navigate("tech_request_detail/$reqId") }
            )
        }

        composable("tech_request_detail/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id") ?: ""
            com.servicescout.app.ui.technician.RequestDetailScreen(
                bookingId = id,
                onBack = { navController.popBackStack() }
            )
        }

        composable("tech_job_detail/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id") ?: ""
            com.servicescout.app.ui.technician.JobDetailScreen(
                jobId = id,
                onBack = { navController.popBackStack() },
                onOpenChat = openChat,
            )
        }

        composable("admin_home") {
            AdminHomeScreen(
                onNavigateTab = navigateAdminTab,
                onOpenTechnician = openTechnicianReview,
                onReviewNext = openTechnicianReview,
            )
        }

        composable(AdminRoutes.TECHNICIANS) {
            AdminTechniciansScreen(
                onNavigateTab = navigateAdminTab,
                onOpenTechnician = openTechnicianReview,
                onReviewNext = openTechnicianReview,
            )
        }

        composable("${AdminRoutes.TECHNICIAN}/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStackEntry ->
            AdminTechnicianReviewScreen(
                technicianId = backStackEntry.arguments?.getString("id") ?: "",
                onBack = { navController.popBackStack() },
                // After a decision, land on the technicians list (flow F7)
                onDecided = { _, _ ->
                    navController.navigate(AdminRoutes.TECHNICIANS) {
                        popUpTo(AdminRoutes.HOME)
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(AdminRoutes.BOOKINGS) {
            AdminBookingsScreen(
                onNavigateTab = navigateAdminTab,
                onOpenBooking = { id -> navController.navigate("${AdminRoutes.BOOKING}/$id") },
                onReviewNext = openTechnicianReview,
            )
        }

        composable("${AdminRoutes.BOOKING}/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStackEntry ->
            AdminBookingDetailScreen(
                bookingId = backStackEntry.arguments?.getString("id") ?: "",
                onBack = { navController.popBackStack() },
                onOpenTechnician = openTechnicianReview,
            )
        }

        composable(AdminRoutes.CATEGORIES) {
            AdminCategoriesScreen(onBack = { navController.popBackStack() })
        }

        composable(AdminRoutes.MORE) {
            val authViewModel: AuthViewModel = hiltViewModel()
            AdminMoreScreen(
                onNavigateTab = navigateAdminTab,
                onReviewNext = openTechnicianReview,
                onOpenCategories = { navController.navigate(AdminRoutes.CATEGORIES) },
                onOpenUsers = { navController.navigate(AdminRoutes.USERS) },
                onOpenPricing = { navController.navigate(AdminRoutes.PRICING) },
                onOpenPlans = { navController.navigate(AdminRoutes.PLANS) },
                onLogout = { logoutToLogin(authViewModel) },
            )
        }

        composable(AdminRoutes.PLANS) {
            AdminPlansScreen(onBack = { navController.popBackStack() })
        }

        composable(AdminRoutes.PRICING) {
            AdminPricingScreen(onBack = { navController.popBackStack() }, onOpenCategories = { navController.navigate(AdminRoutes.CATEGORIES) })
        }

        composable(AdminRoutes.USERS) {
            AdminUsersScreen(
                onBack = { navController.popBackStack() },
                onOpenUser = { id -> navController.navigate("${AdminRoutes.USER}/$id") },
            )
        }

        composable("${AdminRoutes.USER}/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStackEntry ->
            AdminUserDetailScreen(
                userId = backStackEntry.arguments?.getString("id") ?: "",
                onBack = { navController.popBackStack() },
            )
        }
    }
}
