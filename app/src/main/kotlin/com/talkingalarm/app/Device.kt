package com.talkingalarm.app

import android.app.NotificationManager
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import com.talkingalarm.core.contract.Ringtone
import com.talkingalarm.core.contract.SetupCheck
import com.talkingalarm.core.contract.SetupChecks
import com.talkingalarm.core.contract.SoundCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DeviceSounds(private val app: App) : SoundCatalog {
    override suspend fun ringtones(): List<Ringtone> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, Ringtone>()
        for (type in intArrayOf(RingtoneManager.TYPE_ALARM, RingtoneManager.TYPE_RINGTONE)) {
            runCatching {
                val manager = RingtoneManager(app).apply { setType(type) }
                val cursor = manager.cursor
                while (cursor.moveToNext()) {
                    val uri = manager.getRingtoneUri(cursor.position).toString()
                    found[uri] = Ringtone(uri, cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX))
                }
            }.onFailure { Log.w(TAG, "cannot list ringtones", it) }
        }
        found.values.toList()
    }
}

class PhoneSetup(private val app: App) : SetupChecks {
    private val aggressiveMaker = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco", "realme", "oppo", "vivo")

    override fun checks(): List<SetupCheck> = buildList {
        val notifications = app.getSystemService(NotificationManager::class.java)
        add(SetupCheck("notifications", "Notifications", "Needed to show a ringing alarm.", notifications.areNotificationsEnabled()))
        add(SetupCheck("exact", "Alarms and reminders permission", "Needed to ring on the exact minute.", app.scheduler.canScheduleExact()))
        if (Build.VERSION.SDK_INT >= 34) {
            add(SetupCheck("fullscreen", "Full-screen alarm", "Shows the alarm over the lock screen.", notifications.canUseFullScreenIntent()))
        }
        val power = app.getSystemService(PowerManager::class.java)
        add(SetupCheck("battery", "Unrestricted battery", "Stops the phone from closing the app.", power.isIgnoringBatteryOptimizations(app.packageName)))
        if (aggressiveMaker) {
            add(SetupCheck("autostart", "Autostart", "Turn on Autostart so alarms survive a restart.", null))
            add(SetupCheck("lockscreen", "Lock screen and pop-ups", "Allow showing on the lock screen and pop-ups from the background.", null))
        }
        add(SetupCheck("voice", "English voice", "Check that an offline English voice is installed.", null))
        add(SetupCheck("forcestop", "Do not force stop", "Android cancels all alarms of a force-stopped app until you open it again.", null))
    }

    override fun fix(id: String) {
        val own = Uri.parse("package:${app.packageName}")
        val intent = when (id) {
            "notifications" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
            "exact" -> if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, own) else null
            "fullscreen" -> if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, own) else null
            "battery" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, own)
            "voice" -> Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
            else -> null
        } ?: Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, own)
        try {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Log.w(TAG, "no screen for $id", e)
            app.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, own).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
