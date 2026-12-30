package com.talkingalarm.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.AppSettings
import com.talkingalarm.core.contract.ButtonAction
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.ui.common.SectionHeader
import com.talkingalarm.ui.common.formatButtonAction
import com.talkingalarm.ui.common.formatThemeMode
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import kotlinx.coroutines.launch

private val RetryAttemptOptions = listOf(1, 2, 3, 4, 5)
private val RetryIntervalOptions = listOf(2, 5, 10, 15)
private val RingDurationOptions = listOf(30, 60, 90, 120)
private val UpcomingNoticeOptions = listOf(0, 15, 30, 60)
private val DefaultSnoozeOptions = listOf(5, 10, 15, 20, 30)

@Composable
fun SettingsScreen(
    dependencies: AppDependencies,
    onOpenPhoneSetup: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by dependencies.repositories.settings.settings.collectAsStateWithLifecycle(
        initialValue = AppSettings(),
    )
    val scope = rememberCoroutineScope()

    SettingsContent(
        settings = settings,
        onUpdate = { transform ->
            scope.launch { dependencies.repositories.settings.update(transform) }
        },
        onOpenPhoneSetup = onOpenPhoneSetup,
        onBack = onBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SettingsContent(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onOpenPhoneSetup: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPhoneSetup),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Phone setup", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Permissions, battery, autostart, voice & test ring",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionHeader("Theme")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.theme == mode,
                        onClick = { onUpdate { it.copy(theme = mode) } },
                        label = { Text(formatThemeMode(mode)) },
                    )
                }
            }

            SectionHeader("Power & volume buttons")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ButtonAction.entries.forEach { action ->
                    FilterChip(
                        selected = settings.buttonAction == action,
                        onClick = { onUpdate { it.copy(buttonAction = action) } },
                        label = { Text(formatButtonAction(action)) },
                    )
                }
            }

            SectionHeader("Default snooze")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DefaultSnoozeOptions.forEach { minutes ->
                    FilterChip(
                        selected = settings.defaultSnoozeMinutes == minutes,
                        onClick = { onUpdate { it.copy(defaultSnoozeMinutes = minutes) } },
                        label = { Text("$minutes min") },
                    )
                }
            }

            SectionHeader("Ignored alarm retry policy")
            Text(
                text = "Total rings",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RetryAttemptOptions.forEach { count ->
                    FilterChip(
                        selected = settings.ringAttempts == count,
                        onClick = { onUpdate { it.copy(ringAttempts = count) } },
                        label = { Text("$count") },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Time between retries",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RetryIntervalOptions.forEach { minutes ->
                    FilterChip(
                        selected = settings.retryMinutes == minutes,
                        onClick = { onUpdate { it.copy(retryMinutes = minutes) } },
                        label = { Text("$minutes min") },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Duration of each ring",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RingDurationOptions.forEach { seconds ->
                    FilterChip(
                        selected = settings.ringSeconds == seconds,
                        onClick = { onUpdate { it.copy(ringSeconds = seconds) } },
                        label = { Text("${seconds}s") },
                    )
                }
            }

            SectionHeader("Upcoming alarm notice")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UpcomingNoticeOptions.forEach { minutes ->
                    FilterChip(
                        selected = settings.upcomingNoticeMinutes == minutes,
                        onClick = { onUpdate { it.copy(upcomingNoticeMinutes = minutes) } },
                        label = { Text(if (minutes == 0) "Off" else "$minutes min before") },
                    )
                }
            }

            SectionHeader("Alarms: silent, DND & calls")
            SettingSwitchRow(
                title = "Ring when phone is silent",
                checked = settings.alarmsRingWhenSilent,
                onCheckedChange = { v -> onUpdate { it.copy(alarmsRingWhenSilent = v) } },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingSwitchRow(
                title = "Ring during Do Not Disturb",
                checked = settings.alarmsRingInDnd,
                onCheckedChange = { v -> onUpdate { it.copy(alarmsRingInDnd = v) } },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingSwitchRow(
                title = "Vibrate & quiet beep during calls",
                checked = settings.alarmsQuietInCall,
                onCheckedChange = { v -> onUpdate { it.copy(alarmsQuietInCall = v) } },
            )

            SectionHeader("Reminders: silent, DND & calls")
            SettingSwitchRow(
                title = "Stay quiet when phone is silent",
                checked = settings.remindersQuietWhenSilent,
                onCheckedChange = { v -> onUpdate { it.copy(remindersQuietWhenSilent = v) } },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingSwitchRow(
                title = "Stay quiet during Do Not Disturb",
                checked = settings.remindersQuietInDnd,
                onCheckedChange = { v -> onUpdate { it.copy(remindersQuietInDnd = v) } },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingSwitchRow(
                title = "Stay quiet during calls",
                checked = settings.remindersQuietInCall,
                onCheckedChange = { v -> onUpdate { it.copy(remindersQuietInCall = v) } },
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Preview(showBackground = true, name = "Settings - Sunrise")
@Composable
private fun SettingsSunrisePreview() {
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        SettingsContent(
            settings = AppSettings(),
            onUpdate = {},
            onOpenPhoneSetup = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Settings - Pure Black")
@Composable
private fun SettingsPureBlackPreview() {
    TalkingAlarmTheme(ThemeMode.PURE_BLACK) {
        SettingsContent(
            settings = AppSettings(theme = ThemeMode.PURE_BLACK),
            onUpdate = {},
            onOpenPhoneSetup = {},
            onBack = {},
        )
    }
}
