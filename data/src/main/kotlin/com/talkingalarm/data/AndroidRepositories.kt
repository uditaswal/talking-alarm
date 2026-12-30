package com.talkingalarm.data

import android.content.Context
import com.talkingalarm.core.contract.*

// Placeholder for task C1. Keep the class name and constructor: :app constructs it once per process.
class AndroidRepositories(context: Context) : Repositories {
    override val alarms: AlarmRepository get() = TODO("C1")
    override val reminders: ReminderRepository get() = TODO("C1")
    override val settings: SettingsRepository get() = TODO("C1")
    override val pendingRings: PendingRingRepository get() = TODO("C1")
    override val timers: TimerRepository get() = TODO("C1")
}
