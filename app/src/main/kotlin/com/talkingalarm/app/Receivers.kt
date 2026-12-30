package com.talkingalarm.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

/** Runs suspend work while keeping the broadcast, and so the process, alive. */
fun BroadcastReceiver.async(context: Context, block: suspend (App) -> Unit) {
    val result = goAsync()
    val app = context.app
    app.scope.launch {
        try {
            block(app)
        } finally {
            result.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.data?.host?.let { name -> Slot.entries.firstOrNull { it.name.equals(name, true) } } ?: return
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        val at = intent.getLongExtra(Scheduler.EXTRA_AT, 0)
        Log.i(TAG, "fired ${slot.name} $id")
        if (slot == Slot.UPCOMING) {
            async(context) { app ->
                val alarm = app.repositories.alarms.get(id) ?: return@async
                if (alarm.enabled) app.notices.upcoming(alarm, Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
            }
        } else {
            // Started here, synchronously: the exact alarm grants the right to start a foreground service.
            RingService.fire(context, slot, id, at)
        }
    }
}

class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "reschedule after ${intent.action}")
        async(context) { it.scheduler.rescheduleAll() }
    }
}

/** Buttons on notifications. */
class NoticeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, 0)
        when (intent.action) {
            SKIP -> async(context) { AlarmActionsImpl(it).skipNext(id) }
            CANCEL_SNOOZE -> async(context) { app ->
                app.scheduler.cancel(Slot.SNOOZE, id)
                app.repositories.pendingRings.remove(id)
                app.notices.cancelSnoozed(id)
            }
        }
    }

    companion object {
        const val SKIP = "skip"
        const val CANCEL_SNOOZE = "cancel_snooze"
        const val EXTRA_ID = "id"
    }
}
