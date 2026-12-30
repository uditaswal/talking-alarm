package com.talkingalarm.ui.setup

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.SetupCheck
import com.talkingalarm.core.contract.ThemeMode
import com.talkingalarm.ui.common.EmptyStateView
import com.talkingalarm.ui.common.ErrorStateView
import com.talkingalarm.ui.preview.PreviewFakes
import com.talkingalarm.ui.theme.TalkingAlarmTheme
import java.time.LocalTime

internal sealed interface PhoneSetupUiState {
    data class Content(val checks: List<SetupCheck>) : PhoneSetupUiState
    data class Error(val message: String) : PhoneSetupUiState
}

@Composable
fun PhoneSetupScreen(
    dependencies: AppDependencies,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    fun loadChecks(): PhoneSetupUiState = runCatching {
        PhoneSetupUiState.Content(dependencies.setup.checks())
    }.getOrElse {
        PhoneSetupUiState.Error(it.message ?: "Could not inspect phone settings.")
    }

    var uiState by remember { mutableStateOf(loadChecks()) }
    var isTestingRing by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        uiState = loadChecks()
    }

    DisposableEffect(Unit) {
        onDispose { dependencies.alarmActions.stopPreview() }
    }

    PhoneSetupContent(
        uiState = uiState,
        isTestingRing = isTestingRing,
        onFix = { id -> dependencies.setup.fix(id) },
        onRefresh = { uiState = loadChecks() },
        onToggleTestRing = {
            if (isTestingRing) {
                dependencies.alarmActions.stopPreview()
                isTestingRing = false
            } else {
                dependencies.alarmActions.preview(
                    Alarm(
                        time = LocalTime.now(),
                        label = "Test alarm",
                    ),
                )
                isTestingRing = true
            }
        },
        onBack = {
            dependencies.alarmActions.stopPreview()
            onBack()
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhoneSetupContent(
    uiState: PhoneSetupUiState,
    isTestingRing: Boolean,
    onFix: (String) -> Unit,
    onRefresh: () -> Unit,
    onToggleTestRing: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Phone setup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh checks")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        when (uiState) {
            is PhoneSetupUiState.Error -> {
                ErrorStateView(
                    title = "Setup checks failed",
                    message = uiState.message,
                    onRetry = onRefresh,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is PhoneSetupUiState.Content -> {
                if (uiState.checks.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.Build,
                        title = "No setup checks reported",
                        subtitle = "Tap refresh to check permissions again.",
                        modifier = Modifier.padding(innerPadding),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "force_stop_note") {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Text(
                                    text = "Note: If Talking Alarm is force-stopped in Android settings, alarms and reminders cannot ring until you open the app again.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }

                        items(items = uiState.checks, key = { it.id }) { check ->
                            SetupCheckCard(check = check, onFix = { onFix(check.id) })
                        }

                        item(key = "test_ring") {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = onToggleTestRing,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = if (isTestingRing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (isTestingRing) "Stop test ring" else "Test ring")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupCheckCard(
    check: SetupCheck,
    onFix: () -> Unit,
) {
    val (statusIcon, statusTint, statusLabel) = when (check.ok) {
        true -> Triple(Icons.Filled.CheckCircle, MaterialTheme.colorScheme.primary, "Ready")
        false -> Triple(Icons.Filled.Warning, MaterialTheme.colorScheme.error, "Needs attention")
        null -> Triple(Icons.Filled.HelpOutline, MaterialTheme.colorScheme.onSurfaceVariant, "Check manually")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = statusLabel,
                    tint = statusTint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = check.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusTint,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = check.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (check.ok != true) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onFix) {
                    Text(if (check.ok == false) "Fix" else "Open settings")
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Phone Setup - Sunrise")
@Composable
private fun PhoneSetupSunrisePreview() {
    TalkingAlarmTheme(ThemeMode.SUNRISE) {
        PhoneSetupContent(
            uiState = PhoneSetupUiState.Content(PreviewFakes.sampleChecks),
            isTestingRing = false,
            onFix = {},
            onRefresh = {},
            onToggleTestRing = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Phone Setup - Empty")
@Composable
private fun PhoneSetupEmptyPreview() {
    TalkingAlarmTheme(ThemeMode.MIDNIGHT) {
        PhoneSetupContent(
            uiState = PhoneSetupUiState.Content(emptyList()),
            isTestingRing = false,
            onFix = {},
            onRefresh = {},
            onToggleTestRing = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Phone Setup - Error")
@Composable
private fun PhoneSetupErrorPreview() {
    TalkingAlarmTheme(ThemeMode.PURE_BLACK) {
        PhoneSetupContent(
            uiState = PhoneSetupUiState.Error("Permission service unavailable."),
            isTestingRing = false,
            onFix = {},
            onRefresh = {},
            onToggleTestRing = {},
            onBack = {},
        )
    }
}
