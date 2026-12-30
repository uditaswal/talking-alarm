package com.talkingalarm.ui.reminder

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
import androidx.compose.material.icons.outlined.NotificationsActive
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.Reminder
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.ui.common.EmptyStateView
import com.talkingalarm.ui.common.ErrorStateView
import com.talkingalarm.ui.common.formatDays
import com.talkingalarm.ui.common.formatTime
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal sealed interface ReminderListUiState {
    data class Content(val reminders: List<Reminder>) : ReminderListUiState
    data class Error(val message: String) : ReminderListUiState
}

@Composable
fun ReminderListScreen(
    dependencies: AppDependencies,
    onAddReminder: () -> Unit,
    onEditReminder: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var retryKey by remember { mutableIntStateOf(0) }
    val uiStateFlow = remember(dependencies, retryKey) {
        dependencies.repositories.reminders.reminders
            .map<List<Reminder>, ReminderListUiState> { ReminderListUiState.Content(it) }
            .catch { emit(ReminderListUiState.Error(it.message ?: "Could not load reminders.")) }
    }
    val uiState by uiStateFlow.collectAsStateWithLifecycle(
        initialValue = ReminderListUiState.Content(emptyList()),
    )
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val scope = rememberCoroutineScope()

    ReminderListContent(
        uiState = uiState,
        is24Hour = is24Hour,
        onToggleReminder = { id, enabled ->
            scope.launch { dependencies.reminderActions.setEnabled(id, enabled) }
        },
        onAddReminder = onAddReminder,
        onEditReminder = onEditReminder,
        onRetry = { retryKey++ },
        modifier = modifier,
    )
}

@Composable
internal fun ReminderListContent(
    uiState: ReminderListUiState,
    is24Hour: Boolean,
    onToggleReminder: (Long, Boolean) -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (uiState) {
            is ReminderListUiState.Error -> {
                ErrorStateView(
                    title = "Couldn't load reminders",
                    message = uiState.message,
                    onRetry = onRetry,
                )
            }
            is ReminderListUiState.Content -> {
                if (uiState.reminders.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.NotificationsActive,
                        title = "No reminders yet",
                        subtitle = "Tap + to add spoken time chimes on a schedule.",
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
                        items(items = uiState.reminders, key = { it.id }) { reminder ->
                            ReminderCard(
                                reminder = reminder,
                                is24Hour = is24Hour,
                                onClick = { onEditReminder(reminder.id) },
                                onToggle = { enabled -> onToggleReminder(reminder.id, enabled) },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddReminder,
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
                contentDescription = "Add reminder",
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    is24Hour: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val contentAlpha = if (reminder.enabled) 1f else 0.65f
    val windowText = buildString {
        append(formatTime(reminder.start, is24Hour))
        append(" – ")
        append(formatTime(reminder.end, is24Hour))
        if (reminder.end.isBefore(reminder.start)) {
            append(" (overnight)")
        }
    }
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
                    text = "Every ${reminder.intervalMinutes} min",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = windowText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                )
                Spacer(Modifier.height(4.dp))
                val detail = buildString {
                    if (reminder.label.isNotBlank()) {
                        append(reminder.label)
                        append(" · ")
                    }
                    append(formatDays(reminder.days))
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = reminder.enabled,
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

@Preview(showBackground = true, name = "Reminders - Sunrise")
@Composable
private fun ReminderListSunrisePreview() {
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        Surface(color = MaterialTheme.colorScheme.background) {
            ReminderListContent(
                uiState = ReminderListUiState.Content(PreviewFakes.sampleReminders),
                is24Hour = false,
                onToggleReminder = { _, _ -> },
                onAddReminder = {},
                onEditReminder = {},
                onRetry = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Reminders - Empty")
@Composable
private fun ReminderListEmptyPreview() {
    TalkingAlarmTheme(ThemeMode.MIDNIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            ReminderListContent(
                uiState = ReminderListUiState.Content(emptyList()),
                is24Hour = true,
                onToggleReminder = { _, _ -> },
                onAddReminder = {},
                onEditReminder = {},
                onRetry = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Reminders - Error")
@Composable
private fun ReminderListErrorPreview() {
    TalkingAlarmTheme(ThemeMode.PURE_BLACK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            ReminderListContent(
                uiState = ReminderListUiState.Error("Storage unavailable."),
                is24Hour = true,
                onToggleReminder = { _, _ -> },
                onAddReminder = {},
                onEditReminder = {},
                onRetry = {},
            )
        }
    }
}
