package com.talkingalarm.core.contract

import java.time.LocalTime
import java.time.ZonedDateTime

/* Implemented in core/logic. Pure functions: no clock reads, no Android. */

interface OccurrenceCalculator {
    /**
     * First ring strictly after [after], in the zone of [after]; null if there is none.
     * Ignores [Alarm.enabled]. Honours [Alarm.skippedDate]. A local time skipped by a clock change
     * rings at the next valid minute; a repeated local time rings once (the earlier offset).
     */
    fun next(alarm: Alarm, after: ZonedDateTime): ZonedDateTime?

    /** Same clock-change rules. Ignores [Reminder.enabled]. Null if [Reminder.days] is empty. */
    fun next(reminder: Reminder, after: ZonedDateTime): ZonedDateTime?
}

interface SpeechComposer {
    /**
     * For example "It's 2 PM. Wake up." or "Wake up. It's 2 PM.". A blank label gives "It's 2 PM.".
     * The label is spoken as typed; only add a closing full stop if it has no end punctuation.
     */
    fun sentence(time: LocalTime, label: String, order: PhraseOrder, use24Hour: Boolean): String
}

sealed interface UnansweredOutcome {
    data class RetryAfter(val minutes: Int, val attempt: Int) : UnansweredOutcome
    data object Missed : UnansweredOutcome
}

interface RingPolicy {
    /** [attempt] is the ring (starting at 1) that nobody answered. */
    fun onUnanswered(attempt: Int, settings: AppSettings): UnansweredOutcome
}

/** Timer and stopwatch state changes. [now] is wall-clock epoch milliseconds. Invalid changes return the input. */
interface TimerLogic {
    fun start(timer: TimerState, now: Long): TimerState
    fun pause(timer: TimerState, now: Long): TimerState
    fun reset(timer: TimerState): TimerState
    fun remaining(timer: TimerState, now: Long): Long
    /** Marks a RUNNING timer whose end has passed as FINISHED. */
    fun settle(timer: TimerState, now: Long): TimerState

    fun start(stopwatch: StopwatchState, now: Long): StopwatchState
    fun pause(stopwatch: StopwatchState, now: Long): StopwatchState
    fun lap(stopwatch: StopwatchState, now: Long): StopwatchState
    fun reset(): StopwatchState
    fun elapsed(stopwatch: StopwatchState, now: Long): Long
}
