package com.talkingalarm.core.logic

import com.talkingalarm.core.contract.*
import java.time.*
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

class DefaultOccurrenceCalculator : OccurrenceCalculator {
    private fun resolve(date: LocalDate, time: LocalTime, zone: ZoneId): ZonedDateTime {
        val local = LocalDateTime.of(date, time)
        val offsets = zone.rules.getValidOffsets(local)
        return if (offsets.isEmpty()) zone.rules.getTransition(local).dateTimeAfter.atZone(zone)
        else ZonedDateTime.ofLocal(local, zone, offsets.first())
    }

    override fun next(alarm: Alarm, after: ZonedDateTime): ZonedDateTime? {
        val schedule = alarm.schedule
        if (schedule is Schedule.Weekly && schedule.days.isEmpty()) return null
        if (schedule is Schedule.EveryNDays && schedule.interval <= 0) return null
        if (schedule is Schedule.MonthlyDate && schedule.dayOfMonth !in 1..31) return null
        if (schedule is Schedule.MonthlyWeekday && schedule.ordinal !in listOf(-1, 1, 2, 3, 4)) return null
        var date = after.toLocalDate()
        if (schedule is Schedule.Once && schedule.date != null) date = schedule.date
        // Gregorian weekday and month patterns repeat within 400 years.
        repeat(146098) {
            val matches = when (schedule) {
                is Schedule.Once -> schedule.date == null || date == schedule.date
                Schedule.Daily -> true
                is Schedule.Weekly -> date.dayOfWeek in schedule.days
                is Schedule.EveryNDays -> !date.isBefore(schedule.start) && ChronoUnit.DAYS.between(schedule.start, date) % schedule.interval == 0L
                is Schedule.MonthlyDate -> date.dayOfMonth == schedule.dayOfMonth
                is Schedule.MonthlyWeekday -> date == if (schedule.ordinal == -1) date.with(TemporalAdjusters.lastInMonth(schedule.day)) else date.with(TemporalAdjusters.dayOfWeekInMonth(schedule.ordinal, schedule.day))
            }
            if (matches && date != alarm.skippedDate) {
                val candidate = resolve(date, alarm.time, after.zone)
                if (candidate.toInstant() > after.toInstant()) return candidate
            }
            if (schedule is Schedule.Once && schedule.date != null) return null
            date = date.plusDays(1)
        }
        return null
    }

    override fun next(reminder: Reminder, after: ZonedDateTime): ZonedDateTime? {
        if (reminder.days.isEmpty() || reminder.intervalMinutes <= 0) return null
        var best: ZonedDateTime? = null
        for (day in -1L..7L) {
            val date = after.toLocalDate().plusDays(day)
            if (date.dayOfWeek !in reminder.days) continue
            val start = LocalDateTime.of(date, reminder.start)
            var end = LocalDateTime.of(date, reminder.end)
            if (reminder.end < reminder.start) end = end.plusDays(1)
            var cursor = start
            while (!cursor.isAfter(end)) {
                val candidate = resolve(cursor.toLocalDate(), cursor.toLocalTime(), after.zone)
                if (candidate.toInstant() > after.toInstant() && (best == null || candidate.toInstant() < best.toInstant())) best = candidate
                cursor = cursor.plusMinutes(reminder.intervalMinutes.toLong())
            }
        }
        return best
    }
}

class DefaultSpeechComposer : SpeechComposer {
    override fun sentence(time: LocalTime, label: String, order: PhraseOrder, use24Hour: Boolean): String {
        val spoken = if (use24Hour) String.format(Locale.ROOT, "%02d:%02d", time.hour, time.minute) else {
            val hour = (time.hour % 12).let { if (it == 0) 12 else it }
            val minute = if (time.minute == 0) "" else String.format(Locale.ROOT, ":%02d", time.minute)
            "$hour$minute ${if (time.hour < 12) "AM" else "PM"}"
        }
        val clock = "It's $spoken."
        if (label.isBlank()) return clock
        val text = if (label.trimEnd().last() in ".!?") label else "$label."
        return if (order == PhraseOrder.TIME_FIRST) "$clock $text" else "$text $clock"
    }
}

class DefaultRingPolicy : RingPolicy {
    override fun onUnanswered(attempt: Int, settings: AppSettings): UnansweredOutcome =
        if (attempt < settings.ringAttempts) UnansweredOutcome.RetryAfter(settings.retryMinutes, attempt + 1) else UnansweredOutcome.Missed
}

class DefaultTimerLogic : TimerLogic {
    override fun start(timer: TimerState, now: Long): TimerState = if ((timer.status == TimerStatus.IDLE || timer.status == TimerStatus.PAUSED) && timer.remainingMillis > 0) timer.copy(status = TimerStatus.RUNNING, endsAtEpochMillis = now + timer.remainingMillis) else timer
    override fun pause(timer: TimerState, now: Long): TimerState = if (timer.status == TimerStatus.RUNNING && timer.endsAtEpochMillis != null) timer.copy(status = TimerStatus.PAUSED, remainingMillis = remaining(timer, now), endsAtEpochMillis = null) else timer
    override fun reset(timer: TimerState) = timer.copy(status = TimerStatus.IDLE, remainingMillis = timer.durationMillis, endsAtEpochMillis = null)
    override fun remaining(timer: TimerState, now: Long): Long = if (timer.status == TimerStatus.RUNNING && timer.endsAtEpochMillis != null) (timer.endsAtEpochMillis - now).coerceAtLeast(0) else timer.remainingMillis.coerceAtLeast(0)
    override fun settle(timer: TimerState, now: Long): TimerState = if (timer.status == TimerStatus.RUNNING && timer.endsAtEpochMillis != null && timer.endsAtEpochMillis <= now) timer.copy(status = TimerStatus.FINISHED, remainingMillis = 0, endsAtEpochMillis = null) else timer
    override fun start(stopwatch: StopwatchState, now: Long) = if (stopwatch.runningSinceEpochMillis == null) stopwatch.copy(runningSinceEpochMillis = now) else stopwatch
    override fun pause(stopwatch: StopwatchState, now: Long) = if (stopwatch.runningSinceEpochMillis != null) stopwatch.copy(accumulatedMillis = elapsed(stopwatch, now), runningSinceEpochMillis = null) else stopwatch
    override fun lap(stopwatch: StopwatchState, now: Long) = if (stopwatch.runningSinceEpochMillis != null) stopwatch.copy(lapsMillis = stopwatch.lapsMillis + elapsed(stopwatch, now)) else stopwatch
    override fun reset() = StopwatchState()
    override fun elapsed(stopwatch: StopwatchState, now: Long) = stopwatch.accumulatedMillis + (stopwatch.runningSinceEpochMillis?.let { (now - it).coerceAtLeast(0) } ?: 0)
}
