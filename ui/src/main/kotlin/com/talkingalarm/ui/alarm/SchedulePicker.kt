package com.talkingalarm.ui.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.talkingalarm.core.contract.Schedule
import com.talkingalarm.ui.common.formatDate
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

private val MonthlyOrdinals = listOf(
    1 to "1st",
    2 to "2nd",
    3 to "3rd",
    4 to "4th",
    -1 to "Last",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SchedulePicker(
    schedule: Schedule,
    onScheduleChange: (Schedule) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = schedule is Schedule.Once,
                onClick = { onScheduleChange(Schedule.Once()) },
                label = { Text("Once") },
            )
            FilterChip(
                selected = schedule is Schedule.Daily,
                onClick = { onScheduleChange(Schedule.Daily) },
                label = { Text("Daily") },
            )
            FilterChip(
                selected = schedule is Schedule.Weekly,
                onClick = {
                    val existing = (schedule as? Schedule.Weekly)?.days
                        ?: setOf(
                            DayOfWeek.MONDAY,
                            DayOfWeek.TUESDAY,
                            DayOfWeek.WEDNESDAY,
                            DayOfWeek.THURSDAY,
                            DayOfWeek.FRIDAY,
                        )
                    onScheduleChange(Schedule.Weekly(existing))
                },
                label = { Text("Weekdays") },
            )
            FilterChip(
                selected = schedule is Schedule.EveryNDays,
                onClick = {
                    val current = schedule as? Schedule.EveryNDays
                    onScheduleChange(
                        current ?: Schedule.EveryNDays(interval = 2, start = LocalDate.now()),
                    )
                },
                label = { Text("Every N days") },
            )
            FilterChip(
                selected = schedule is Schedule.MonthlyWeekday,
                onClick = {
                    val current = schedule as? Schedule.MonthlyWeekday
                    onScheduleChange(
                        current ?: Schedule.MonthlyWeekday(ordinal = 1, day = DayOfWeek.MONDAY),
                    )
                },
                label = { Text("Monthly weekday") },
            )
            FilterChip(
                selected = schedule is Schedule.MonthlyDate,
                onClick = {
                    val current = schedule as? Schedule.MonthlyDate
                    onScheduleChange(
                        current ?: Schedule.MonthlyDate(dayOfMonth = LocalDate.now().dayOfMonth),
                    )
                },
                label = { Text("Monthly date") },
            )
        }

        Spacer(Modifier.height(10.dp))

        when (schedule) {
            is Schedule.Once -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Text(
                            schedule.date?.let { "Date: ${formatDate(it)}" }
                                ?: "Pick date (optional)",
                        )
                    }
                    if (schedule.date != null) {
                        TextButton(onClick = { onScheduleChange(Schedule.Once(null)) }) {
                            Text("Clear")
                        }
                    }
                }
            }

            Schedule.Daily -> Unit

            is Schedule.Weekly -> {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day in schedule.days
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val updated =
                                    if (selected) schedule.days - day else schedule.days + day
                                if (updated.isNotEmpty()) {
                                    onScheduleChange(Schedule.Weekly(updated))
                                }
                            },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.US)) },
                        )
                    }
                }
            }

            is Schedule.EveryNDays -> {
                NumberStepperRow(
                    label = "Repeat every",
                    valueText = if (schedule.interval == 1) "1 day" else "${schedule.interval} days",
                    onDecrement = {
                        if (schedule.interval > 1) {
                            onScheduleChange(schedule.copy(interval = schedule.interval - 1))
                        }
                    },
                    onIncrement = {
                        if (schedule.interval < 365) {
                            onScheduleChange(schedule.copy(interval = schedule.interval + 1))
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showDatePicker = true }) {
                    Text("Start date: ${formatDate(schedule.start)}")
                }
            }

            is Schedule.MonthlyWeekday -> {
                Text(
                    text = "Occurrence",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MonthlyOrdinals.forEach { (ord, label) ->
                        FilterChip(
                            selected = schedule.ordinal == ord,
                            onClick = { onScheduleChange(schedule.copy(ordinal = ord)) },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Day of week",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = schedule.day == day,
                            onClick = { onScheduleChange(schedule.copy(day = day)) },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.US)) },
                        )
                    }
                }
            }

            is Schedule.MonthlyDate -> {
                NumberStepperRow(
                    label = "Day of month",
                    valueText = "Day ${schedule.dayOfMonth}",
                    onDecrement = {
                        if (schedule.dayOfMonth > 1) {
                            onScheduleChange(Schedule.MonthlyDate(schedule.dayOfMonth - 1))
                        }
                    },
                    onIncrement = {
                        if (schedule.dayOfMonth < 31) {
                            onScheduleChange(Schedule.MonthlyDate(schedule.dayOfMonth + 1))
                        }
                    },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Months without this date are skipped.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showDatePicker) {
        val currentDate = when (schedule) {
            is Schedule.Once -> schedule.date ?: LocalDate.now()
            is Schedule.EveryNDays -> schedule.start
            else -> LocalDate.now()
        }
        val initialMillis = currentDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = dateState.selectedDateMillis?.let {
                            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        } ?: currentDate
                        when (schedule) {
                            is Schedule.Once -> onScheduleChange(Schedule.Once(selected))
                            is Schedule.EveryNDays -> onScheduleChange(schedule.copy(start = selected))
                            else -> Unit
                        }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = dateState)
        }
    }
}

@Composable
private fun NumberStepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.titleMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = onDecrement) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = onIncrement) {
                Icon(Icons.Filled.Add, contentDescription = "Increase")
            }
        }
    }
}
