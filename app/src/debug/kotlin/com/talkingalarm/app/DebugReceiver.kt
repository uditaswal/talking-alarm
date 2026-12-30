package com.talkingalarm.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.talkingalarm.core.contract.PendingRing

/**
 * Test hook, debug builds only.
 * --es cmd ring --el id 1 --ei seconds 20   rings an existing alarm after a delay
 * --es cmd list                            logs alarms and what is pending
 */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        async(context) { app ->
            when (intent.getStringExtra("cmd")) {
                "ring" -> {
                    val alarms = app.repositories.alarms.all()
                    val id = intent.getLongExtra("id", alarms.firstOrNull()?.id ?: return@async)
                    val at = System.currentTimeMillis() + intent.getIntExtra("seconds", 20) * 1_000L
                    val ring = PendingRing(id, at, 1)
                    app.repositories.pendingRings.put(ring)
                    app.scheduler.schedule(ring)
                }
                "list" -> {
                    app.repositories.alarms.all().forEach { Log.i(TAG, "alarm $it next=${AlarmActionsImpl(app).nextTrigger(it)}") }
                    app.repositories.pendingRings.all().forEach { Log.i(TAG, "pending $it") }
                }
            }
        }
    }
}
