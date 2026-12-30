package com.talkingalarm.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.PendingRing
import com.talkingalarm.core.contract.Reminder
import com.talkingalarm.core.contract.TimerState
import com.talkingalarm.core.contract.TimerStatus
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One AlarmManager slot per (kind, id). */
enum class Slot { ALARM, SNOOZE, UPCOMING, REMINDER, TIMER }

class Scheduler(private val app: App) {
    private val manager = app.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    fun now(): ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

    suspend fun rescheduleAll() = mutex.withLock {
        app.repositories.alarms.all().forEach { schedule(it) }
        app.repositories.reminders.all().forEach { schedule(it) }
        val now = System.currentTimeMillis()
        app.repositories.pendingRings.all().forEach { schedule(it, now) }
        app.repositories.timers.allTimers().forEach { schedule(it) }
    }

    suspend fun schedule(alarm: Alarm) {
        cancel(Slot.ALARM, alarm.id)
        cancel(Slot.UPCOMING, alarm.id)
        app.notices.cancelUpcoming(alarm.id)
        if (!alarm.enabled) return
        val next = app.calculator.next(alarm, now()) ?: return
        val at = next.toInstant().toEpochMilli()
        setClock(Slot.ALARM, alarm.id, at)
        val notice = app.repositories.settings.current().upcomingNoticeMinutes
        if (notice > 0) {
            setQuiet(Slot.UPCOMING, alarm.id, maxOf(System.currentTimeMillis(), at - notice * 60_000L), at)
        }
    }

    fun schedule(reminder: Reminder) {
        cancel(Slot.REMINDER, reminder.id)
        if (!reminder.enabled) return
        val next = app.calculator.next(reminder, now()) ?: return
        setClock(Slot.REMINDER, reminder.id, next.toInstant().toEpochMilli())
    }

    fun schedule(ring: PendingRing, now: Long = System.currentTimeMillis()) {
        // A snooze that came due while the phone was off still rings, straight away.
        setClock(Slot.SNOOZE, ring.alarmId, maxOf(ring.atEpochMillis, now + 1_000))
    }

    fun schedule(timer: TimerState) {
        cancel(Slot.TIMER, timer.id)
        val end = timer.endsAtEpochMillis
        if (timer.status == TimerStatus.RUNNING && end != null) {
            setClock(Slot.TIMER, timer.id, maxOf(end, System.currentTimeMillis() + 500))
            app.notices.timerRunning(timer)
        } else {
            app.notices.cancelTimer(timer.id)
        }
    }

    fun cancel(slot: Slot, id: Long) = manager.cancel(intent(slot, id, 0))

    private fun intent(slot: Slot, id: Long, at: Long): PendingIntent {
        val intent = Intent(app, AlarmReceiver::class.java)
            .setData(Uri.parse("talkingalarm://${slot.name}/$id"))
            .putExtra(EXTRA_AT, at)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        return PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun setClock(slot: Slot, id: Long, at: Long) {
        Log.i(TAG, "schedule ${slot.name} $id at ${Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())}")
        if (!canScheduleExact()) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(slot, id, at))
            return
        }
        val show = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), intent(slot, id, at))
    }

    /** For notices: does not show the status-bar alarm icon. [extraAt] is the ring it announces. */
    private fun setQuiet(slot: Slot, id: Long, at: Long, extraAt: Long) {
        if (canScheduleExact()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(slot, id, extraAt))
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(slot, id, extraAt))
        }
    }

    companion object {
        const val EXTRA_AT = "at"
    }
}
