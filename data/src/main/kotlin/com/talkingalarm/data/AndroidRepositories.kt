package com.talkingalarm.data

import android.content.Context
import androidx.room.*
import com.talkingalarm.core.contract.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "records", primaryKeys = ["kind", "id"])
internal data class Record(val kind: String, val id: Long, val sortTime: Long, val payload: String)

@Dao
internal abstract class RecordDao {
    @Query("SELECT * FROM records WHERE kind = :kind ORDER BY sortTime, id")
    abstract fun observe(kind: String): Flow<List<Record>>
    @Query("SELECT * FROM records WHERE kind = :kind ORDER BY sortTime, id")
    abstract suspend fun all(kind: String): List<Record>
    @Query("SELECT * FROM records WHERE kind = :kind AND id = :id")
    abstract suspend fun get(kind: String, id: Long): Record?
    @Query("SELECT COALESCE(MAX(id), 0) FROM records WHERE kind = :kind")
    abstract suspend fun maxId(kind: String): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(record: Record)
    @Query("DELETE FROM records WHERE kind = :kind AND id = :id")
    abstract suspend fun delete(kind: String, id: Long)

    @Transaction
    open suspend fun upsert(kind: String, id: Long, sortTime: Long, payload: String): Long {
        val sequenceKind = "sequence:$kind"
        val previous = get(sequenceKind, 1)?.payload?.toLong() ?: maxId(kind)
        val actualId = if (id == 0L) previous + 1 else id
        if (actualId > previous) insert(Record(sequenceKind, 1, 0, actualId.toString()))
        insert(Record(kind, actualId, sortTime, payload))
        return actualId
    }

    @Transaction
    open suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = get("settings", 1)?.let { decodeSettings(it.payload) } ?: AppSettings()
        insert(Record("settings", 1, 0, encodeSettings(transform(current))))
    }
}

@Database(entities = [Record::class], version = 1, exportSchema = false)
internal abstract class AlarmDatabase : RoomDatabase() {
    abstract fun records(): RecordDao
}

class AndroidRepositories(context: Context) : Repositories {
    private val dao = Room.databaseBuilder(
        context.createDeviceProtectedStorageContext(), AlarmDatabase::class.java, "talking-alarm.db"
    ).build().records()

    override val alarms: AlarmRepository = object : AlarmRepository {
        override val alarms = dao.observe("alarm").map { rows -> rows.map(::decodeAlarm) }
        override suspend fun all() = dao.all("alarm").map(::decodeAlarm)
        override suspend fun get(id: Long) = dao.get("alarm", id)?.let(::decodeAlarm)
        override suspend fun upsert(alarm: Alarm) = dao.upsert("alarm", alarm.id, alarm.time.toNanoOfDay(), encodeAlarm(alarm))
        override suspend fun delete(id: Long) = dao.delete("alarm", id)
    }
    override val reminders: ReminderRepository = object : ReminderRepository {
        override val reminders = dao.observe("reminder").map { rows -> rows.map(::decodeReminder) }
        override suspend fun all() = dao.all("reminder").map(::decodeReminder)
        override suspend fun get(id: Long) = dao.get("reminder", id)?.let(::decodeReminder)
        override suspend fun upsert(reminder: Reminder) = dao.upsert("reminder", reminder.id, reminder.start.toNanoOfDay(), encodeReminder(reminder))
        override suspend fun delete(id: Long) = dao.delete("reminder", id)
    }
    override val settings: SettingsRepository = object : SettingsRepository {
        override val settings = dao.observe("settings").map { rows -> rows.firstOrNull()?.let { decodeSettings(it.payload) } ?: AppSettings() }
        override suspend fun current() = dao.get("settings", 1)?.let { decodeSettings(it.payload) } ?: AppSettings()
        override suspend fun update(transform: (AppSettings) -> AppSettings) = dao.updateSettings(transform)
    }
    override val pendingRings: PendingRingRepository = object : PendingRingRepository {
        override val pending = dao.observe("pending").map { rows -> rows.map(::decodePending) }
        override suspend fun all() = dao.all("pending").map(::decodePending)
        override suspend fun put(ring: PendingRing) = dao.insert(Record("pending", ring.alarmId, ring.atEpochMillis, JSONArray().put(ring.atEpochMillis).put(ring.attempt).toString()))
        override suspend fun remove(alarmId: Long) = dao.delete("pending", alarmId)
    }
    override val timers: TimerRepository = object : TimerRepository {
        override val timers = dao.observe("timer").map { rows -> rows.map(::decodeTimer) }
        override val stopwatch = dao.observe("stopwatch").map { rows -> rows.firstOrNull()?.let { decodeStopwatch(it.payload) } ?: StopwatchState() }
        override suspend fun allTimers() = dao.all("timer").map(::decodeTimer)
        override suspend fun upsert(timer: TimerState) = dao.upsert("timer", timer.id, 0, encodeTimer(timer))
        override suspend fun delete(id: Long) = dao.delete("timer", id)
        override suspend fun setStopwatch(state: StopwatchState) = dao.insert(Record("stopwatch", 1, 0, encodeStopwatch(state)))
    }
}

private fun JSONArray.nullableString(index: Int): String? = if (isNull(index)) null else getString(index)
private fun JSONArray.nullableLong(index: Int): Long? = if (isNull(index)) null else getLong(index)
private fun value(value: Any?): Any = value ?: JSONObject.NULL
private fun days(days: Set<DayOfWeek>) = JSONArray(days.map { it.name }.sorted())
private fun readDays(array: JSONArray): Set<DayOfWeek> = (0 until array.length()).map { DayOfWeek.valueOf(array.getString(it)) }.toSet()

private fun encodeSchedule(schedule: Schedule): JSONArray = when (schedule) {
    is Schedule.Once -> JSONArray().put("once").put(value(schedule.date?.toString()))
    Schedule.Daily -> JSONArray().put("daily")
    is Schedule.Weekly -> JSONArray().put("weekly").put(days(schedule.days))
    is Schedule.EveryNDays -> JSONArray().put("every").put(schedule.interval).put(schedule.start.toString())
    is Schedule.MonthlyWeekday -> JSONArray().put("weekday").put(schedule.ordinal).put(schedule.day.name)
    is Schedule.MonthlyDate -> JSONArray().put("date").put(schedule.dayOfMonth)
}
private fun decodeSchedule(a: JSONArray): Schedule = when (a.getString(0)) {
    "once" -> Schedule.Once(a.nullableString(1)?.let(LocalDate::parse))
    "daily" -> Schedule.Daily
    "weekly" -> Schedule.Weekly(readDays(a.getJSONArray(1)))
    "every" -> Schedule.EveryNDays(a.getInt(1), LocalDate.parse(a.getString(2)))
    "weekday" -> Schedule.MonthlyWeekday(a.getInt(1), DayOfWeek.valueOf(a.getString(2)))
    "date" -> Schedule.MonthlyDate(a.getInt(1))
    else -> error("Unknown schedule type")
}
private fun encodeAlarm(a: Alarm) = JSONArray().put(a.time.toString()).put(encodeSchedule(a.schedule)).put(a.label).put(a.enabled)
    .put(a.sound.name).put(value(a.ringtoneUri)).put(a.phraseOrder.name).put(a.volumePercent).put(a.gradualVolume)
    .put(a.vibrate).put(a.snoozeMinutes).put(value(a.skippedDate?.toString())).toString()
private fun decodeAlarm(r: Record): Alarm { val a = JSONArray(r.payload); return Alarm(r.id, LocalTime.parse(a.getString(0)), decodeSchedule(a.getJSONArray(1)), a.getString(2), a.getBoolean(3), SoundType.valueOf(a.getString(4)), a.nullableString(5), PhraseOrder.valueOf(a.getString(6)), a.getInt(7), a.getBoolean(8), a.getBoolean(9), a.getInt(10), a.nullableString(11)?.let(LocalDate::parse)) }
private fun encodeReminder(r: Reminder) = JSONArray().put(r.intervalMinutes).put(r.start.toString()).put(r.end.toString()).put(days(r.days)).put(r.label).put(r.enabled).put(r.volumePercent).toString()
private fun decodeReminder(r: Record): Reminder { val a = JSONArray(r.payload); return Reminder(r.id, a.getInt(0), LocalTime.parse(a.getString(1)), LocalTime.parse(a.getString(2)), readDays(a.getJSONArray(3)), a.getString(4), a.getBoolean(5), a.getInt(6)) }
private fun encodeSettings(s: AppSettings) = JSONArray().put(s.theme.name).put(s.buttonAction.name).put(s.ringAttempts).put(s.retryMinutes).put(s.ringSeconds).put(s.upcomingNoticeMinutes).put(s.defaultSnoozeMinutes).put(s.alarmsRingWhenSilent).put(s.alarmsRingInDnd).put(s.alarmsQuietInCall).put(s.remindersQuietWhenSilent).put(s.remindersQuietInDnd).put(s.remindersQuietInCall).toString()
private fun decodeSettings(payload: String): AppSettings { val a = JSONArray(payload); return AppSettings(ThemeMode.valueOf(a.getString(0)), ButtonAction.valueOf(a.getString(1)), a.getInt(2), a.getInt(3), a.getInt(4), a.getInt(5), a.getInt(6), a.getBoolean(7), a.getBoolean(8), a.getBoolean(9), a.getBoolean(10), a.getBoolean(11), a.getBoolean(12)) }
private fun decodePending(r: Record): PendingRing { val a = JSONArray(r.payload); return PendingRing(r.id, a.getLong(0), a.getInt(1)) }
private fun encodeTimer(t: TimerState) = JSONArray().put(t.label).put(t.durationMillis).put(t.status.name).put(value(t.endsAtEpochMillis)).put(t.remainingMillis).toString()
private fun decodeTimer(r: Record): TimerState { val a = JSONArray(r.payload); return TimerState(r.id, a.getString(0), a.getLong(1), TimerStatus.valueOf(a.getString(2)), a.nullableLong(3), a.getLong(4)) }
private fun encodeStopwatch(s: StopwatchState) = JSONArray().put(s.accumulatedMillis).put(value(s.runningSinceEpochMillis)).put(JSONArray(s.lapsMillis)).toString()
private fun decodeStopwatch(payload: String): StopwatchState { val a = JSONArray(payload); val laps = a.getJSONArray(2); return StopwatchState(a.getLong(0), a.nullableLong(1), (0 until laps.length()).map { laps.getLong(it) }) }
