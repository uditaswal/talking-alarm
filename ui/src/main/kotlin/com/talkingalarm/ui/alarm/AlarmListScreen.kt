package com.talkingalarm.ui.alarm

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.ui.common.EmptyStateView
import com.talkingalarm.ui.common.formatNextTrigger
import com.talkingalarm.ui.common.formatSchedule
import com.talkingalarm.ui.common.formatTime
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

@Composable
fun AlarmListScreen(
    dependencies: AppDependencies,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val alarms by dependencies.repositories.alarms.alarms.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val pendingRings by dependencies.repositories.pendingRings.pending.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val scope = rememberCoroutineScope()

    var nextTrigger by remember { mutableStateOf<ZonedDateTime?>(null) }

    LaunchedEffect(alarms, pendingRings) {
        val triggers = alarms
            .filter { it.enabled }
            .mapNotNull { alarm -> dependencies.alarmActions.nextTrigger(alarm) }
        nextTrigger = triggers.minByOrNull { it.toInstant() }
    }

    AlarmListContent(
        alarms = alarms,
        nextTrigger = nextTrigger,
        is24Hour = is24Hour,
        onToggleAlarm = { id, enabled ->
            scope.launch { dependencies.alarmActions.setEnabled(id, enabled) }
        },
        onAddAlarm = onAddAlarm,
        onEditAlarm = onEditAlarm,
        modifier = modifier,
    )
}

@Composable
internal fun AlarmListContent(
    alarms: List<Alarm>,
    nextTrigger: ZonedDateTime?,
    is24Hour: Boolean,
    onToggleAlarm: (Long, Boolean) -> Unit,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (alarms.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.Alarm,
                title = "No alarms yet",
                subtitle = "Tap + to add a talking alarm.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "next_alarm_header") {
                    NextAlarmBanner(
                        nextTrigger = nextTrigger,
                        is24Hour = is24Hour,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                items(items = alarms, key = { it.id }) { alarm ->
                    AlarmCard(
                        alarm = alarm,
                        is24Hour = is24Hour,
                        onClick = { onEditAlarm(alarm.id) },
                        onToggle = { enabled -> onToggleAlarm(alarm.id, enabled) },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onAddAlarm,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .size(60.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Add alarm",
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun NextAlarmBanner(
    nextTrigger: ZonedDateTime?,
    is24Hour: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Alarm,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "Next alarm",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = nextTrigger?.let {
                    formatNextTrigger(it, ZonedDateTime.now(it.zone), is24Hour)
                } ?: "No upcoming alarm",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    is24Hour: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val contentAlpha = if (alarm.enabled) 1f else 0.65f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatTime(alarm.time, is24Hour),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                )
                Spacer(Modifier.height(4.dp))
                val summary = buildString {
                    if (alarm.label.isNotBlank()) {
                        append(alarm.label)
                        append(" · ")
                    }
                    append(formatSchedule(alarm.schedule))
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = alarm.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedTrackColor = MaterialTheme.colorScheme.outline,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )
        }
    }
}

@Preview(showBackground = true, name = "Alarms - Sunrise")
@Composable
private fun AlarmListSunrisePreview() {
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AlarmListContent(
                alarms = PreviewFakes.sampleAlarms,
                nextTrigger = ZonedDateTime.now().plusDays(1).withHour(6).withMinute(30),
                is24Hour = true,
                onToggleAlarm = { _, _ -> },
                onAddAlarm = {},
                onEditAlarm = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Alarms - Midnight")
@Composable
private fun AlarmListMidnightPreview() {
    TalkingAlarmTheme(ThemeMode.MIDNIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AlarmListContent(
                alarms = PreviewFakes.sampleAlarms,
                nextTrigger = ZonedDateTime.now().plusDays(1).withHour(6).withMinute(30),
                is24Hour = true,
                onToggleAlarm = { _, _ -> },
                onAddAlarm = {},
                onEditAlarm = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Alarms - Pure Black")
@Composable
private fun AlarmListPureBlackPreview() {
    TalkingAlarmTheme(ThemeMode.PURE_BLACK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AlarmListContent(
                alarms = PreviewFakes.sampleAlarms,
                nextTrigger = ZonedDateTime.now().plusDays(1).withHour(6).withMinute(30),
                is24Hour = true,
                onToggleAlarm = { _, _ -> },
                onAddAlarm = {},
                onEditAlarm = {},
            )
        }
    }
}
