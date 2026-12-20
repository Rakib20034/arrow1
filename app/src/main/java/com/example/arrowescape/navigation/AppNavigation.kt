package com.example.arrowescape.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.arrowescape.core.theme.ArrowEscapeTheme
import com.example.arrowescape.core.theme.LocalArrowPalette
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.ui.gameplay.GameplayScreen
import com.example.arrowescape.ui.home.HomeScreen
import com.example.arrowescape.ui.levels.LevelsScreen
import com.example.arrowescape.ui.profile.ProfileScreen
import com.example.arrowescape.ui.settings.SettingsScreen
import com.example.arrowescape.viewmodel.GameViewModel

object Routes {
    const val HOME = "home"
    const val LEVELS = "levels"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val GAMEPLAY = "gameplay"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    NavTab(Routes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(Routes.LEVELS, "Levels", Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_levels"),
    NavTab(Routes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
    NavTab(Routes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun ArrowEscapeApp(viewModel: GameViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val activeSnapshot by viewModel.activeSnapshot.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val isTodayDailyCompleted by viewModel.isTodayDailyCompleted.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val isGeneratingLevel by viewModel.isGeneratingLevel.collectAsStateWithLifecycle()
    val hintEmptyMessage by viewModel.hintEmptyMessage.collectAsStateWithLifecycle()
    val powerUpMessage by viewModel.powerUpMessage.collectAsStateWithLifecycle()
    val isSuperSolving by viewModel.isSuperSolving.collectAsStateWithLifecycle()
    val perfTelemetry by viewModel.perfTelemetry.collectAsStateWithLifecycle()

    ArrowEscapeTheme(themeMode = settings.themeMode) {
        val palette = LocalArrowPalette.current
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
        val showChrome = currentRoute != Routes.GAMEPLAY

        fun navigateToTab(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = palette.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showChrome && !useRail) {
                        NavigationBar(
                            containerColor = palette.secondaryBackground,
                            tonalElevation = 0.dp,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        val showBadge = tab.route == Routes.HOME && !isTodayDailyCompleted
                                        BadgedBox(
                                            badge = {
                                                if (showBadge) {
                                                    Badge(
                                                        containerColor = palette.accentBlue,
                                                        modifier = Modifier.size(8.dp)
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = palette.primaryLavender,
                                        selectedTextColor = palette.primaryLavender,
                                        unselectedIconColor = palette.secondaryText,
                                        unselectedTextColor = palette.secondaryText,
                                        indicatorColor = palette.controlBackground
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showChrome && useRail) {
                        NavigationRail(
                            containerColor = palette.secondaryBackground,
                            modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                        ) {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        Box {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                            if (tab.route == Routes.HOME && !isTodayDailyCompleted) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.accentBlue)
                                                )
                                            }
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = palette.primaryLavender,
                                        selectedTextColor = palette.primaryLavender,
                                        unselectedIconColor = palette.secondaryText,
                                        unselectedTextColor = palette.secondaryText,
                                        indicatorColor = palette.controlBackground
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .then(if (showChrome) Modifier.statusBarsPadding() else Modifier)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.HOME
                        ) {
                            composable(Routes.HOME) {
                                HomeScreen(
                                    progress = progress,
                                    activeSnapshot = activeSnapshot,
                                    isTodayDailyCompleted = isTodayDailyCompleted,
                                    todayDateKey = viewModel.todayDateKey,
                                    onContinueCampaign = {
                                        viewModel.startCampaignLevel(progress.currentCampaignLevel)
                                        navController.navigate(Routes.GAMEPLAY)
                                    },
                                    onResumeSaved = {
                                        if (viewModel.resumeSavedSnapshotIfAny()) {
                                            navController.navigate(Routes.GAMEPLAY)
                                        } else {
                                            viewModel.startCampaignLevel(progress.currentCampaignLevel)
                                            navController.navigate(Routes.GAMEPLAY)
                                        }
                                    },
                                    onStartDaily = {
                                        viewModel.startDailyChallenge()
                                        navController.navigate(Routes.GAMEPLAY)
                                    },
                                    onStartMode = { mode ->
                                        val lvl = when (mode) {
                                            GameMode.RELAXED -> progress.relaxedCompletedCount + 1
                                            GameMode.CHALLENGE -> progress.challengeCompletedCount + 1
                                            else -> progress.currentCampaignLevel
                                        }
                                        viewModel.startModeLevel(mode, lvl)
                                        navController.navigate(Routes.GAMEPLAY)
                                    }
                                )
                            }

                            composable(Routes.LEVELS) {
                                LevelsScreen(
                                    progress = progress,
                                    onSelectLevel = { levelNumber ->
                                        viewModel.startCampaignLevel(levelNumber)
                                        navController.navigate(Routes.GAMEPLAY)
                                    }
                                )
                            }

                            composable(Routes.PROFILE) {
                                ProfileScreen(
                                    progress = progress,
                                    achievements = achievements
                                )
                            }

                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    onToggleSound = viewModel::toggleSound,
                                    onToggleMusic = viewModel::toggleMusic,
                                    onToggleHaptics = viewModel::toggleHaptics,
                                    onSelectAnimationSpeed = viewModel::setAnimationSpeed,
                                    onSelectFrameRate = viewModel::setFrameRatePreference,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onToggleReducedMotion = viewModel::toggleReducedMotion,
                                    onToggleGridGuides = viewModel::toggleGridGuides,
                                    onTogglePerfOverlay = viewModel::togglePerfOverlay,
                                    onSelectLanguage = viewModel::setLanguageCode,
                                    onResetProgress = viewModel::resetProgress
                                )
                            }

                            composable(Routes.GAMEPLAY) {
                                GameplayScreen(
                                    gameState = gameState,
                                    settings = settings,
                                    hintsRemaining = gameState.hintsRemaining,
                                    isGeneratingLevel = isGeneratingLevel,
                                    hintEmptyMessage = hintEmptyMessage,
                                    perfTelemetry = perfTelemetry,
                                    frameMetricsMonitor = viewModel.frameMetricsMonitor,
                                    onArrowTapped = viewModel::onArrowTapped,
                                    onExtractionFinished = viewModel::onExtractionAnimationFinished,
                                    onMistakeFinished = viewModel::onMistakeAnimationFinished,
                                    onRequestHint = viewModel::requestHint,
                                    onDismissHintMessage = viewModel::dismissHintMessage,
                                    onToggleGridGuides = viewModel::toggleGridGuides,
                                    onRestart = viewModel::restartCurrentLevel,
                                    onPause = viewModel::pauseGame,
                                    onResume = viewModel::resumeGame,
                                    onNextLevel = viewModel::advanceToNextLevel,
                                    onBackToMenu = {
                                        viewModel.stopSuperPowerUp(showMessage = false)
                                        navController.popBackStack()
                                    },
                                    autoClearsRemaining = gameState.autoClearsRemaining,
                                    xRaysRemaining = gameState.xRaysRemaining,
                                    heartRefillsRemaining = gameState.heartRefillsRemaining,
                                    isSuperSolving = isSuperSolving,
                                    powerUpMessage = powerUpMessage,
                                    onUseAutoClear = viewModel::useAutoClear,
                                    onUseXRay = viewModel::useXRay,
                                    onUseHeartRefill = viewModel::useHeartRefill,
                                    onActivateSuperPowerUp = viewModel::activateSuperPowerUp,
                                    onStopSuperPowerUp = { viewModel.stopSuperPowerUp(showMessage = true) },
                                    onDismissPowerUpMessage = viewModel::dismissPowerUpMessage
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
