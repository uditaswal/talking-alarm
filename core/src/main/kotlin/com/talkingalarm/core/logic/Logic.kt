package com.talkingalarm.core.logic

import com.talkingalarm.core.contract.*
import java.time.LocalTime
import java.time.ZonedDateTime

// Placeholders for tasks C1-C3. Keep these class names: :app constructs them.

class DefaultOccurrenceCalculator : OccurrenceCalculator {
    override fun next(alarm: Alarm, after: ZonedDateTime): ZonedDateTime? = null
    override fun next(reminder: Reminder, after: ZonedDateTime): ZonedDateTime? = null
}

class DefaultSpeechComposer : SpeechComposer {
    override fun sentence(time: LocalTime, label: String, order: PhraseOrder, use24Hour: Boolean): String = ""
}

class DefaultRingPolicy : RingPolicy {
    override fun onUnanswered(attempt: Int, settings: AppSettings): UnansweredOutcome = UnansweredOutcome.Missed
}

class DefaultTimerLogic : TimerLogic {
    override fun start(timer: TimerState, now: Long) = timer
    override fun pause(timer: TimerState, now: Long) = timer
    override fun reset(timer: TimerState) = timer
    override fun remaining(timer: TimerState, now: Long) = timer.remainingMillis
    override fun settle(timer: TimerState, now: Long) = timer
    override fun start(stopwatch: StopwatchState, now: Long) = stopwatch
    override fun pause(stopwatch: StopwatchState, now: Long) = stopwatch
    override fun lap(stopwatch: StopwatchState, now: Long) = stopwatch
    override fun reset() = StopwatchState()
    override fun elapsed(stopwatch: StopwatchState, now: Long) = stopwatch.accumulatedMillis
}
