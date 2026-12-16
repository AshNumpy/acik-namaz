package com.aciknamaz.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.ui.calendar.CalendarScreen
import com.aciknamaz.app.ui.home.HomeScreen
import com.aciknamaz.app.ui.location.LocationPickerScreen
import com.aciknamaz.app.ui.onboarding.OnboardingScreen
import com.aciknamaz.app.ui.qibla.QiblaScreen
import com.aciknamaz.app.ui.settings.NotificationDetailScreen
import com.aciknamaz.app.ui.settings.SettingsScreen
import com.aciknamaz.app.ui.theme.NamazTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Ana Sayfa", Icons.Outlined.Schedule),
    Tab("calendar", "Takvim", Icons.Outlined.CalendarMonth),
    Tab("qibla", "Kıble", Icons.Outlined.Explore),
    Tab("settings", "Ayarlar", Icons.Outlined.Settings),
)

@Composable
fun AcikNamazApp(startOnboarding: Boolean = false) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == null || tabs.any { it.route == currentRoute }
    val startDestination = remember { if (startOnboarding) "onboarding" else "home" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEach { tab ->
                        val colors = NamazTheme.colors
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.foreground,
                                selectedTextColor = colors.foreground,
                                indicatorColor = colors.surfaceVariant,
                                unselectedIconColor = colors.mutedForeground,
                                unselectedTextColor = colors.mutedForeground,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding),
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate("home") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    },
                )
            }
            composable("home") {
                HomeScreen(
                    onOpenLocation = { navController.navigate("location") },
                    onOpenSettings = {
                        navController.navigate("settings") {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable("calendar") { CalendarScreen() }
            composable("qibla") { QiblaScreen() }
            composable("settings") {
                SettingsScreen(
                    onOpenLocation = { navController.navigate("location") },
                    onOpenNotification = { key -> navController.navigate("notification/${key.name}") },
                )
            }
            composable("location") {
                LocationPickerScreen(
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("notification/{timeKey}") { entry ->
                val key = entry.arguments?.getString("timeKey")
                    ?.let { runCatching { TimeKey.valueOf(it) }.getOrNull() }
                if (key != null) {
                    NotificationDetailScreen(timeKey = key, onBack = { navController.popBackStack() })
                }
            }
        }
    }
}
