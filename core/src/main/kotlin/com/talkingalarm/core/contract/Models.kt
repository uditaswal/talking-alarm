package com.talkingalarm.core.contract

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class SoundType { TALKING, RINGTONE, BEEP }
enum class PhraseOrder { TIME_FIRST, LABEL_FIRST }
enum class ThemeMode { SYSTEM, SUNRISE, MIDNIGHT, PURE_BLACK }
enum class ButtonAction { SNOOZE, STOP, NOTHING }

sealed interface Schedule {
    /** Rings once. A null date means the next time the clock reaches the alarm time. */
    data class Once(val date: LocalDate? = null) : Schedule
    data object Daily : Schedule
    data class Weekly(val days: Set<DayOfWeek>) : Schedule
    data class EveryNDays(val interval: Int, val start: LocalDate) : Schedule
    /** [ordinal] is 1..4, or -1 for the last one in the month. */
    data class MonthlyWeekday(val ordinal: Int, val day: DayOfWeek) : Schedule
    /** A month without this date is skipped. */
    data class MonthlyDate(val dayOfMonth: Int) : Schedule
}

data class Alarm(
    val id: Long = 0,
    val time: LocalTime,
    val schedule: Schedule = Schedule.Once(),
    val label: String = "",
    val enabled: Boolean = true,
    val sound: SoundType = SoundType.TALKING,
    /** Device ringtone for [SoundType.RINGTONE]; null means the system default alarm sound. */
    val ringtoneUri: String? = null,
    val phraseOrder: PhraseOrder = PhraseOrder.TIME_FIRST,
    val volumePercent: Int = 80,
    val gradualVolume: Boolean = false,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 10,
    /** An occurrence on this date was turned off from the upcoming-alarm notification. */
    val skippedDate: LocalDate? = null,
)

/** Speaks at [start], then every [intervalMinutes] up to and including [end]. [end] before [start] crosses midnight. */
data class Reminder(
    val id: Long = 0,
    val intervalMinutes: Int = 60,
    val start: LocalTime = LocalTime.of(9, 0),
    val end: LocalTime = LocalTime.of(18, 0),
    /** Days on which a window starts. */
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val label: String = "",
    val enabled: Boolean = true,
    val volumePercent: Int = 60,
)

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val buttonAction: ButtonAction = ButtonAction.SNOOZE,
    /** Total rings for an ignored alarm, including the first. */
    val ringAttempts: Int = 3,
    val retryMinutes: Int = 5,
    val ringSeconds: Int = 60,
    /** 0 turns the upcoming-alarm notification off. */
    val upcomingNoticeMinutes: Int = 30,
    val defaultSnoozeMinutes: Int = 10,
    val alarmsRingWhenSilent: Boolean = true,
    val alarmsRingInDnd: Boolean = true,
    val alarmsQuietInCall: Boolean = true,
    val remindersQuietWhenSilent: Boolean = true,
    val remindersQuietInDnd: Boolean = true,
    val remindersQuietInCall: Boolean = true,
)

/** A snooze or retry that is waiting to ring. One per alarm. */
data class PendingRing(
    val alarmId: Long,
    val atEpochMillis: Long,
    /** Which ring this will be, starting at 1. A snooze resets it to 1. */
    val attempt: Int,
)

enum class TimerStatus { IDLE, RUNNING, PAUSED, FINISHED }

data class TimerState(
    val id: Long = 0,
    val label: String = "",
    val durationMillis: Long,
    val status: TimerStatus = TimerStatus.IDLE,
    /** Wall-clock end, set while RUNNING. */
    val endsAtEpochMillis: Long? = null,
    /** Time left, used while IDLE or PAUSED. */
    val remainingMillis: Long = durationMillis,
)

data class StopwatchState(
    val accumulatedMillis: Long = 0,
    /** Set while running. */
    val runningSinceEpochMillis: Long? = null,
    /** Total elapsed time at each lap, oldest first. */
    val lapsMillis: List<Long> = emptyList(),
)
