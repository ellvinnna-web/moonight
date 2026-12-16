package com.example

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AlarmScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepScreen
import com.example.ui.screens.SoundScreen
import com.example.ui.screens.SplashOverlay
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.CreamText
import com.example.ui.theme.CreamTextMuted
import com.example.ui.theme.MoonPurpleAccent
import com.example.ui.theme.MoonPurpleContainer
import com.example.ui.theme.MoonightBackgroundBrush
import com.example.ui.theme.MoonightTheme
import com.example.ui.theme.NightNavBar
import com.example.ui.viewmodel.MoonightViewModel
import com.example.util.LocaleHelper
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_ALARM = "alarm"
const val ROUTE_SLEEP = "sleep"
const val ROUTE_STATS = "stats"
const val ROUTE_SOUND = "sound"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_ABOUT = "about"

private data class MoonightNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MoonightTheme {
                MoonightRoot()
            }
        }
    }
}

@Composable
fun MoonightRoot(
    viewModel: MoonightViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity

    val navItems = remember {
        listOf(
            MoonightNavItem(ROUTE_HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            MoonightNavItem(ROUTE_ALARM, R.string.nav_alarm, Icons.Rounded.Alarm, Icons.Outlined.Alarm, "nav_alarm"),
            MoonightNavItem(ROUTE_SLEEP, R.string.nav_sleep, Icons.Rounded.Bedtime, Icons.Outlined.Bedtime, "nav_sleep"),
            MoonightNavItem(ROUTE_STATS, R.string.nav_stats, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats"),
            MoonightNavItem(ROUTE_SOUND, R.string.nav_sound, Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, "nav_sound")
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isSubScreenRoute = currentRoute == ROUTE_SETTINGS || currentRoute == ROUTE_ABOUT
    val isPowerSavingSleep = currentRoute == ROUTE_SLEEP && uiState.activeSleep.startTimeMillis != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (isPowerSavingSleep) Modifier.background(Color(0xFF03050D))
                else Modifier.background(MoonightBackgroundBrush)
            )
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && !isSubScreenRoute) {
                        NavigationBar(
                            containerColor = if (isPowerSavingSleep) Color(0xFF050712) else NightNavBar,
                            contentColor = CreamText,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CreamText,
                                        selectedTextColor = CreamText,
                                        indicatorColor = MoonPurpleContainer,
                                        unselectedIconColor = CreamTextMuted,
                                        unselectedTextColor = CreamTextMuted
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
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
                    if (useNavRail && !isSubScreenRoute) {
                        NavigationRail(
                            containerColor = if (isPowerSavingSleep) Color(0xFF050712) else NightNavBar,
                            contentColor = CreamText
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CreamText,
                                        selectedTextColor = CreamText,
                                        indicatorColor = MoonPurpleAccent.copy(alpha = 0.35f),
                                        unselectedIconColor = CreamTextMuted,
                                        unselectedTextColor = CreamTextMuted
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                uiState = uiState,
                                onNavigateToSleep = { navigateToTab(ROUTE_SLEEP) },
                                onNavigateToAlarm = { navigateToTab(ROUTE_ALARM) },
                                onNavigateToSound = { navigateToTab(ROUTE_SOUND) },
                                onNavigateToAbout = { navController.navigate(ROUTE_SETTINGS) },
                                onPlaySnoreClip = viewModel::togglePlaySnoreClip,
                                onDeleteSnoreClip = viewModel::deleteSnoreClip,
                                onShowMessage = ::showMessage
                            )
                        }
                        composable(ROUTE_ALARM) {
                            AlarmScreen(
                                alarms = uiState.alarms,
                                sessions = uiState.sessions,
                                bedtimeRecState = uiState.bedtimeRecommendations,
                                onRequestBedtimeAi = viewModel::requestBedtimeRecommendations,
                                onSaveAlarm = viewModel::saveAlarm,
                                onToggleAlarm = viewModel::toggleAlarm,
                                onDeleteAlarm = viewModel::deleteAlarm,
                                onScheduleTestAlarm = viewModel::scheduleTestAlarmOneMinute,
                                onShowMessage = ::showMessage,
                                onNavigateToAbout = { navController.navigate(ROUTE_SETTINGS) }
                            )
                        }
                        composable(ROUTE_SLEEP) {
                            SleepScreen(
                                uiState = uiState,
                                hasMicPermission = viewModel::hasMicPermission,
                                onSelectTargetMinutes = viewModel::updateTargetMinutes,
                                onSelectTag = viewModel::updateTagKey,
                                onMicToggle = viewModel::setMicEnabled,
                                onSaveBedtimeReminder = viewModel::saveBedtimeReminder,
                                onStartSleep = viewModel::startSleepTracking,
                                onWakeUpAndSave = viewModel::stopSleepTrackingAndSave,
                                onCancelSleep = viewModel::cancelSleepTracking,
                                onSaveManualSleep = viewModel::saveManualSleepSession,
                                onPlaySnoreClip = viewModel::togglePlaySnoreClip,
                                onDeleteSnoreClip = viewModel::deleteSnoreClip,
                                onShowMessage = ::showMessage,
                                onNavigateToAbout = { navController.navigate(ROUTE_SETTINGS) }
                            )
                        }
                        composable(ROUTE_STATS) {
                            StatsScreen(
                                uiState = uiState,
                                onSelectPeriodDays = viewModel::setStatsPeriodDays,
                                onDeleteSession = viewModel::deleteSleepSession,
                                onNavigateToAbout = { navController.navigate(ROUTE_SETTINGS) }
                            )
                        }
                        composable(ROUTE_SOUND) {
                            SoundScreen(
                                uiState = uiState,
                                onToggleSound = viewModel::toggleSound,
                                onAddLocalAudioUri = viewModel::addCustomAudioTrack,
                                onToggleLocalAudio = viewModel::toggleLocalAudio,
                                onDeleteLocalAudio = viewModel::deleteCustomAudioTrack,
                                onSearchYouTube = viewModel::searchYouTube,
                                onSelectYouTubeVideo = viewModel::selectYouTubeVideo,
                                onYouTubePlaybackChanged = viewModel::onYouTubePlaybackChanged,
                                onCloseYouTubePlayer = viewModel::closeYouTubePlayer,
                                onVolumeChange = viewModel::setSoundVolume,
                                onSelectTimer = viewModel::setSoundTimer,
                                onShowMessage = ::showMessage,
                                onNavigateToAbout = { navController.navigate(ROUTE_SETTINGS) }
                            )
                        }
                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                onSelectLanguage = { lang ->
                                    viewModel.setAppLanguage(lang)
                                    activity?.recreate()
                                },
                                onSaveBedtimeReminder = viewModel::saveBedtimeReminder,
                                onShowMessage = ::showMessage,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_ABOUT) {
                            AboutScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }

        SplashOverlay(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
    }
}
