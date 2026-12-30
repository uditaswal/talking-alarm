package com.talkingalarm.ui.alarm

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
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.PhraseOrder
import com.talkingalarm.core.contract.Ringtone
import com.talkingalarm.core.contract.Schedule
import com.talkingalarm.core.contract.SoundType
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.ui.common.SectionHeader
import com.talkingalarm.ui.common.TimePickerDialog
import com.talkingalarm.ui.common.formatPhraseOrder
import com.talkingalarm.ui.common.formatSoundType
import com.talkingalarm.ui.common.formatTime
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.roundToInt

private val SnoozeOptions = listOf(5, 10, 15, 20, 30)

@Composable
fun AlarmEditorScreen(
    alarmId: Long?,
    dependencies: AppDependencies,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val scope = rememberCoroutineScope()

    var draft by remember {
        mutableStateOf(
            Alarm(
                time = LocalTime.of(7, 0),
                schedule = Schedule.Once(),
            ),
        )
    }
    var loaded by remember { mutableStateOf(false) }
    var ringtones by remember { mutableStateOf<List<Ringtone>>(emptyList()) }
    var isPreviewing by remember { mutableStateOf(false) }

    LaunchedEffect(alarmId) {
        val settings = dependencies.repositories.settings.current()
        draft = if (alarmId != null && alarmId > 0L) {
            dependencies.repositories.alarms.get(alarmId)
                ?: Alarm(time = LocalTime.of(7, 0), snoozeMinutes = settings.defaultSnoozeMinutes)
        } else {
            Alarm(time = LocalTime.of(7, 0), snoozeMinutes = settings.defaultSnoozeMinutes)
        }
        loaded = true
    }

    LaunchedEffect(Unit) {
        ringtones = dependencies.sounds.ringtones()
    }

    DisposableEffect(Unit) {
        onDispose { dependencies.alarmActions.stopPreview() }
    }

    if (!loaded) return

    AlarmEditorContent(
        alarm = draft,
        isExisting = alarmId != null && alarmId > 0L,
        is24Hour = is24Hour,
        ringtones = ringtones,
        isPreviewing = isPreviewing,
        onAlarmChange = { draft = it },
        onTogglePreview = {
            if (isPreviewing) {
                dependencies.alarmActions.stopPreview()
                isPreviewing = false
            } else {
                dependencies.alarmActions.preview(draft)
                isPreviewing = true
            }
        },
        onSave = {
            dependencies.alarmActions.stopPreview()
            scope.launch {
                dependencies.alarmActions.save(draft)
                onDone()
            }
        },
        onDelete = {
            dependencies.alarmActions.stopPreview()
            if (alarmId != null && alarmId > 0L) {
                scope.launch {
                    dependencies.alarmActions.delete(alarmId)
                    onDone()
                }
            }
        },
        onBack = {
            dependencies.alarmActions.stopPreview()
            onDone()
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AlarmEditorContent(
    alarm: Alarm,
    isExisting: Boolean,
    is24Hour: Boolean,
    ringtones: List<Ringtone>,
    isPreviewing: Boolean,
    onAlarmChange: (Alarm) -> Unit,
    onTogglePreview: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTimePicker by remember { mutableStateOf(false) }
    var showRingtonePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isExisting) "Edit alarm" else "New alarm") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isExisting) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete alarm")
                        }
                    }
                    IconButton(onClick = onSave) {
                        Icon(Icons.Filled.Check, contentDescription = "Save alarm")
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
                    .clickable { showTimePicker = true },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatTime(alarm.time, is24Hour),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap to change time",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            SectionHeader("Repeat")
            SchedulePicker(
                schedule = alarm.schedule,
                onScheduleChange = { onAlarmChange(alarm.copy(schedule = it)) },
            )

            SectionHeader("Label")
            OutlinedTextField(
                value = alarm.label,
                onValueChange = { onAlarmChange(alarm.copy(label = it)) },
                placeholder = { Text("Spoken as typed (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionHeader("Sound")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SoundType.entries.forEach { sound ->
                    FilterChip(
                        selected = alarm.sound == sound,
                        onClick = { onAlarmChange(alarm.copy(sound = sound)) },
                        label = { Text(formatSoundType(sound)) },
                    )
                }
            }

            if (alarm.sound == SoundType.RINGTONE) {
                Spacer(Modifier.height(8.dp))
                val selectedTitle = ringtones.find { it.uri == alarm.ringtoneUri }?.title
                    ?: "Default alarm"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showRingtonePicker = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ringtone", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            selectedTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (alarm.sound == SoundType.TALKING) {
                SectionHeader("Phrase order")
                PhraseOrder.entries.forEach { order ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlarmChange(alarm.copy(phraseOrder = order)) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = alarm.phraseOrder == order,
                            onClick = { onAlarmChange(alarm.copy(phraseOrder = order)) },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(formatPhraseOrder(order), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onTogglePreview,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (isPreviewing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isPreviewing) "Stop preview" else "Preview sound")
            }

            SectionHeader("Volume & vibration")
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
                    value = alarm.volumePercent.toFloat(),
                    onValueChange = {
                        onAlarmChange(alarm.copy(volumePercent = it.roundToInt().coerceIn(0, 100)))
                    },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${alarm.volumePercent}%",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SwitchRow(
                title = "Gradual volume increase",
                subtitle = "Start quietly and build up",
                checked = alarm.gradualVolume,
                onCheckedChange = { onAlarmChange(alarm.copy(gradualVolume = it)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                title = "Vibrate",
                subtitle = "Vibrate while ringing",
                checked = alarm.vibrate,
                onCheckedChange = { onAlarmChange(alarm.copy(vibrate = it)) },
            )

            SectionHeader("Snooze length")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SnoozeOptions.forEach { minutes ->
                    FilterChip(
                        selected = alarm.snoozeMinutes == minutes,
                        onClick = { onAlarmChange(alarm.copy(snoozeMinutes = minutes)) },
                        label = { Text("$minutes min") },
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initialTime = alarm.time,
            is24Hour = is24Hour,
            title = "Alarm time",
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
                onAlarmChange(alarm.copy(time = picked))
                showTimePicker = false
            },
        )
    }

    if (showRingtonePicker) {
        RingtonePickerDialog(
            ringtones = ringtones,
            selectedUri = alarm.ringtoneUri,
            onSelect = { uri ->
                onAlarmChange(alarm.copy(ringtoneUri = uri))
                showRingtonePicker = false
            },
            onDismiss = { showRingtonePicker = false },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete alarm?") },
            text = { Text("This alarm will be removed permanently.") },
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
private fun SwitchRow(
    title: String,
    subtitle: String,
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
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun RingtonePickerDialog(
    ringtones: List<Ringtone>,
    selectedUri: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose ringtone") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(null) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selectedUri == null, onClick = { onSelect(null) })
                    Spacer(Modifier.width(8.dp))
                    Text("Default alarm")
                }
                ringtones.forEach { ringtone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(ringtone.uri) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedUri == ringtone.uri,
                            onClick = { onSelect(ringtone.uri) },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(ringtone.title)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Preview(showBackground = true, name = "Alarm Editor - Sunrise")
@Composable
private fun AlarmEditorSunrisePreview() {
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        AlarmEditorContent(
            alarm = PreviewFakes.sampleAlarms.first(),
            isExisting = true,
            is24Hour = true,
            ringtones = emptyList(),
            isPreviewing = false,
            onAlarmChange = {},
            onTogglePreview = {},
            onSave = {},
            onDelete = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Alarm Editor - Midnight")
@Composable
private fun AlarmEditorMidnightPreview() {
    TalkingAlarmTheme(ThemeMode.MIDNIGHT) {
        AlarmEditorContent(
            alarm = PreviewFakes.sampleAlarms.first(),
            isExisting = false,
            is24Hour = false,
            ringtones = emptyList(),
            isPreviewing = true,
            onAlarmChange = {},
            onTogglePreview = {},
            onSave = {},
            onDelete = {},
            onBack = {},
        )
    }
}
