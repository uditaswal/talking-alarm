package com.talkingalarm.ui.common

import com.talkingalarm.core.contract.ButtonAction
import com.talkingalarm.core.contract.PhraseOrder
import com.talkingalarm.core.contract.Schedule
import com.talkingalarm.core.contract.SoundType
import com.talkingalarm.core.contract.ThemeMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val Time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private val Time12Formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
private val ShortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
private val MonthDayYearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

fun formatTime(time: LocalTime, is24Hour: Boolean): String =
    time.format(if (is24Hour) Time24Formatter else Time12Formatter)

fun formatDate(date: LocalDate): String = date.format(MonthDayYearFormatter)

fun formatNextTrigger(trigger: ZonedDateTime, now: ZonedDateTime, is24Hour: Boolean): String {
    val timeText = formatTime(trigger.toLocalTime(), is24Hour)
    val triggerDate = trigger.toLocalDate()
    val today = now.toLocalDate()
    return when (triggerDate) {
        today -> "Today at $timeText"
        today.plusDays(1) -> "Tomorrow at $timeText"
        else -> "${triggerDate.format(ShortDateFormatter)} at $timeText"
    }
}

fun formatDays(days: Set<DayOfWeek>): String {
    if (days.isEmpty()) return "No days"
    if (days.size == DayOfWeek.entries.size) return "Every day"
    val weekdays = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
    )
    val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    return when (days) {
        weekdays -> "Weekdays"
        weekend -> "Weekends"
        else -> DayOfWeek.entries
            .filter { it in days }
            .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.US) }
    }
}

fun formatSchedule(schedule: Schedule): String = when (schedule) {
    is Schedule.Once -> schedule.date?.let { "Once on ${formatDate(it)}" } ?: "Once"
    Schedule.Daily -> "Every day"
    is Schedule.Weekly -> formatDays(schedule.days)
    is Schedule.EveryNDays -> {
        val unit = if (schedule.interval == 1) "day" else "${schedule.interval} days"
        "Every $unit from ${formatDate(schedule.start)}"
    }
    is Schedule.MonthlyWeekday -> {
        val ord = when (schedule.ordinal) {
            1 -> "1st"
            2 -> "2nd"
            3 -> "3rd"
            4 -> "4th"
            -1 -> "Last"
            else -> "${schedule.ordinal}th"
        }
        val dayName = schedule.day.getDisplayName(TextStyle.FULL, Locale.US)
        "Monthly on $ord $dayName"
    }
    is Schedule.MonthlyDate -> "Monthly on day ${schedule.dayOfMonth}"
}

fun formatSoundType(sound: SoundType): String = when (sound) {
    SoundType.TALKING -> "Talking"
    SoundType.RINGTONE -> "Ringtone"
    SoundType.BEEP -> "Beep"
}

fun formatPhraseOrder(order: PhraseOrder): String = when (order) {
    PhraseOrder.TIME_FIRST -> "Time first (\"It's 2 PM. Wake up.\")"
    PhraseOrder.LABEL_FIRST -> "Label first (\"Wake up. It's 2 PM.\")"
}

fun formatThemeMode(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.SUNRISE -> "Sunrise"
    ThemeMode.MIDNIGHT -> "Midnight"
    ThemeMode.PURE_BLACK -> "Pure black"
}

fun formatButtonAction(action: ButtonAction): String = when (action) {
    ButtonAction.SNOOZE -> "Snooze"
    ButtonAction.STOP -> "Stop"
    ButtonAction.NOTHING -> "Do nothing"
}

fun formatTimerMillis(millis: Long): String {
    val clamped = millis.coerceAtLeast(0L)
    val totalSeconds = (clamped + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatStopwatchMillis(millis: Long): String {
    val clamped = millis.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val centiseconds = (clamped % 1000L) / 10L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centiseconds)
    } else {
        String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centiseconds)
    }
}
