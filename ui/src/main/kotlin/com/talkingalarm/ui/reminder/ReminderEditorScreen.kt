package com.talkingalarm.ui.reminder

import android.text.format.DateFormat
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.Reminder
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.ui.common.ErrorStateView
import com.talkingalarm.ui.common.SectionHeader
import com.talkingalarm.ui.common.TimePickerDialog
import com.talkingalarm.ui.common.formatTime
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val IntervalOptions = listOf(5, 15, 60)

@Composable
fun ReminderEditorScreen(
    reminderId: Long?,
    dependencies: AppDependencies,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf(Reminder()) }
    var loaded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reminderId) {
        loadError = null
        if (reminderId != null && reminderId > 0L) {
            val found = runCatching { dependencies.repositories.reminders.get(reminderId) }
                .getOrElse {
                    loadError = it.message ?: "Failed to load reminder."
                    loaded = true
                    return@LaunchedEffect
                }
            if (found == null) {
                loadError = "This reminder no longer exists."
            } else {
                draft = found
            }
        } else {
            draft = Reminder()
        }
        loaded = true
    }

    if (!loaded) return

    ReminderEditorContent(
        reminder = draft,
        isExisting = reminderId != null && reminderId > 0L,
        is24Hour = is24Hour,
        loadError = loadError,
        onReminderChange = { draft = it },
        onSave = {
            scope.launch {
                dependencies.reminderActions.save(draft)
                onDone()
            }
        },
        onDelete = {
            if (reminderId != null && reminderId > 0L) {
                scope.launch {
                    dependencies.reminderActions.delete(reminderId)
                    onDone()
                }
            }
        },
        onBack = onDone,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReminderEditorContent(
    reminder: Reminder,
    isExisting: Boolean,
    is24Hour: Boolean,
    loadError: String?,
    onReminderChange: (Reminder) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isExisting) "Edit reminder" else "New reminder") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (loadError == null) {
                        if (isExisting) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete reminder")
                            }
                        }
                        IconButton(
                            onClick = {
                                if (reminder.days.isEmpty()) {
                                    validationError = "Choose at least one day."
                                } else {
                                    validationError = null
                                    onSave()
                                }
                            },
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = "Save reminder")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        if (loadError != null) {
            ErrorStateView(
                title = "Reminder unavailable",
                message = loadError,
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SectionHeader("Speak every")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IntervalOptions.forEach { minutes ->
                    FilterChip(
                        selected = reminder.intervalMinutes == minutes,
                        onClick = { onReminderChange(reminder.copy(intervalMinutes = minutes)) },
                        label = { Text("$minutes min") },
                    )
                }
            }

            SectionHeader("Time window")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimeWindowCard(
                    label = "Start",
                    timeText = formatTime(reminder.start, is24Hour),
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f),
                )
                TimeWindowCard(
                    label = "End",
                    timeText = formatTime(reminder.end, is24Hour),
                    onClick = { showEndPicker = true },
                    modifier = Modifier.weight(1f),
                )
            }
            if (reminder.end.isBefore(reminder.start)) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This window crosses midnight.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            SectionHeader("Days")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DayOfWeek.entries.forEach { day ->
                    val selected = day in reminder.days
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected) reminder.days - day else reminder.days + day
                            validationError = null
                            onReminderChange(reminder.copy(days = updated))
                        },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.US)) },
                    )
                }
            }
            if (validationError != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            SectionHeader("Label")
            OutlinedTextField(
                value = reminder.label,
                onValueChange = { onReminderChange(reminder.copy(label = it)) },
                placeholder = { Text("Optional phrase") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionHeader("Volume")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(12.dp))
                Slider(
                    value = reminder.volumePercent.toFloat(),
                    onValueChange = {
                        onReminderChange(
                            reminder.copy(volumePercent = it.roundToInt().coerceIn(0, 100)),
                        )
                    },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text("${reminder.volumePercent}%", style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (showStartPicker) {
        TimePickerDialog(
            initialTime = reminder.start,
            is24Hour = is24Hour,
            title = "Start time",
            onDismiss = { showStartPicker = false },
            onConfirm = { picked ->
                onReminderChange(reminder.copy(start = picked))
                showStartPicker = false
            },
        )
    }

    if (showEndPicker) {
        TimePickerDialog(
            initialTime = reminder.end,
            is24Hour = is24Hour,
            title = "End time",
            onDismiss = { showEndPicker = false },
            onConfirm = { picked ->
                onReminderChange(reminder.copy(end = picked))
                showEndPicker = false
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete reminder?") },
            text = { Text("This reminder schedule will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun TimeWindowCard(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Preview(showBackground = true, name = "Reminder Editor - Sunrise")
@Composable
private fun ReminderEditorSunrisePreview() {
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        ReminderEditorContent(
            reminder = PreviewFakes.sampleReminders.first(),
            isExisting = true,
            is24Hour = false,
            loadError = null,
            onReminderChange = {},
            onSave = {},
            onDelete = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Reminder Editor - Error")
@Composable
private fun ReminderEditorErrorPreview() {
    TalkingAlarmTheme(ThemeMode.MIDNIGHT) {
        ReminderEditorContent(
            reminder = Reminder(),
            isExisting = true,
            is24Hour = true,
            loadError = "This reminder no longer exists.",
            onReminderChange = {},
            onSave = {},
            onDelete = {},
            onBack = {},
        )
    }
}
