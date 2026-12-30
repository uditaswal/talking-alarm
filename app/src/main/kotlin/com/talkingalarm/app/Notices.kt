package com.talkingalarm.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.TimerState
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class Notices(private val app: App) {
    private val manager = app.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        fun channel(id: String, name: String, importance: Int) = NotificationChannel(id, name, importance).apply {
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannels(
            listOf(
                channel(RINGING, "Ringing alarm", NotificationManager.IMPORTANCE_HIGH),
                channel(UPCOMING, "Upcoming and snoozed alarms", NotificationManager.IMPORTANCE_LOW),
                channel(MISSED, "Missed alarms", NotificationManager.IMPORTANCE_DEFAULT),
                channel(RUNNING, "Timers, stopwatch and reminders", NotificationManager.IMPORTANCE_LOW),
            ),
        )
    }

    fun builder(channel: String, title: String, text: String = ""): Notification.Builder =
        Notification.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText(text.ifBlank { null })
            .setContentIntent(
                PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )

    fun clock(time: ZonedDateTime): String {
        val pattern = if (DateFormat.is24HourFormat(app)) "HH:mm" else "h:mm a"
        return DateTimeFormatter.ofPattern(pattern, Locale.US).format(time)
    }

    private fun action(label: String, action: String, id: Long): Notification.Action {
        val intent = Intent(app, NoticeReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("talkingalarm://notice/$id"))
            .putExtra(NoticeReceiver.EXTRA_ID, id)
        val pending = PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(null, label, pending).build()
    }

    fun upcoming(alarm: Alarm, at: ZonedDateTime) = manager.notify(
        "upcoming", alarm.id.toInt(),
        builder(UPCOMING, "Alarm at ${clock(at)}", alarm.label)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(maxOf(1_000L, at.toInstant().toEpochMilli() - System.currentTimeMillis()))
            .addAction(action("Turn off", NoticeReceiver.SKIP, alarm.id))
            .build(),
    )

    fun cancelUpcoming(id: Long) = manager.cancel("upcoming", id.toInt())

    fun snoozed(id: Long, label: String, until: ZonedDateTime) = manager.notify(
        "snoozed", id.toInt(),
        builder(UPCOMING, "Ringing again at ${clock(until)}", label)
            .setOngoing(true)
            .addAction(action("Turn off", NoticeReceiver.CANCEL_SNOOZE, id))
            .build(),
    )

    fun cancelSnoozed(id: Long) = manager.cancel("snoozed", id.toInt())

    fun missed(id: Long, label: String) = manager.notify(
        "missed", id.toInt(),
        builder(MISSED, "Missed alarm at ${clock(app.scheduler.now())}", label).build(),
    )

    fun timerRunning(timer: TimerState) = manager.notify(
        "timer", timer.id.toInt(),
        builder(RUNNING, timer.label.ifBlank { "Timer" })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(timer.endsAtEpochMillis ?: 0)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .build(),
    )

    fun cancelTimer(id: Long) = manager.cancel("timer", id.toInt())

    fun stopwatch(startedAt: Long) = manager.notify(
        "stopwatch", 0,
        builder(RUNNING, "Stopwatch")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(startedAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .build(),
    )

    fun cancelStopwatch() = manager.cancel("stopwatch", 0)

    companion object {
        const val RINGING = "ringing"
        const val UPCOMING = "upcoming"
        const val MISSED = "missed"
        const val RUNNING = "running"
    }
}
