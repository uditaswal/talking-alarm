package com.talkingalarm.app

import android.app.Application
import android.content.Context
import com.talkingalarm.core.contract.AppDependencies
import com.talkingalarm.core.logic.DefaultOccurrenceCalculator
import com.talkingalarm.core.logic.DefaultRingPolicy
import com.talkingalarm.core.logic.DefaultSpeechComposer
import com.talkingalarm.core.logic.DefaultTimerLogic
import com.talkingalarm.data.AndroidRepositories
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import android.util.Log

const val TAG = "TalkingAlarm"

class App : Application() {
    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate +
            CoroutineExceptionHandler { _, e -> Log.e(TAG, "background work failed", e) },
    )
    val repositories by lazy { AndroidRepositories(this) }
    val calculator = DefaultOccurrenceCalculator()
    val composer = DefaultSpeechComposer()
    val ringPolicy = DefaultRingPolicy()
    val timerLogic = DefaultTimerLogic()
    val scheduler by lazy { Scheduler(this) }
    val notices by lazy { Notices(this) }

    val dependencies by lazy {
        AppDependencies(
            repositories = repositories,
            alarmActions = AlarmActionsImpl(this),
            reminderActions = ReminderActionsImpl(this),
            timerActions = TimerActionsImpl(this),
            timerLogic = timerLogic,
            sounds = DeviceSounds(this),
            setup = PhoneSetup(this),
        )
    }

    override fun onCreate() {
        super.onCreate()
        notices.createChannels()
    }
}

val Context.app: App get() = applicationContext as App
