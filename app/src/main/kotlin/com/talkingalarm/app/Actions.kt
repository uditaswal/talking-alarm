package com.talkingalarm.app

import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.AlarmActions
import com.talkingalarm.core.contract.PhraseOrder
import com.talkingalarm.core.contract.Reminder
import com.talkingalarm.core.contract.ReminderActions
import com.talkingalarm.core.contract.Schedule
import com.talkingalarm.core.contract.SoundType
import com.talkingalarm.core.contract.StopwatchState
import com.talkingalarm.core.contract.TimerActions
import com.talkingalarm.core.contract.TimerState
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class AlarmActionsImpl(private val app: App) : AlarmActions {
    private val player by lazy { AlarmPlayer(app) }

    /**
     * A one-off alarm is pinned to a date, so that one missed while the phone was off
     * does not quietly ring a day later.
     */
    private fun pinDate(alarm: Alarm): Alarm {
        val once = alarm.schedule as? Schedule.Once ?: return alarm
        val now = app.scheduler.now()
        val date = once.date
        if (date != null && date.atTime(alarm.time).atZone(now.zone).isAfter(now)) return alarm
        val next = app.calculator.next(alarm.copy(schedule = Schedule.Once(), skippedDate = null), now) ?: return alarm
        return alarm.copy(schedule = Schedule.Once(next.toLocalDate()))
    }

    override suspend fun save(alarm: Alarm): Long {
        val prepared = pinDate(alarm.copy(skippedDate = null))
        val id = app.repositories.alarms.upsert(prepared)
        clearSnooze(id)
        app.scheduler.schedule(prepared.copy(id = id))
        return id
    }

    override suspend fun delete(id: Long) {
        app.scheduler.cancel(Slot.ALARM, id)
        app.scheduler.cancel(Slot.UPCOMING, id)
        app.notices.cancelUpcoming(id)
        clearSnooze(id)
        app.repositories.alarms.delete(id)
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        val alarm = app.repositories.alarms.get(id) ?: return
        save(alarm.copy(enabled = enabled))
    }

    /** Turns off only the coming ring. A one-off alarm is switched off. */
    suspend fun skipNext(id: Long) {
        val alarm = app.repositories.alarms.get(id) ?: return
        val next = app.calculator.next(alarm, app.scheduler.now()) ?: return
        val updated = if (alarm.schedule is Schedule.Once) {
            alarm.copy(enabled = false)
        } else {
            alarm.copy(skippedDate = next.toLocalDate())
        }
        app.repositories.alarms.upsert(updated)
        app.scheduler.schedule(updated)
    }

    override suspend fun nextTrigger(alarm: Alarm): ZonedDateTime? {
        val snooze = app.repositories.pendingRings.all().firstOrNull { it.alarmId == alarm.id }
            ?.let { Instant.ofEpochMilli(it.atEpochMillis).atZone(ZoneId.systemDefault()) }
        val regular = if (alarm.enabled) app.calculator.next(alarm, app.scheduler.now()) else null
        return listOfNotNull(snooze, regular).minByOrNull { it.toInstant() }
    }

    override fun preview(alarm: Alarm) {
        val sound = Sound(
            alarm.sound, alarm.label, alarm.phraseOrder, alarm.ringtoneUri,
            alarm.volumePercent, gradual = false, vibrate = alarm.vibrate,
        )
        player.play(sound, once = true) { player.stop() }
    }

    override fun stopPreview() = player.stop()

    override fun sayTimeNow() {
        player.play(Sound(SoundType.TALKING, "", PhraseOrder.TIME_FIRST, vibrate = false), once = true) { player.stop() }
    }

    private suspend fun clearSnooze(id: Long) {
        app.scheduler.cancel(Slot.SNOOZE, id)
        app.repositories.pendingRings.remove(id)
        app.notices.cancelSnoozed(id)
    }
}

class ReminderActionsImpl(private val app: App) : ReminderActions {
    override suspend fun save(reminder: Reminder): Long {
        val id = app.repositories.reminders.upsert(reminder)
        app.scheduler.schedule(reminder.copy(id = id))
        return id
    }

    override suspend fun delete(id: Long) {
        app.scheduler.cancel(Slot.REMINDER, id)
        app.repositories.reminders.delete(id)
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        val reminder = app.repositories.reminders.get(id) ?: return
        save(reminder.copy(enabled = enabled))
    }
}

class TimerActionsImpl(private val app: App) : TimerActions {
    private val repository get() = app.repositories.timers
    private val logic get() = app.timerLogic

    private suspend fun change(id: Long, transform: (TimerState) -> TimerState) {
        val timer = repository.allTimers().firstOrNull { it.id == id } ?: return
        val updated = transform(timer)
        repository.upsert(updated)
        app.scheduler.schedule(updated)
    }

    private suspend fun changeStopwatch(transform: (StopwatchState, Long) -> StopwatchState) = withContext(Dispatchers.Main) {
        val now = System.currentTimeMillis()
        val updated = transform(repository.stopwatch.first(), now)
        repository.setStopwatch(updated)
        if (updated.runningSinceEpochMillis != null) {
            app.notices.stopwatch(now - logic.elapsed(updated, now))
        } else {
            app.notices.cancelStopwatch()
        }
    }

    override suspend fun create(durationMillis: Long, label: String) {
        if (durationMillis <= 0) return
        val timer = TimerState(label = label.trim(), durationMillis = durationMillis)
        val id = repository.upsert(timer)
        start(id)
    }

    override suspend fun start(id: Long) = change(id) { logic.start(it, System.currentTimeMillis()) }
    override suspend fun pause(id: Long) = change(id) { logic.pause(it, System.currentTimeMillis()) }
    override suspend fun reset(id: Long) = change(id) { logic.reset(it) }

    override suspend fun delete(id: Long) {
        app.scheduler.cancel(Slot.TIMER, id)
        app.notices.cancelTimer(id)
        repository.delete(id)
    }

    override suspend fun startStopwatch() = changeStopwatch { s, now -> logic.start(s, now) }
    override suspend fun pauseStopwatch() = changeStopwatch { s, now -> logic.pause(s, now) }
    override suspend fun lapStopwatch() = changeStopwatch { s, now -> logic.lap(s, now) }
    override suspend fun resetStopwatch() = changeStopwatch { _, _ -> logic.reset() }
}
