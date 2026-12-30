package com.talkingalarm.core.contract

import java.time.ZonedDateTime

/* Implemented in :app. The UI changes data only through these, so that scheduling always follows. */

interface AlarmActions {
    /** Inserts or updates, reschedules, clears any skip or pending snooze. Returns the id. */
    suspend fun save(alarm: Alarm): Long
    suspend fun delete(id: Long)
    suspend fun setEnabled(id: Long, enabled: Boolean)
    /** When the alarm will ring next, including a pending snooze; null if off or finished. */
    suspend fun nextTrigger(alarm: Alarm): ZonedDateTime?
    /** Plays the alarm's sound once, as it would ring. */
    fun preview(alarm: Alarm)
    fun stopPreview()
    fun sayTimeNow()
}

interface ReminderActions {
    suspend fun save(reminder: Reminder): Long
    suspend fun delete(id: Long)
    suspend fun setEnabled(id: Long, enabled: Boolean)
}

interface TimerActions {
    suspend fun create(durationMillis: Long, label: String)
    suspend fun start(id: Long)
    suspend fun pause(id: Long)
    suspend fun reset(id: Long)
    suspend fun delete(id: Long)
    suspend fun startStopwatch()
    suspend fun pauseStopwatch()
    suspend fun lapStopwatch()
    suspend fun resetStopwatch()
}

data class Ringtone(val uri: String, val title: String)

interface SoundCatalog {
    suspend fun ringtones(): List<Ringtone>
}

data class SetupCheck(
    val id: String,
    val title: String,
    val explanation: String,
    /** null when Android gives no way to read it, such as autostart. */
    val ok: Boolean?,
)

interface SetupChecks {
    fun checks(): List<SetupCheck>
    /** Opens the system screen or permission prompt for this check. */
    fun fix(id: String)
}

/** Everything the UI needs. */
class AppDependencies(
    val repositories: Repositories,
    val alarmActions: AlarmActions,
    val reminderActions: ReminderActions,
    val timerActions: TimerActions,
    val timerLogic: TimerLogic,
    val sounds: SoundCatalog,
    val setup: SetupChecks,
)
