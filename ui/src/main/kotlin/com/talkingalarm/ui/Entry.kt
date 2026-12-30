package com.talkingalarm.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.AppSettings
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.ui.alarm.AlarmEditorScreen
import com.talkingalarm.ui.alarm.AlarmListScreen
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.reminder.ReminderEditorScreen
import com.talkingalarm.ui.reminder.ReminderListScreen
import com.talkingalarm.ui.ringing.RingingScreenContent
import com.talkingalarm.ui.settings.SettingsScreen
import com.talkingalarm.ui.setup.PhoneSetupScreen
import com.talkingalarm.ui.stopwatch.StopwatchScreen
import com.talkingalarm.ui.theme.RingingDarkTheme
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import com.talkingalarm.ui.timer.TimerScreen

private enum class TopTab(
    val route: String,
    val label: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    ALARM(
        route = "alarms",
        label = "Alarm",
        title = "Alarms",
        selectedIcon = Icons.Filled.Alarm,
        unselectedIcon = Icons.Outlined.Alarm,
    ),
    REMINDERS(
        route = "reminders",
        label = "Reminders",
        title = "Reminders",
        selectedIcon = Icons.Filled.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsActive,
    ),
    TIMER(
        route = "timer",
        label = "Timer",
        title = "Timer",
        selectedIcon = Icons.Filled.HourglassBottom,
        unselectedIcon = Icons.Outlined.HourglassEmpty,
    ),
    STOPWATCH(
        route = "stopwatch",
        label = "Stopwatch",
        title = "Stopwatch",
        selectedIcon = Icons.Filled.Timer,
        unselectedIcon = Icons.Outlined.Timer,
    ),
}

private const val ROUTE_ALARM_EDITOR = "alarm_editor?id={id}"
private const val ROUTE_REMINDER_EDITOR = "reminder_editor?id={id}"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_PHONE_SETUP = "phone_setup"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TalkingAlarmApp(dependencies: AppDependencies) {
    val settings by dependencies.repositories.settings.settings.collectAsStateWithLifecycle(
        initialValue = AppSettings(),
    )

    TalkingAlarmTheme(themeMode = settings.theme) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val activeTab = TopTab.entries.find { tab ->
            currentDestination?.hierarchy?.any { it.route == tab.route } == true
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (activeTab != null) {
                    TopAppBar(
                        title = {
                            Text(
                                text = activeTab.title,
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        },
                        actions = {
                            IconButton(onClick = { dependencies.alarmActions.sayTimeNow() }) {
                                Icon(
                                    imageVector = Icons.Filled.RecordVoiceOver,
                                    contentDescription = "Say the time now",
                                )
                            }
                            IconButton(onClick = { navController.navigate(ROUTE_SETTINGS) }) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Settings",
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                            actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                }
            },
            bottomBar = {
                if (activeTab != null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        TopTab.entries.forEach { tab ->
                            val selected = activeTab == tab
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
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = TopTab.ALARM.route,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(TopTab.ALARM.route) {
                    AlarmListScreen(
                        dependencies = dependencies,
                        onAddAlarm = { navController.navigate("alarm_editor?id=-1") },
                        onEditAlarm = { id -> navController.navigate("alarm_editor?id=$id") },
                    )
                }
                composable(TopTab.REMINDERS.route) {
                    ReminderListScreen(
                        dependencies = dependencies,
                        onAddReminder = { navController.navigate("reminder_editor?id=-1") },
                        onEditReminder = { id -> navController.navigate("reminder_editor?id=$id") },
                    )
                }
                composable(TopTab.TIMER.route) {
                    TimerScreen(dependencies = dependencies)
                }
                composable(TopTab.STOPWATCH.route) {
                    StopwatchScreen(dependencies = dependencies)
                }
                composable(
                    route = ROUTE_ALARM_EDITOR,
                    arguments = listOf(
                        navArgument("id") {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                    ),
                ) { entry ->
                    val rawId = entry.arguments?.getLong("id") ?: -1L
                    AlarmEditorScreen(
                        alarmId = rawId.takeIf { it > 0L },
                        dependencies = dependencies,
                        onDone = { navController.popBackStack() },
                    )
                }
                composable(
                    route = ROUTE_REMINDER_EDITOR,
                    arguments = listOf(
                        navArgument("id") {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                    ),
                ) { entry ->
                    val rawId = entry.arguments?.getLong("id") ?: -1L
                    ReminderEditorScreen(
                        reminderId = rawId.takeIf { it > 0L },
                        dependencies = dependencies,
                        onDone = { navController.popBackStack() },
                    )
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        dependencies = dependencies,
                        onOpenPhoneSetup = { navController.navigate(ROUTE_PHONE_SETUP) },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(ROUTE_PHONE_SETUP) {
                    PhoneSetupScreen(
                        dependencies = dependencies,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

/** Always dark. [time] is already formatted for the phone's 12/24-hour setting. */
@Composable
fun RingingScreen(time: String, label: String, onSnooze: () -> Unit, onStop: () -> Unit) {
    RingingDarkTheme {
        RingingScreenContent(
            time = time,
            label = label,
            onSnooze = onSnooze,
            onStop = onStop,
        )
    }
}

@Preview(showBackground = true, name = "App - Sunrise")
@Composable
private fun TalkingAlarmAppSunrisePreview() {
    TalkingAlarmApp(PreviewFakes.dependencies(settings = AppSettings(theme = ThemeMode.SUNRISE)))
}

@Preview(showBackground = true, name = "App - Midnight")
@Composable
private fun TalkingAlarmAppMidnightPreview() {
    TalkingAlarmApp(PreviewFakes.dependencies(settings = AppSettings(theme = ThemeMode.MIDNIGHT)))
}

@Preview(showBackground = true, name = "App - Pure Black")
@Composable
private fun TalkingAlarmAppPureBlackPreview() {
    TalkingAlarmApp(PreviewFakes.dependencies(settings = AppSettings(theme = ThemeMode.PURE_BLACK)))
}
