package com.talkingalarm.ui.preview

import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.AlarmActions
import com.talkingalarm.core.contract.AlarmRepository
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.contract.AppSettings
import com.talkingalarm.core.contract.PendingRing
import com.talkingalarm.core.contract.PendingRingRepository
import com.talkingalarm.core.contract.Reminder
import com.talkingalarm.core.contract.ReminderActions
import com.talkingalarm.core.contract.ReminderRepository
import com.talkingalarm.core.contract.Repositories
import com.talkingalarm.core.contract.Ringtone
import com.talkingalarm.core.contract.Schedule
import com.talkingalarm.core.contract.SettingsRepository
import com.talkingalarm.core.contract.SetupCheck
import com.talkingalarm.core.contract.SetupChecks
import com.talkingalarm.core.contract.SoundCatalog
import com.talkingalarm.core.contract.StopwatchState
import com.talkingalarm.core.contract.TimerActions
import com.talkingalarm.core.contract.TimerLogic
import com.talkingalarm.core.contract.TimerRepository
import com.talkingalarm.core.contract.TimerState
import com.talkingalarm.core.contract.TimerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

internal object PreviewFakes {

    val sampleAlarms: List<Alarm> = listOf(
        Alarm(
            id = 1L,
            time = LocalTime.of(6, 30),
            schedule = Schedule.Weekly(
                setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY,
                ),
            ),
            label = "Wake up",
            enabled = true,
        ),
        Alarm(
            id = 2L,
            time = LocalTime.of(7, 0),
            schedule = Schedule.Weekly(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
            label = "",
            enabled = false,
        ),
        Alarm(
            id = 3L,
            time = LocalTime.of(8, 30),
            schedule = Schedule.Weekly(
                setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            ),
            label = "Stand-up",
            enabled = true,
        ),
    )

    val sampleReminders: List<Reminder> = listOf(
        Reminder(
            id = 1L,
            intervalMinutes = 60,
            start = LocalTime.of(9, 0),
            end = LocalTime.of(18, 0),
            days = setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
            ),
            label = "Hourly chime",
            enabled = true,
        ),
        Reminder(
            id = 2L,
            intervalMinutes = 15,
            start = LocalTime.of(7, 0),
            end = LocalTime.of(8, 30),
            days = DayOfWeek.entries.toSet(),
            label = "Morning pace",
            enabled = false,
        ),
    )

    val sampleChecks: List<SetupCheck> = listOf(
        SetupCheck(
            id = "notifications",
            title = "Notifications",
            explanation = "Required for upcoming alarm notices and ringing controls.",
            ok = true,
        ),
        SetupCheck(
            id = "exact_alarm",
            title = "Exact alarms",
            explanation = "Allows alarms to ring on the exact minute.",
            ok = false,
        ),
        SetupCheck(
            id = "autostart",
            title = "Autostart after reboot",
            explanation = "Android cannot read this setting. Enable autostart in phone settings.",
            ok = null,
        ),
    )

    fun dependencies(
        alarms: List<Alarm> = sampleAlarms,
        reminders: List<Reminder> = sampleReminders,
        settings: AppSettings = AppSettings(),
        timers: List<TimerState> = emptyList(),
        stopwatch: StopwatchState = StopwatchState(),
        checks: List<SetupCheck> = sampleChecks,
    ): AppDependencies {
        val alarmFlow = MutableStateFlow(alarms)
        val reminderFlow = MutableStateFlow(reminders)
        val settingsFlow = MutableStateFlow(settings)
        val pendingFlow = MutableStateFlow<List<PendingRing>>(emptyList())
        val timersFlow = MutableStateFlow(timers)
        val stopwatchFlow = MutableStateFlow(stopwatch)

        val repositories = object : Repositories {
            override val alarms = object : AlarmRepository {
                override val alarms: Flow<List<Alarm>> = alarmFlow
                override suspend fun all(): List<Alarm> = alarmFlow.value
                override suspend fun get(id: Long): Alarm? = alarmFlow.value.find { it.id == id }
                override suspend fun upsert(alarm: Alarm): Long = alarm.id
                override suspend fun delete(id: Long) = Unit
            }
            override val reminders = object : ReminderRepository {
                override val reminders: Flow<List<Reminder>> = reminderFlow
                override suspend fun all(): List<Reminder> = reminderFlow.value
                override suspend fun get(id: Long): Reminder? =
                    reminderFlow.value.find { it.id == id }
                override suspend fun upsert(reminder: Reminder): Long = reminder.id
                override suspend fun delete(id: Long) = Unit
            }
            override val settings = object : SettingsRepository {
                override val settings: Flow<AppSettings> = settingsFlow
                override suspend fun current(): AppSettings = settingsFlow.value
                override suspend fun update(transform: (AppSettings) -> AppSettings) {
                    settingsFlow.value = transform(settingsFlow.value)
                }
            }
            override val pendingRings = object : PendingRingRepository {
                override val pending: Flow<List<PendingRing>> = pendingFlow
                override suspend fun all(): List<PendingRing> = pendingFlow.value
                override suspend fun put(ring: PendingRing) = Unit
                override suspend fun remove(alarmId: Long) = Unit
            }
            override val timers = object : TimerRepository {
                override val timers: Flow<List<TimerState>> = timersFlow
                override val stopwatch: Flow<StopwatchState> = stopwatchFlow
                override suspend fun allTimers(): List<TimerState> = timersFlow.value
                override suspend fun upsert(timer: TimerState): Long = timer.id
                override suspend fun delete(id: Long) = Unit
                override suspend fun setStopwatch(state: StopwatchState) {
                    stopwatchFlow.value = state
                }
            }
        }

        val alarmActions = object : AlarmActions {
            override suspend fun save(alarm: Alarm): Long = alarm.id
            override suspend fun delete(id: Long) = Unit
            override suspend fun setEnabled(id: Long, enabled: Boolean) = Unit
            override suspend fun nextTrigger(alarm: Alarm): ZonedDateTime? =
                if (alarm.enabled) ZonedDateTime.now().plusDays(1).with(alarm.time) else null
            override fun preview(alarm: Alarm) = Unit
            override fun stopPreview() = Unit
            override fun sayTimeNow() = Unit
        }

        val reminderActions = object : ReminderActions {
            override suspend fun save(reminder: Reminder): Long = reminder.id
            override suspend fun delete(id: Long) = Unit
            override suspend fun setEnabled(id: Long, enabled: Boolean) = Unit
        }

        val timerActions = object : TimerActions {
            override suspend fun create(durationMillis: Long, label: String) = Unit
            override suspend fun start(id: Long) = Unit
            override suspend fun pause(id: Long) = Unit
            override suspend fun reset(id: Long) = Unit
            override suspend fun delete(id: Long) = Unit
            override suspend fun startStopwatch() = Unit
            override suspend fun pauseStopwatch() = Unit
            override suspend fun lapStopwatch() = Unit
            override suspend fun resetStopwatch() = Unit
        }

        val timerLogic = object : TimerLogic {
            override fun start(timer: TimerState, now: Long): TimerState = timer
            override fun pause(timer: TimerState, now: Long): TimerState = timer
            override fun reset(timer: TimerState): TimerState = timer
            override fun remaining(timer: TimerState, now: Long): Long = timer.remainingMillis
            override fun settle(timer: TimerState, now: Long): TimerState = timer
            override fun start(stopwatch: StopwatchState, now: Long): StopwatchState = stopwatch
            override fun pause(stopwatch: StopwatchState, now: Long): StopwatchState = stopwatch
            override fun lap(stopwatch: StopwatchState, now: Long): StopwatchState = stopwatch
            override fun reset(): StopwatchState = StopwatchState()
            override fun elapsed(stopwatch: StopwatchState, now: Long): Long =
                stopwatch.accumulatedMillis
        }

        val sounds = object : SoundCatalog {
            override suspend fun ringtones(): List<Ringtone> = listOf(
                Ringtone("content://settings/system/alarm_alert", "Default alarm"),
                Ringtone("content://media/internal/audio/media/1", "Morning Chime"),
                Ringtone("content://media/internal/audio/media/2", "Gentle Bell"),
            )
        }

        val setup = object : SetupChecks {
            override fun checks(): List<SetupCheck> = checks
            override fun fix(id: String) = Unit
        }

        return AppDependencies(
            repositories = repositories,
            alarmActions = alarmActions,
            reminderActions = reminderActions,
            timerActions = timerActions,
            timerLogic = timerLogic,
            sounds = sounds,
            setup = setup,
        )
    }

    val sampleTimers: List<TimerState> = listOf(
        TimerState(
            id = 1L,
            label = "Tea",
            durationMillis = 300_000L,
            status = TimerStatus.RUNNING,
            remainingMillis = 185_000L,
        ),
        TimerState(
            id = 2L,
            label = "Stretching",
            durationMillis = 600_000L,
            status = TimerStatus.PAUSED,
            remainingMillis = 420_000L,
        ),
        TimerState(
            id = 3L,
            label = "Pasta",
            durationMillis = 480_000L,
            status = TimerStatus.FINISHED,
            remainingMillis = 0L,
        ),
    )

    val sampleStopwatch = StopwatchState(
        accumulatedMillis = 83_450L,
        runningSinceEpochMillis = null,
        lapsMillis = listOf(28_120L, 56_890L, 83_450L),
    )
}
