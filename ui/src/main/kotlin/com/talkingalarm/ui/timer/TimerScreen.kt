package com.talkingalarm.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.core.contract.TimerLogic
import com.talkingalarm.core.contract.TimerState
import com.talkingalarm.core.contract.TimerStatus
import com.talkingalarm.ui.common.EmptyStateView
import com.talkingalarm.ui.common.formatTimerMillis
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun TimerScreen(
    dependencies: AppDependencies,
    modifier: Modifier = Modifier,
) {
    val timers by dependencies.repositories.timers.timers.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val scope = rememberCoroutineScope()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val hasRunning = timers.any { it.status == TimerStatus.RUNNING }

    LaunchedEffect(hasRunning) {
        nowMillis = System.currentTimeMillis()
        while (hasRunning) {
            delay(200L)
            nowMillis = System.currentTimeMillis()
        }
    }

    TimerScreenContent(
        timers = timers,
        timerLogic = dependencies.timerLogic,
        nowMillis = nowMillis,
        onCreate = { durationMillis, label ->
            scope.launch { dependencies.timerActions.create(durationMillis, label) }
        },
        onStart = { id -> scope.launch { dependencies.timerActions.start(id) } },
        onPause = { id -> scope.launch { dependencies.timerActions.pause(id) } },
        onReset = { id -> scope.launch { dependencies.timerActions.reset(id) } },
        onDelete = { id -> scope.launch { dependencies.timerActions.delete(id) } },
        modifier = modifier,
    )
}

@Composable
internal fun TimerScreenContent(
    timers: List<TimerState>,
    timerLogic: TimerLogic,
    nowMillis: Long,
    onCreate: (Long, String) -> Unit,
    onStart: (Long) -> Unit,
    onPause: (Long) -> Unit,
    onReset: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        if (timers.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.HourglassEmpty,
                title = "No timers yet",
                subtitle = "Tap + to create a countdown timer.",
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
                items(items = timers, key = { it.id }) { rawTimer ->
                    val timer = timerLogic.settle(rawTimer, nowMillis)
                    val remaining = timerLogic.remaining(timer, nowMillis)
                    TimerCard(
                        timer = timer,
                        remainingMillis = remaining,
                        onStart = { onStart(timer.id) },
                        onPause = { onPause(timer.id) },
                        onReset = { onReset(timer.id) },
                        onDelete = { onDelete(timer.id) },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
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
                contentDescription = "Add timer",
                modifier = Modifier.size(28.dp),
            )
        }
    }

    if (showCreateDialog) {
        CreateTimerDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { durationMillis, label ->
                onCreate(durationMillis, label)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun TimerCard(
    timer: TimerState,
    remainingMillis: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusText = when (timer.status) {
        TimerStatus.IDLE -> "Ready"
        TimerStatus.RUNNING -> "Running"
        TimerStatus.PAUSED -> "Paused"
        TimerStatus.FINISHED -> "Finished"
    }
    val statusColor = when (timer.status) {
        TimerStatus.RUNNING, TimerStatus.FINISHED -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = timer.label.ifBlank { "Timer" },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete timer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = formatTimerMillis(remainingMillis),
                style = MaterialTheme.typography.displayMedium,
                color = if (timer.status == TimerStatus.FINISHED) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (timer.status) {
                    TimerStatus.RUNNING -> {
                        Button(
                            onClick = onPause,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pause")
                        }
                    }
                    TimerStatus.IDLE, TimerStatus.PAUSED -> {
                        Button(
                            onClick = onStart,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (timer.status == TimerStatus.PAUSED) "Resume" else "Start")
                        }
                    }
                    TimerStatus.FINISHED -> Unit
                }

                if (timer.status != TimerStatus.IDLE) {
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reset")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTimerDialog(
    onDismiss: () -> Unit,
    onCreate: (Long, String) -> Unit,
) {
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(5) }
    var seconds by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("") }

    val totalMillis = ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    DurationUnitStepper(
                        unit = "hr",
                        value = hours,
                        onDecrement = { if (hours > 0) hours-- },
                        onIncrement = { if (hours < 23) hours++ },
                    )
                    DurationUnitStepper(
                        unit = "min",
                        value = minutes,
                        onDecrement = { if (minutes > 0) minutes-- },
                        onIncrement = { if (minutes < 59) minutes++ },
                    )
                    DurationUnitStepper(
                        unit = "sec",
                        value = seconds,
                        onDecrement = { if (seconds > 0) seconds-- },
                        onIncrement = { if (seconds < 59) seconds++ },
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1, 5, 10, 15, 30).forEach { presetMin ->
                        AssistChip(
                            onClick = {
                                hours = 0
                                minutes = presetMin
                                seconds = 0
                            },
                            label = { Text("${presetMin}m") },
                        )
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    placeholder = { Text("Label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = totalMillis > 0L,
                onClick = { onCreate(totalMillis, label.trim()) },
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DurationUnitStepper(
    unit: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(onClick = onIncrement) {
            Icon(Icons.Filled.Add, contentDescription = "Increase $unit")
        }
        Text(
            text = String.format(Locale.US, "%02d", value),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalIconButton(onClick = onDecrement) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease $unit")
        }
    }
}

@Preview(showBackground = true, name = "Timers - Sunrise")
@Composable
private fun TimerSunrisePreview() {
    val deps = PreviewFakes.dependencies(timers = PreviewFakes.sampleTimers)
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        Surface(color = MaterialTheme.colorScheme.background) {
            TimerScreenContent(
                timers = PreviewFakes.sampleTimers,
                timerLogic = deps.timerLogic,
                nowMillis = 0L,
                onCreate = { _, _ -> },
                onStart = {},
                onPause = {},
                onReset = {},
                onDelete = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Timers - Empty Pure Black")
@Composable
private fun TimerEmptyPreview() {
    val deps = PreviewFakes.dependencies(timers = emptyList())
    TalkingAlarmTheme(ThemeMode.PURE_BLACK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            TimerScreenContent(
                timers = emptyList(),
                timerLogic = deps.timerLogic,
                nowMillis = 0L,
                onCreate = { _, _ -> },
                onStart = {},
                onPause = {},
                onReset = {},
                onDelete = {},
            )
        }
    }
}
