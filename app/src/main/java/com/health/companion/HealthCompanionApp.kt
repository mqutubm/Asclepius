package com.health.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonalInjury
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.health.companion.core.designsystem.component.GlassPanel
import com.health.companion.feature.assistant.AssistantRoute
import com.health.companion.feature.auth.LoginScreen
import com.health.companion.feature.dashboard.DashboardRoute
import com.health.companion.feature.log.LogScreen
import com.health.companion.feature.reports.ReportsScreen

@Composable
fun HealthCompanionApp(appViewModel: AppViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val startDestination = if (appViewModel.isSignedIn) {
        AppDestination.Dashboard.route
    } else {
        AppDestination.Login.route
    }
    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val mainDestinations = listOf(AppDestination.Dashboard, AppDestination.Assistant, AppDestination.Log, AppDestination.Reports)
    // Compare on the base route (before any "?arg=" suffix) so destinations with
    // optional arguments (e.g. assistant?insight=...) still match their tab.
    val currentBaseRoute = currentDestination?.route?.substringBefore("?")
    val showBottomBar = currentBaseRoute in mainDestinations.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    mainDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentDestination?.hierarchy?.any { it.route?.substringBefore("?") == destination.route } == true,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) },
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
            composable(AppDestination.Login.route) {
                LoginScreen(
                    onSignedIn = {
                        navController.navigate(AppDestination.Dashboard.route) {
                            popUpTo(AppDestination.Login.route) { inclusive = true }
                        }
                    },
                )
            }
            composable(AppDestination.Onboarding.route) {
                OnboardingScreen(
                    onContinue = {
                        navController.navigate(AppDestination.Dashboard.route) {
                            popUpTo(AppDestination.Onboarding.route) { inclusive = true }
                        }
                    },
                )
            }
            composable(AppDestination.Dashboard.route) {
                DashboardRoute(
                    onOpenAssistant = { suggestion ->
                        // Push the suggestion through the event bus BEFORE navigating, so the
                        // composer is pre-filled even when Navigation restores the Assistant
                        // tab's saved state (where the "insight" nav arg isn't re-delivered).
                        // The nav arg stays as a fallback for the fresh-navigation case.
                        appViewModel.postChatHint(suggestion)
                        // Use bottom-nav semantics so Assistant stays a single top-level
                        // destination: tapping Dashboard afterwards returns there directly,
                        // and tab state is saved/restored across switches.
                        navController.navigate("${AppDestination.Assistant.route}?insight=${Uri.encode(suggestion)}") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onSignOut = {
                        appViewModel.signOut()
                        navController.navigate(AppDestination.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                )
            }
            composable(
                route = "${AppDestination.Assistant.route}?insight={insight}",
                arguments = listOf(
                    navArgument("insight") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { backStackEntry ->
                AssistantRoute(
                    onOpenMentalSupport = { navController.navigate(AppDestination.MentalSupport.route) },
                    initialMessage = backStackEntry.arguments?.getString("insight"),
                )
            }
            composable(AppDestination.Log.route) {
                LogScreen()
            }
            composable(AppDestination.Reports.route) {
                ReportsScreen(
                    onAskHakeem = { insight ->
                        navController.navigate("${AppDestination.Assistant.route}?insight=${Uri.encode(insight)}")
                    },
                )
            }
            composable(AppDestination.MentalSupport.route) {
                MentalSupportRoute()
            }
            composable(AppDestination.Settings.route) {
                SettingsScreen()
            }
        }
    }
}

private sealed class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    data object Login : AppDestination("login", "Login", Icons.Default.Login)
    data object Onboarding : AppDestination("onboarding", "Onboarding", Icons.Default.TipsAndUpdates)
    data object Dashboard : AppDestination("dashboard", "Dashboard", Icons.Default.Dashboard)
    data object Assistant : AppDestination("assistant", "Assistant", Icons.Default.ChatBubbleOutline)
    data object MentalSupport : AppDestination("mental_support", "Support", Icons.Default.HealthAndSafety)
    data object Settings : AppDestination("settings", "Settings", Icons.Default.Settings)
    data object Reports : AppDestination("reports", "Reports", Icons.Default.Description)
    data object Log : AppDestination("log", "Log", Icons.Default.EditNote)
}

@Composable
private fun OnboardingScreen(onContinue: () -> Unit) {
    val features = listOf(
        Triple(Icons.Default.ChatBubbleOutline, "Adaptive AI guidance", "Endocrine and mental wellness support that responds to biometrics, sleep, and mood."),
        Triple(Icons.Default.Devices, "Wearable-ready monitoring", "Health Connect, Wear OS, Fitbit, Samsung, and BLE extension points are built in."),
        Triple(Icons.Default.Security, "Private by design", "Local-first storage, clinical disclaimers, and clear guardrails for sensitive health data."),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF082033), Color(0xFF0E4A5C), Color(0xFF5CC7C4)),
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = Color.White.copy(alpha = 0.12f),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                            Icon(
                                imageVector = Icons.Default.HealthAndSafety,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(20.dp)
                                    .size(34.dp),
                                tint = Color.White,
                            )
                        }
                        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.14f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(Color(0xFF56F39A), CircleShape),
                                )
                                Text("Adaptive care system", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("AI Health Companion", style = MaterialTheme.typography.displayLarge, color = Color.White)
                            Text(
                                "Premium health intelligence that turns live readings, recovery, and emotional patterns into one calm clinical view.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.9f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingStatCard(value = "24/7", label = "Context aware")
                            OnboardingStatCard(value = "3", label = "Care layers")
                        }
                    }
                }
            }
            items(features) { (icon, title, body) ->
                OnboardingFeatureCard(
                    icon = icon,
                    title = title,
                    body = body,
                )
            }
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Medical disclaimer", style = MaterialTheme.typography.titleMedium, color = Color(0xFF0E2740))
                        Text(
                            "This app supports healthy decision-making but does not replace licensed medical care, diagnosis, or emergency response.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF536C81),
                        )
                    }
                }
            }
            item {
                FilledTonalButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                    Text("Enter companion")
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.7f)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = Color(0xFF0C8FA6),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color(0xFF0E2740))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF536C81))
            }
        }
    }
}

@Composable
private fun OnboardingStatCard(
    value: String,
    label: String,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.14f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))
        }
    }
}

@Composable
private fun MentalSupportRoute(viewModel: MentalSupportViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFF5FBFB), Color(0xFFEAF7F5))))
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            GlassPanel {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Mental health support", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF10273F))
                    Text(
                        "Mood tracking, stress journaling, and gentle support prompts live here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF5E7588),
                    )
                }
            }
        }
        item {
            GlassPanel {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Today's reflection", style = MaterialTheme.typography.titleLarge, color = Color(0xFF10273F))
                    Text(uiState.reflection, style = MaterialTheme.typography.bodyLarge, color = Color(0xFF345267))
                }
            }
        }
        items(uiState.journalEntries, key = { it.id }) { entry ->
            GlassPanel {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mood ${entry.moodScore} / 100", style = MaterialTheme.typography.titleMedium, color = Color(0xFF10273F))
                    Text(entry.journal, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5E7588))
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    var remindersEnabled by rememberSaveable { mutableStateOf(true) }
    var privacyMode by rememberSaveable { mutableStateOf(true) }
    var emergencyAlerts by rememberSaveable { mutableStateOf(true) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFF4FAFC), Color(0xFFEAF5F9))))
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            GlassPanel {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Settings & safety", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF10273F))
                    Text(
                        "Privacy, notifications, reminders, and clinical guardrails are centralized here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF5B7387),
                    )
                }
            }
        }
        item {
            SettingToggle(
                title = "Medication reminders",
                icon = Icons.Default.NotificationsActive,
                checked = remindersEnabled,
                onCheckedChange = { remindersEnabled = it },
            )
        }
        item {
            SettingToggle(
                title = "Privacy lock",
                icon = Icons.Default.Security,
                checked = privacyMode,
                onCheckedChange = { privacyMode = it },
            )
        }
        item {
            SettingToggle(
                title = "Emergency alerts",
                icon = Icons.Default.PersonalInjury,
                checked = emergencyAlerts,
                onCheckedChange = { emergencyAlerts = it },
            )
        }
        item {
            GlassPanel {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Medical disclaimer", style = MaterialTheme.typography.titleLarge, color = Color(0xFF10273F))
                    Text(
                        "AI Health Companion is an informational support tool. It does not provide diagnosis, emergency triage, or a substitute for licensed care.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF60778A),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    GlassPanel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.72f)) {
                    Icon(icon, contentDescription = null, modifier = Modifier.padding(10.dp), tint = Color(0xFF0C8FA6))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color(0xFF10273F))
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}