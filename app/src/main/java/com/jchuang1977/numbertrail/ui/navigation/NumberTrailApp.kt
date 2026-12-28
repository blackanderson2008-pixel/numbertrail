package com.jchuang1977.numbertrail.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.jchuang1977.numbertrail.AppContainer
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.ui.AppViewModel
import com.jchuang1977.numbertrail.ui.campaign.CampaignMapScreen
import com.jchuang1977.numbertrail.ui.daily.DailyHubScreen
import com.jchuang1977.numbertrail.ui.ladder.LadderScreen
import com.jchuang1977.numbertrail.ui.play.PlayLaunchArgs
import com.jchuang1977.numbertrail.ui.play.PlayMode
import com.jchuang1977.numbertrail.ui.play.PlayScreen
import com.jchuang1977.numbertrail.ui.play.PlayViewModel
import com.jchuang1977.numbertrail.ui.practice.PracticeScreen
import com.jchuang1977.numbertrail.ui.settings.SettingsScreen
import com.jchuang1977.numbertrail.ui.theme.NumberTrailTheme
import kotlinx.serialization.Serializable

@Serializable
data object DailyRoute

@Serializable
data object CampaignRoute

@Serializable
data object PracticeRoute

@Serializable
data object LadderRoute

@Serializable
data object SettingsRoute

@Serializable
data class PlayRoute(
    val modeName: String,
    val dateIso: String = "",
    val stageIndex: Int = 0,
    val gridSize: Int = 5,
    val campaignLevel: Int = 1,
    val withArrows: Boolean = false,
    val withPortals: Boolean = false,
    val withBlind: Boolean = false
)

@Composable
fun NumberTrailApp(container: AppContainer) {
    val appViewModel: AppViewModel = viewModel(
        factory = AppViewModel.Factory(
            store = container.preferencesStore,
            rewardedAdGateway = container.rewardedAdGateway
        )
    )
    val progress by appViewModel.progress.collectAsStateWithLifecycle()
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val selectedDailyDate by appViewModel.selectedDailyDate.collectAsStateWithLifecycle()
    val dailySnackbarRes by appViewModel.dailySnackbarRes.collectAsStateWithLifecycle()
    val isPrivacyOptionsRequired by appViewModel.isPrivacyOptionsRequired.collectAsStateWithLifecycle()

    NumberTrailTheme(
        themeMode = settings.themeMode,
        boardThemeId = settings.boardTheme,
        language = settings.language
    ) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val showBottomBar = currentDestination?.let { dest ->
            dest.hasRoute<DailyRoute>() ||
                dest.hasRoute<CampaignRoute>() ||
                dest.hasRoute<PracticeRoute>() ||
                dest.hasRoute<LadderRoute>()
        } ?: true

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = currentDestination?.hasRoute<DailyRoute>() == true,
                            onClick = {
                                navController.navigate(DailyRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_daily), maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = currentDestination?.hasRoute<CampaignRoute>() == true,
                            onClick = {
                                navController.navigate(CampaignRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.Map, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_campaign), maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = currentDestination?.hasRoute<PracticeRoute>() == true,
                            onClick = {
                                navController.navigate(PracticeRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.GridView, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_practice), maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = currentDestination?.hasRoute<LadderRoute>() == true,
                            onClick = {
                                navController.navigate(LadderRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_ladder), maxLines = 1) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = DailyRoute,
                modifier = if (showBottomBar) Modifier.padding(innerPadding) else Modifier
            ) {
                composable<DailyRoute> {
                    DailyHubScreen(
                        progress = progress,
                        selectedDate = selectedDailyDate,
                        snackbarMessageRes = dailySnackbarRes,
                        onConsumeSnackbar = appViewModel::onConsumeDailySnackbar,
                        onSelectDate = appViewModel::selectDailyDate,
                        onWatchAdToRescueStreak = appViewModel::onWatchAdToRescueStreak,
                        onDismissStreakRescue = appViewModel::onDismissStreakRescue,
                        onPlayStage = { date, stageIndex ->
                            navController.navigate(
                                PlayRoute(
                                    modeName = PlayMode.DAILY.name,
                                    dateIso = date.toString(),
                                    stageIndex = stageIndex
                                )
                            )
                        },
                        onOpenSettings = { navController.navigate(SettingsRoute) }
                    )
                }

                composable<CampaignRoute> {
                    CampaignMapScreen(
                        progress = progress,
                        onPlayLevel = { gridSize, level ->
                            navController.navigate(
                                PlayRoute(
                                    modeName = PlayMode.CAMPAIGN.name,
                                    gridSize = gridSize,
                                    campaignLevel = level
                                )
                            )
                        }
                    )
                }

                composable<PracticeRoute> {
                    PracticeScreen(
                        progress = progress,
                        onStartPractice = { size, arrows, portals, blind ->
                            navController.navigate(
                                PlayRoute(
                                    modeName = PlayMode.PRACTICE.name,
                                    gridSize = size,
                                    withArrows = arrows,
                                    withPortals = portals,
                                    withBlind = blind
                                )
                            )
                        }
                    )
                }

                composable<LadderRoute> {
                    LadderScreen(
                        progress = progress,
                        settings = settings,
                        onSelectBoardTheme = appViewModel::setBoardTheme
                    )
                }

                composable<SettingsRoute> {
                    SettingsScreen(
                        settings = settings,
                        isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                        onBack = { navController.popBackStack() },
                        onSetThemeMode = appViewModel::setThemeMode,
                        onSetLanguage = appViewModel::setLanguage,
                        onSetHaptics = appViewModel::setHapticsEnabled,
                        onSetSound = appViewModel::setSoundEnabled,
                        onSetDeadEndAssist = appViewModel::setDeadEndAssistEnabled,
                        onOpenPrivacyOptions = appViewModel::onShowPrivacyOptions,
                        onResetProgress = appViewModel::resetProgress
                    )
                }

                composable<PlayRoute> { backStackEntry ->
                    val route: PlayRoute = backStackEntry.toRoute()
                    val mode = runCatching { PlayMode.valueOf(route.modeName) }.getOrDefault(PlayMode.DAILY)
                    val args = PlayLaunchArgs(
                        mode = mode,
                        dateIso = route.dateIso,
                        stageIndex = route.stageIndex,
                        gridSize = route.gridSize,
                        campaignLevel = route.campaignLevel,
                        withArrows = route.withArrows,
                        withPortals = route.withPortals,
                        withBlind = route.withBlind
                    )
                    val playViewModel: PlayViewModel = viewModel(
                        key = args.modeKey,
                        factory = PlayViewModel.Factory(
                            args = args,
                            store = container.preferencesStore,
                            soundEngine = container.soundEngine,
                            rewardedAdGateway = container.rewardedAdGateway
                        )
                    )
                    PlayScreen(
                        viewModel = playViewModel,
                        userProgress = progress,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
