package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.configureAppCheck
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.DayFlowRepository
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsForLanguage
import com.example.notifications.ReminderNotificationHelper
import com.example.sensors.StepCounterManager
import com.example.ui.auth.AuthScreen
import com.example.ui.navigation.AssistantRoute
import com.example.ui.navigation.FoodScannerRoute
import com.example.ui.navigation.GpsTrackerRoute
import com.example.ui.navigation.GymRoute
import com.example.ui.navigation.HabitsRoute
import com.example.ui.navigation.HealthRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.PlannerRoute
import com.example.ui.navigation.ProfileRoute
import com.example.ui.navigation.SmartCameraRoute
import com.example.ui.navigation.StatisticsRoute
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.FoodScannerScreen
import com.example.ui.screens.GpsTrackerScreen
import com.example.ui.screens.GymScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.HealthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SmartCameraScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.theme.DayFlowTheme
import com.example.viewmodel.AiAssistantViewModel
import com.example.viewmodel.GymViewModel
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.ScannerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST be configured before enableEdgeToEdge/setContent/Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            DayFlowAppRoot()
        }
    }
}

private data class BottomNavTab(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
private fun DayFlowAppRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val prefsStore = remember(appContext) { UserPreferencesStore(appContext) }

    val savedThemeMode by prefsStore.themeModeFlow.collectAsStateWithLifecycle(initialValue = "light")
    val savedLanguage by prefsStore.languageFlow.collectAsStateWithLifecycle(initialValue = "en")

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user != null) {
        NotificationPermissionRequester()
    }
    if (user == null) {
        val dark = when (ThemeMode.fromValue(savedThemeMode)) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
        }
        val strings = stringsForLanguage(savedLanguage)
        val dir = if (savedLanguage == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(
            LocalAppStrings provides strings,
            LocalLayoutDirection provides dir
        ) {
            DayFlowTheme(darkTheme = dark) {
                AuthScreen(
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )
            }
        }
        return
    }

    key(user.uid) {
        val mainViewModel: MainViewModel = viewModel(
            key = "main_${user.uid}",
            factory = viewModelFactory {
                initializer {
                    MainViewModel(
                        repository = DayFlowRepository(appContext),
                        prefs = prefsStore,
                        currentUserId = user.uid,
                        initialDisplayName = user.displayName ?: "Friend",
                        initialEmail = user.email,
                        initialPhotoUrl = user.photoUrl?.toString()
                    )
                }
            }
        )
        val aiViewModel: AiAssistantViewModel = viewModel(key = "ai_${user.uid}")
        val scannerViewModel: ScannerViewModel = viewModel(key = "scan_${user.uid}")
        val gymViewModel: GymViewModel = viewModel(key = "gym_${user.uid}")
        val stepCounterManager = remember(appContext, prefsStore) {
            StepCounterManager(appContext, prefsStore)
        }

        val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
        val remoteProfile = (profileState as? UiState.Success)?.data
        val activeTheme = remoteProfile?.themeMode ?: savedThemeMode
        val activeLang = remoteProfile?.language ?: savedLanguage

        val notificationSettings by mainViewModel.notificationSettings.collectAsStateWithLifecycle()
        LaunchedEffect(notificationSettings) {
            ReminderNotificationHelper.scheduleAllReminders(appContext, notificationSettings)
        }

        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(mainViewModel) {
            mainViewModel.events.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }

        val dark = when (ThemeMode.fromValue(activeTheme)) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
        }
        val strings = stringsForLanguage(activeLang)
        val dir = if (activeLang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

        CompositionLocalProvider(
            LocalAppStrings provides strings,
            LocalLayoutDirection provides dir
        ) {
            DayFlowTheme(darkTheme = dark) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = backStackEntry?.destination

                val bottomTabs = listOf(
                    BottomNavTab(HomeRoute, strings.navHome, Icons.Rounded.Home, "nav_home"),
                    BottomNavTab(PlannerRoute, strings.navPlanner, Icons.Rounded.CalendarMonth, "nav_planner"),
                    BottomNavTab(AssistantRoute, strings.navAssistant, Icons.Rounded.AutoAwesome, "nav_assistant"),
                    BottomNavTab(HealthRoute, strings.navHealth, Icons.Rounded.Favorite, "nav_health"),
                    BottomNavTab(ProfileRoute, strings.navProfile, Icons.Rounded.Person, "nav_profile")
                )

                val showBottomBar = currentDestination?.let { dest ->
                    dest.hasRoute(HomeRoute::class) ||
                        dest.hasRoute(PlannerRoute::class) ||
                        dest.hasRoute(AssistantRoute::class) ||
                        dest.hasRoute(HealthRoute::class) ||
                        dest.hasRoute(ProfileRoute::class)
                } ?: true

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                bottomTabs.forEach { tab ->
                                    val selected = when (tab.route) {
                                        is HomeRoute -> currentDestination?.hasRoute(HomeRoute::class) == true
                                        is PlannerRoute -> currentDestination?.hasRoute(PlannerRoute::class) == true
                                        is AssistantRoute -> currentDestination?.hasRoute(AssistantRoute::class) == true
                                        is HealthRoute -> currentDestination?.hasRoute(HealthRoute::class) == true
                                        is ProfileRoute -> currentDestination?.hasRoute(ProfileRoute::class) == true
                                        else -> false
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    mainViewModel = mainViewModel,
                                    stepCounterManager = stepCounterManager,
                                    onOpenAssistant = { navController.navigate(AssistantRoute) },
                                    onOpenPlanner = { navController.navigate(PlannerRoute) },
                                    onOpenProfile = { navController.navigate(ProfileRoute) },
                                    onOpenGym = { navController.navigate(GymRoute) },
                                    onOpenFoodScanner = { navController.navigate(FoodScannerRoute) },
                                    onOpenGpsTracker = { navController.navigate(GpsTrackerRoute) },
                                    onOpenSmartCamera = { navController.navigate(SmartCameraRoute) },
                                    onOpenHabits = { navController.navigate(HabitsRoute) },
                                    onOpenStats = { navController.navigate(StatisticsRoute) },
                                    onOpenHealth = { navController.navigate(HealthRoute) }
                                )
                            }
                            composable<PlannerRoute> {
                                PlannerScreen(
                                    mainViewModel = mainViewModel,
                                    aiViewModel = aiViewModel,
                                    onOpenHabits = { navController.navigate(HabitsRoute) }
                                )
                            }
                            composable<AssistantRoute> {
                                AiAssistantScreen(
                                    mainViewModel = mainViewModel,
                                    aiViewModel = aiViewModel
                                )
                            }
                            composable<HealthRoute> {
                                HealthScreen(
                                    mainViewModel = mainViewModel,
                                    stepCounterManager = stepCounterManager,
                                    onOpenGym = { navController.navigate(GymRoute) },
                                    onOpenFoodScanner = { navController.navigate(FoodScannerRoute) },
                                    onOpenGpsTracker = { navController.navigate(GpsTrackerRoute) },
                                    onOpenStats = { navController.navigate(StatisticsRoute) }
                                )
                            }
                            composable<ProfileRoute> {
                                ProfileScreen(mainViewModel = mainViewModel)
                            }
                            composable<GymRoute> {
                                GymScreen(
                                    mainViewModel = mainViewModel,
                                    gymViewModel = gymViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<FoodScannerRoute> {
                                FoodScannerScreen(
                                    mainViewModel = mainViewModel,
                                    scannerViewModel = scannerViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<GpsTrackerRoute> {
                                GpsTrackerScreen(
                                    mainViewModel = mainViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<SmartCameraRoute> {
                                SmartCameraScreen(
                                    mainViewModel = mainViewModel,
                                    scannerViewModel = scannerViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<HabitsRoute> {
                                HabitsScreen(
                                    mainViewModel = mainViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<StatisticsRoute> {
                                StatisticsScreen(
                                    mainViewModel = mainViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
