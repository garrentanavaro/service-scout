package com.servicescout.app.ui.technician

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

sealed class TechnicianTab(val route: String, val label: String, val icon: ImageVector) {
    object Home     : TechnicianTab("tech_home",     "Home",     Icons.Default.Home)
    object Jobs     : TechnicianTab("tech_jobs",     "Jobs",     Icons.Default.List)
    object Earnings : TechnicianTab("tech_earnings", "Earnings", Icons.Default.Home)
    object Profile  : TechnicianTab("tech_profile",  "Profile",  Icons.Default.Person)
}

@Composable
fun TechnicianBottomBar(currentRoute: String, onNavigate: (String) -> Unit) {
    val tabs = listOf(TechnicianTab.Home, TechnicianTab.Jobs, TechnicianTab.Earnings, TechnicianTab.Profile)
    NavigationBar {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = { if (currentRoute != tab.route) onNavigate(tab.route) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) }
            )
        }
    }
}
