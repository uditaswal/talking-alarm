package com.talkingalarm.app

import android.app.Notification
import android.app.PendingIntent
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.talkingalarm.core.contract.Alarm
import com.talkingalarm.core.contract.AppSettings
import com.talkingalarm.core.contract.ButtonAction
import com.talkingalarm.core.contract.PendingRing
import com.talkingalarm.core.contract.Schedule
import com.talkingalarm.core.contract.SoundType
import com.talkingalarm.core.contract.UnansweredOutcome
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the ringing screen shows. */
data class Ringing(val label: String, val canSnooze: Boolean)

/** Rings alarms and timers, and speaks reminders. */
class RingService : Service() {
    private data class Item(
        val id: Long,
        val isTimer: Boolean,
        val sound: Sound,
        val snoozeMinutes: Int = 0,
        val attempt: Int = 1,
    )

    private val handler = Handler(Looper.getMainLooper())
    private val mutex = Mutex()
    private val items = mutableListOf<Item>()
    private lateinit var player: AlarmPlayer
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenLock: PowerManager.WakeLock? = null
    private var settings = AppSettings()
    private var speakingReminder = false

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            Log.i(TAG, "screen off while ringing")
            pressButton()
        }
    }

    private val timeout = Runnable { unanswered() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        player = AlarmPlayer(this)
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_FIRE -> {
                foreground(notification())
                val slot = Slot.valueOf(intent.getStringExtra(EXTRA_SLOT)!!)
                val id = intent.getLongExtra(EXTRA_ID, 0)
                val at = intent.getLongExtra(Scheduler.EXTRA_AT, 0)
                holdCpu()
                app.scope.launch { mutex.withLock { fire(slot, id, at) } }
            }
            ACTION_STOP -> stopRinging()
            ACTION_SNOOZE -> snooze()
            ACTION_BUTTON -> pressButton()
            else -> finishIfIdle()
        }
        return START_NOT_STICKY
    }

    private suspend fun fire(slot: Slot, id: Long, at: Long) {
        settings = app.repositories.settings.current()
        when (slot) {
            Slot.ALARM -> fireAlarm(id, at)
            Slot.SNOOZE -> fireSnooze(id)
            Slot.TIMER -> fireTimer(id)
            Slot.REMINDER -> fireReminder(id)
            Slot.UPCOMING -> Unit
        }
        finishIfIdle()
    }

    private suspend fun fireAlarm(id: Long, at: Long) {
        val alarm = app.repositories.alarms.get(id)?.takeIf { it.enabled } ?: return
        val firedDate = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
        val updated = alarm.copy(
            enabled = alarm.schedule !is Schedule.Once,
            skippedDate = alarm.skippedDate?.takeIf { it.isAfter(firedDate) },
        )
        if (updated != alarm) app.repositories.alarms.upsert(updated)
        app.repositories.pendingRings.remove(id)
        app.scheduler.cancel(Slot.SNOOZE, id)
        app.notices.cancelSnoozed(id)
        app.scheduler.schedule(updated)
        ring(item(alarm, attempt = 1))
    }

    private suspend fun fireSnooze(id: Long) {
        val pending = app.repositories.pendingRings.all().firstOrNull { it.alarmId == id } ?: return
        app.repositories.pendingRings.remove(id)
        app.notices.cancelSnoozed(id)
        val alarm = app.repositories.alarms.get(id) ?: return
        ring(item(alarm, pending.attempt))
    }

    private suspend fun fireTimer(id: Long) {
        val timer = app.repositories.timers.allTimers().firstOrNull { it.id == id } ?: return
        val settled = app.timerLogic.settle(timer, System.currentTimeMillis())
        if (settled == timer) return
        app.repositories.timers.upsert(settled)
        app.notices.cancelTimer(id)
        val label = timer.label.trim()
        val sentence = if (label.isEmpty()) "Timer finished." else "Timer finished. $label."
        ring(Item(id, true, Sound(SoundType.TALKING, label.ifEmpty { "Timer finished" }, fixedSentence = sentence)))
    }

    private suspend fun fireReminder(id: Long) {
        val reminder = app.repositories.reminders.get(id)?.takeIf { it.enabled } ?: return
        app.scheduler.schedule(reminder)
        if (items.isNotEmpty()) return
        if (settings.remindersQuietInCall && inCall()) return
        if (settings.remindersQuietWhenSilent && silent()) return
        if (settings.remindersQuietInDnd && doNotDisturb()) return
        val sound = Sound(SoundType.TALKING, reminder.label, volumePercent = reminder.volumePercent, vibrate = false)
        holdCpu()
        speakingReminder = true
        player.play(sound, once = true) { handler.post { finishIfIdle(force = true) } }
        handler.postDelayed(reminderLimit, REMINDER_LIMIT_MILLIS)
    }

    private val reminderLimit = Runnable { finishIfIdle(force = true) }

    private fun item(alarm: Alarm, attempt: Int) = Item(
        id = alarm.id,
        isTimer = false,
        sound = Sound(
            alarm.sound, alarm.label, alarm.phraseOrder, alarm.ringtoneUri,
            alarm.volumePercent, alarm.gradualVolume, alarm.vibrate,
        ),
        snoozeMinutes = alarm.snoozeMinutes,
        attempt = attempt,
    )

    /** Alarms due together share one screen: every label is spoken and one swipe stops all. */
    private fun ring(item: Item) {
        handler.removeCallbacks(reminderLimit)
        speakingReminder = false
        items.removeAll { it.id == item.id && it.isTimer == item.isTimer }
        items.add(item)
        val labels = items.map { it.sound.label.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(". ")
        val merged = item.sound.copy(label = labels)
        state.value = Ringing(labels, canSnooze = items.any { !it.isTimer })

        holdScreen()
        foreground(notification())
        when {
            settings.alarmsQuietInCall && inCall() -> player.quietAlert()
            !settings.alarmsRingWhenSilent && silent() -> player.vibrateOnly()
            !settings.alarmsRingInDnd && doNotDisturb() -> player.vibrateOnly()
            else -> player.play(merged)
        }
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, settings.ringSeconds.coerceAtLeast(10) * 1_000L)
    }

    private fun pressButton() {
        if (items.isEmpty()) return
        when (settings.buttonAction) {
            ButtonAction.SNOOZE -> snooze()
            ButtonAction.STOP -> stopRinging()
            ButtonAction.NOTHING -> Unit
        }
    }

    private fun stopRinging() = end { }

    private fun snooze() = end { ringing ->
        ringing.filter { !it.isTimer }.forEach { postpone(it, it.snoozeMinutes, attempt = 1) }
    }

    private fun unanswered() = end { ringing ->
        ringing.filter { !it.isTimer }.forEach { item ->
            when (val outcome = app.ringPolicy.onUnanswered(item.attempt, settings)) {
                is UnansweredOutcome.RetryAfter -> postpone(item, outcome.minutes, outcome.attempt)
                UnansweredOutcome.Missed -> app.notices.missed(item.id, item.sound.label)
            }
        }
    }

    private suspend fun postpone(item: Item, minutes: Int, attempt: Int) {
        val at = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
        val pending = PendingRing(item.id, at, attempt)
        app.repositories.pendingRings.put(pending)
        app.scheduler.schedule(pending)
        app.notices.snoozed(item.id, item.sound.label, Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
    }

    private fun end(after: suspend (List<Item>) -> Unit) {
        handler.removeCallbacks(timeout)
        val ringing = items.toList()
        items.clear()
        state.value = null
        player.stop()
        releaseScreen()
        app.scope.launch {
            mutex.withLock {
                after(ringing)
                finishIfIdle()
            }
        }
    }

    private fun finishIfIdle(force: Boolean = false) {
        if (items.isNotEmpty()) return
        if (speakingReminder && !force) return
        speakingReminder = false
        handler.removeCallbacks(reminderLimit)
        player.stop()
        state.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        wakeLock?.takeIf { it.isHeld }?.release()
        stopSelf()
    }

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        handler.removeCallbacksAndMessages(null)
        player.stop()
        state.value = null
        releaseScreen()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun inCall() = getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL

    private fun silent() =
        getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL

    private fun doNotDisturb() = getSystemService(NotificationManager::class.java).currentInterruptionFilter >
        NotificationManager.INTERRUPTION_FILTER_ALL

    private fun holdCpu() {
        val power = getSystemService(PowerManager::class.java)
        val lock = wakeLock ?: power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$TAG:ring").also {
            it.setReferenceCounted(false)
            wakeLock = it
        }
        lock.acquire(10 * 60_000L)
    }

    /** Stops the screen timing out, so that "screen off" means the power button was pressed. */
    private fun holdScreen() {
        if (screenLock?.isHeld == true) return
        @Suppress("DEPRECATION")
        screenLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "$TAG:screen")
            .also { it.acquire((settings.ringSeconds + 5) * 1_000L) }
    }

    private fun releaseScreen() {
        screenLock?.takeIf { it.isHeld }?.release()
        screenLock = null
    }

    private fun foreground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notification(): Notification {
        val ringing = state.value ?: return app.notices.builder(Notices.RUNNING, "Talking Alarm").build()
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(label: String, action: String) = Notification.Action.Builder(
            null, label,
            PendingIntent.getService(this, 0, Intent(this, RingService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE),
        ).build()
        return app.notices.builder(Notices.RINGING, app.notices.clock(app.scheduler.now()), ringing.label)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setFullScreenIntent(open, true)
            .setContentIntent(open)
            .apply { if (ringing.canSnooze) addAction(action("Snooze", ACTION_SNOOZE)) }
            .addAction(action("Stop", ACTION_STOP))
            .build()
    }

    companion object {
        private const val ACTION_FIRE = "fire"
        const val ACTION_STOP = "stop"
        const val ACTION_SNOOZE = "snooze"
        const val ACTION_BUTTON = "button"
        private const val EXTRA_SLOT = "slot"
        private const val EXTRA_ID = "id"
        private const val NOTIFICATION_ID = 1
        private const val REMINDER_LIMIT_MILLIS = 20_000L

        private val state = MutableStateFlow<Ringing?>(null)
        val ringing: StateFlow<Ringing?> = state

        fun fire(context: Context, slot: Slot, id: Long, at: Long) {
            context.startForegroundService(
                Intent(context, RingService::class.java).setAction(ACTION_FIRE)
                    .putExtra(EXTRA_SLOT, slot.name).putExtra(EXTRA_ID, id).putExtra(Scheduler.EXTRA_AT, at),
            )
        }

        fun send(context: Context, action: String) {
            context.startService(Intent(context, RingService::class.java).setAction(action))
        }
    }
}
