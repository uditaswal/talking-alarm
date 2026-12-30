package com.talkingalarm.core.contract

import kotlinx.coroutines.flow.Flow

/*
 * Implemented in :data. All storage must be in device-protected storage so that
 * alarms can ring after a reboot, before the first unlock.
 * upsert() with id 0 inserts and returns the new id.
 */

interface AlarmRepository {
    val alarms: Flow<List<Alarm>>
    suspend fun all(): List<Alarm>
    suspend fun get(id: Long): Alarm?
    suspend fun upsert(alarm: Alarm): Long
    suspend fun delete(id: Long)
}

interface ReminderRepository {
    val reminders: Flow<List<Reminder>>
    suspend fun all(): List<Reminder>
    suspend fun get(id: Long): Reminder?
    suspend fun upsert(reminder: Reminder): Long
    suspend fun delete(id: Long)
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

interface PendingRingRepository {
    val pending: Flow<List<PendingRing>>
    suspend fun all(): List<PendingRing>
    suspend fun put(ring: PendingRing)
    suspend fun remove(alarmId: Long)
}

interface TimerRepository {
    val timers: Flow<List<TimerState>>
    val stopwatch: Flow<StopwatchState>
    suspend fun allTimers(): List<TimerState>
    suspend fun upsert(timer: TimerState): Long
    suspend fun delete(id: Long)
    suspend fun setStopwatch(state: StopwatchState)
}

interface Repositories {
    val alarms: AlarmRepository
    val reminders: ReminderRepository
    val settings: SettingsRepository
    val pendingRings: PendingRingRepository
    val timers: TimerRepository
}
