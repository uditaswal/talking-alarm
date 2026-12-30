package com.talkingalarm.ui.stopwatch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.StopwatchState
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.core.contract.TimerLogic
import com.talkingalarm.ui.common.formatStopwatchMillis
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StopwatchScreen(
    dependencies: AppDependencies,
    modifier: Modifier = Modifier,
) {
    val stopwatch by dependencies.repositories.timers.stopwatch.collectAsStateWithLifecycle(
        initialValue = StopwatchState(),
    )
    val scope = rememberCoroutineScope()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val isRunning = stopwatch.runningSinceEpochMillis != null

    LaunchedEffect(isRunning) {
        nowMillis = System.currentTimeMillis()
        while (isRunning) {
            delay(50L)
            nowMillis = System.currentTimeMillis()
        }
    }

    StopwatchScreenContent(
        stopwatch = stopwatch,
        timerLogic = dependencies.timerLogic,
        nowMillis = nowMillis,
        onStart = { scope.launch { dependencies.timerActions.startStopwatch() } },
        onPause = { scope.launch { dependencies.timerActions.pauseStopwatch() } },
        onLap = { scope.launch { dependencies.timerActions.lapStopwatch() } },
        onReset = { scope.launch { dependencies.timerActions.resetStopwatch() } },
        modifier = modifier,
    )
}

@Composable
internal fun StopwatchScreenContent(
    stopwatch: StopwatchState,
    timerLogic: TimerLogic,
    nowMillis: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRunning = stopwatch.runningSinceEpochMillis != null
    val elapsedMillis = timerLogic.elapsed(stopwatch, nowMillis)
    val hasProgress = elapsedMillis > 0L || stopwatch.lapsMillis.isNotEmpty()
    val reversedLaps = remember(stopwatch.lapsMillis) {
        stopwatch.lapsMillis.withIndex().reversed()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formatStopwatchMillis(elapsedMillis),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isRunning) {
                Button(
                    onClick = onPause,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Icon(Icons.Filled.Pause, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pause")
                }
                OutlinedButton(
                    onClick = onLap,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Lap")
                }
            } else {
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (hasProgress) "Resume" else "Start")
                }
                if (hasProgress) {
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Reset")
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        if (reversedLaps.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    itemsIndexed(
                        items = reversedLaps,
                        key = { _, entry -> entry.index },
                    ) { listPos, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Lap ${entry.index + 1}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatStopwatchMillis(entry.value),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (listPos < reversedLaps.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Stopwatch - Midnight With Laps")
@Composable
private fun StopwatchLapsPreview() {
    val deps = PreviewFakes.dependencies(stopwatch = PreviewFakes.sampleStopwatch)
    TalkingAlarmTheme(ThemeMode.MIDNIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            StopwatchScreenContent(
                stopwatch = PreviewFakes.sampleStopwatch,
                timerLogic = deps.timerLogic,
                nowMillis = 0L,
                onStart = {},
                onPause = {},
                onLap = {},
                onReset = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Stopwatch - Sunrise Idle")
@Composable
private fun StopwatchIdlePreview() {
    val deps = PreviewFakes.dependencies(stopwatch = StopwatchState())
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        Surface(color = MaterialTheme.colorScheme.background) {
            StopwatchScreenContent(
                stopwatch = StopwatchState(),
                timerLogic = deps.timerLogic,
                nowMillis = 0L,
                onStart = {},
                onPause = {},
                onLap = {},
                onReset = {},
            )
        }
    }
}
