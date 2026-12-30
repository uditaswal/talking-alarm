package com.talkingalarm.core.logic

import com.talkingalarm.core.contract.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    private val calculator = DefaultOccurrenceCalculator()
    private val zone = ZoneId.of("America/New_York")
    @Test fun gapAndOverlap() {
        val alarm = Alarm(time = LocalTime.of(2, 30), schedule = Schedule.Daily)
        val gap = calculator.next(alarm, ZonedDateTime.parse("2024-03-10T00:00-05:00[America/New_York]"))!!
        assertEquals(LocalTime.of(3, 0), gap.toLocalTime())
        val overlap = calculator.next(alarm.copy(time = LocalTime.of(1, 30)), ZonedDateTime.parse("2024-11-03T00:00-04:00[America/New_York]"))!!
        assertEquals(ZoneOffset.ofHours(-4), overlap.offset)
        assertEquals(LocalDate.of(2024, 11, 4), calculator.next(alarm.copy(time = LocalTime.of(1, 30)), overlap)!!.toLocalDate())
    }
    @Test fun repeatsAndMidnightWindow() {
        val after = ZonedDateTime.of(2024, 1, 31, 23, 0, 0, 0, zone)
        val monthly = Alarm(time = LocalTime.NOON, schedule = Schedule.MonthlyDate(31))
        assertEquals(LocalDate.of(2024, 3, 31), calculator.next(monthly, after)!!.toLocalDate())
        val reminder = Reminder(start = LocalTime.of(23, 0), end = LocalTime.of(1, 0), intervalMinutes = 60, days = setOf(DayOfWeek.WEDNESDAY))
        assertEquals(LocalDate.of(2024, 2, 1), calculator.next(reminder, after)!!.toLocalDate())
        val every = monthly.copy(schedule = Schedule.EveryNDays(2, LocalDate.of(2024, 1, 31)))
        assertEquals(LocalDate.of(2024, 2, 2), calculator.next(every, after)!!.toLocalDate())
    }
    @Test fun speechAndRetry() {
        assertEquals("It's 2 PM. Wake up.", DefaultSpeechComposer().sentence(LocalTime.of(14, 0), "Wake up", PhraseOrder.TIME_FIRST, false))
        assertEquals(UnansweredOutcome.RetryAfter(5, 2), DefaultRingPolicy().onUnanswered(1, AppSettings()))
    }
    @Test fun timerAndStopwatch() {
        val logic = DefaultTimerLogic()
        val timer = logic.start(TimerState(durationMillis = 1000), 100)
        assertEquals(500, logic.remaining(timer, 600))
        assertEquals(TimerStatus.FINISHED, logic.settle(timer, 1100).status)
        val watch = logic.lap(logic.start(StopwatchState(), 100), 600)
        assertEquals(listOf(500L), watch.lapsMillis)
        assertEquals(500, logic.pause(watch, 600).accumulatedMillis)
    }
}

class OccurrenceAndSpeechCoverageTest {
    private val calculator = DefaultOccurrenceCalculator()
    private val utc = ZoneId.of("UTC")
    private fun at(year: Int, month: Int, day: Int, hour: Int = 0) = ZonedDateTime.of(year, month, day, hour, 0, 0, 0, utc)
    private fun alarm(schedule: Schedule) = Alarm(time = LocalTime.of(9, 0), schedule = schedule)

    @Test fun onceDailyAndWeeklyAcrossYearEnd() {
        val after = at(2024, 12, 31, 10)
        assertEquals(at(2025, 1, 1, 9), calculator.next(alarm(Schedule.Once()), after))
        assertEquals(at(2025, 1, 2, 9), calculator.next(alarm(Schedule.Once(LocalDate.of(2025, 1, 2))), after))
        assertNull(calculator.next(alarm(Schedule.Once(LocalDate.of(2024, 12, 31))), after))
        assertEquals(at(2025, 1, 1, 9), calculator.next(alarm(Schedule.Daily), after))
        assertEquals(at(2025, 1, 6, 9), calculator.next(alarm(Schedule.Weekly(setOf(DayOfWeek.MONDAY))), after))
        assertNull(calculator.next(alarm(Schedule.Weekly(emptySet())), after))
    }

    @Test fun intervalAndMonthlyRules() {
        assertEquals(at(2025, 1, 2, 9), calculator.next(alarm(Schedule.EveryNDays(2, LocalDate.of(2024, 12, 31))), at(2024, 12, 31, 10)))
        assertEquals(at(2024, 3, 31, 9), calculator.next(alarm(Schedule.MonthlyDate(31)), at(2024, 1, 31, 10)))
        assertEquals(at(2024, 2, 12, 9), calculator.next(alarm(Schedule.MonthlyWeekday(2, DayOfWeek.MONDAY)), at(2024, 1, 31)))
        assertEquals(at(2024, 2, 26, 9), calculator.next(alarm(Schedule.MonthlyWeekday(-1, DayOfWeek.MONDAY)), at(2024, 1, 31)))
    }

    @Test fun skippedDateAndReminderWindows() {
        val a = alarm(Schedule.Daily).copy(skippedDate = LocalDate.of(2025, 1, 1))
        assertEquals(at(2025, 1, 2, 9), calculator.next(a, at(2024, 12, 31, 10)))
        assertNull(calculator.next(alarm(Schedule.Once(LocalDate.of(2025, 1, 1))).copy(skippedDate = LocalDate.of(2025, 1, 1)), at(2024, 12, 31)))
        val reminder = Reminder(intervalMinutes = 30, start = LocalTime.of(9, 0), end = LocalTime.of(10, 0), days = setOf(DayOfWeek.WEDNESDAY))
        assertEquals(at(2025, 1, 1, 10), calculator.next(reminder, at(2025, 1, 1, 9).plusMinutes(30)))
        assertEquals(at(2025, 1, 8, 9), calculator.next(reminder, at(2025, 1, 1, 10)))
        val overnight = reminder.copy(start = LocalTime.of(23, 0), end = LocalTime.of(1, 0), intervalMinutes = 60)
        assertEquals(at(2025, 1, 2, 0), calculator.next(overnight, at(2025, 1, 1, 23)))
        assertNull(calculator.next(reminder.copy(days = emptySet()), at(2025, 1, 1)))
    }

    @Test fun speechFormatsOrdersAndBlankLabels() {
        val speech = DefaultSpeechComposer()
        val time = LocalTime.of(14, 5)
        assertEquals("It's 2:05 PM. Wake up.", speech.sentence(time, "Wake up", PhraseOrder.TIME_FIRST, false))
        assertEquals("Wake up! It's 2:05 PM.", speech.sentence(time, "Wake up!", PhraseOrder.LABEL_FIRST, false))
        assertEquals("It's 14:05. Wake up.", speech.sentence(time, "Wake up", PhraseOrder.TIME_FIRST, true))
        assertEquals("Wake up. It's 14:05.", speech.sentence(time, "Wake up", PhraseOrder.LABEL_FIRST, true))
        for (order in PhraseOrder.entries) {
            assertEquals("It's 2:05 PM.", speech.sentence(time, "  ", order, false))
            assertEquals("It's 14:05.", speech.sentence(time, "", order, true))
        }
        assertEquals("It's 12 AM.", speech.sentence(LocalTime.MIDNIGHT, "", PhraseOrder.TIME_FIRST, false))
    }

    @Test fun stopwatchLifecycle() {
        val logic = DefaultTimerLogic()
        val initial = StopwatchState()
        assertEquals(initial, logic.lap(initial, 50))
        val running = logic.start(initial, 100)
        assertEquals(running, logic.start(running, 200))
        val firstLap = logic.lap(running, 350)
        val paused = logic.pause(firstLap, 600)
        assertEquals(500L, paused.accumulatedMillis)
        assertEquals(listOf(250L), paused.lapsMillis)
        assertEquals(500L, logic.elapsed(paused, 2000))
        val resumed = logic.start(paused, 1000)
        assertEquals(listOf(250L, 750L), logic.lap(resumed, 1250).lapsMillis)
        assertEquals(500L, logic.elapsed(resumed, 900))
        assertEquals(initial, logic.reset())
    }
}
