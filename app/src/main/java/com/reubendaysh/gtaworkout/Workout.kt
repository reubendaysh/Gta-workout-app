package com.reubendaysh.gtaworkout

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build

// ---- The rules. Change these numbers to tune the app. ----
// Progress is counted in "units", so nothing gets lost to rounding.
const val UNITS_PER_LEVEL = 60
const val UNITS_PER_WORKOUT = 15  // a completed window is 25% of a level
const val MISS_PENALTY = 15       // a missed window takes off 25%
const val WINDOW_HOURS = 48
const val COOLDOWN_HOURS = 48
const val EXPIRED_HOURS = 2     // gap after a missed window
val REMINDER_HOURS = listOf(24, 12, 6) // notify with this long left
const val TEST_HOUR = 5_000L      // test mode: an "hour" lasts 5 seconds

// A heading on the checklist and the exercises under it.
class Group(val name: String, val exercises: List<Exercise>)

// openAt = when the current or next window opens (0 = not started).
// previous = the window you completed, so it can be un-completed.
data class State(
    val workout: Workout, val total: Int, val openAt: Long, val ticks: Int, val previous: Long,
    val history: List<Entry> = emptyList()
) {
    val count get() = workout.count(ticks)
    private val complete get() = count >= workout.needed
    private fun waiting() = openAt > System.currentTimeMillis()
    fun coolingDown() = waiting() && complete // resting after success
    fun expired() = waiting() && !complete    // short gap after a miss
    // Banked progress, plus ticks in the window that is still open.
    fun shown() = if (waiting()) total else total + count * workout.unitsPerTick
}

// needed = how many ticks it takes to complete a window. Any boxes count.
enum class Workout(
    val title: String, val colour: Int, val needed: Int,
    val groups: List<Group>
) {
    STRENGTH("Strength", 0xFFF2A33A.toInt(), 5, listOf(
        Group("Chest and shoulders", listOf(Exercises.pushUps, Exercises.press)),
        Group("Back", listOf(Exercises.rows, Exercises.deadlifts)),
        Group("Arms", listOf(Exercises.curls, Exercises.extensions)),
        Group("Legs", listOf(
            Exercises.squats, Exercises.goblet, Exercises.lunges,
            Exercises.weightedLunges, Exercises.calfRaises
        )),
        Group("Core", listOf(Exercises.sitUps, Exercises.plank, Exercises.crunches))
    )),
    CARDIO("Cardio", 0xFF4FA8FF.toInt(), 3, listOf(
        Group("Any three", listOf(
            Exercises.walk1, Exercises.walk2, Exercises.walk3,
            Exercises.jog, Exercises.pedal, Exercises.boxing
        ))
    ));

    val unitsPerTick get() = UNITS_PER_WORKOUT / needed

    fun names(ticks: Int) = groups.flatMap { it.exercises }
        .filterIndexed { i, _ -> ticks and (1 shl i) != 0 }.map { it.name }

    private fun loadHistory(p: SharedPreferences): List<Entry> {
        p.getString("${name}_log", null)?.let { return decode(it) }
        // The last version only saved 1 (completed) or 0 (missed).
        val old = p.getString("${name}_history", "")!!
        val ticks = p.getInt("${name}_ticks", 0)
        return old.mapIndexed { i, c ->
            val latestDone = i == old.lastIndex && c == '1' && count(ticks) >= needed
            Entry(c == '1', 0, if (latestDone) names(ticks) else emptyList())
        }
    }

    // ticks has one bit per box, numbered down the screen.
    fun count(ticks: Int) = Integer.bitCount(ticks)

    // Test mode has its own save file, so it can't touch your real progress.
    private fun prefs(c: Context, test: Boolean) =
        c.getSharedPreferences(if (test) "fitness_test" else "fitness", Context.MODE_PRIVATE)

    fun hour(test: Boolean) = if (test) TEST_HOUR else 60 * 60 * 1000L
    fun window(test: Boolean) = WINDOW_HOURS * hour(test)

    // Reads the save, first catching up on anything that happened while away.
    fun state(c: Context, test: Boolean): State {
        val p = prefs(c, test)
        if (!p.contains("${name}_units") && p.contains("${name}_openAt")) upgrade(p)
        val old = State(
            this,
            p.getInt("${name}_units", 0),
            p.getLong("${name}_openAt", 0),
            p.getInt("${name}_ticks", 0),
            p.getLong("${name}_previous", 0),
            loadHistory(p)
        )
        var s = old
        val now = System.currentTimeMillis()
        // Cooldown is over: clear the completed boxes.
        if (s.openAt <= now && s.count >= needed) s = s.copy(ticks = 0)
        // Missed windows: keep the ticks, take the penalty, then open again after the gap.
        if (s.openAt != 0L && now >= s.openAt + window(test)) {
            val cycle = window(test) + EXPIRED_HOURS * hour(test)
            val missed = (now - s.openAt - window(test)) / cycle + 1
            s = s.copy(
                total = s.total + s.count * unitsPerTick - MISS_PENALTY * missed.toInt(),
                openAt = s.openAt + missed * cycle,
                ticks = 0,
                // The first missed window keeps whatever you had ticked.
                history = (s.history + (maxOf(0L, missed - HISTORY_KEPT) until missed).map { i ->
                    Entry(false, s.openAt + window(test) + i * cycle,
                        if (i == 0L) names(s.ticks) else emptyList())
                }).takeLast(HISTORY_KEPT)
            )
        }
        if (s != old) save(c, test, s)
        return s
    }

    // The last version counted 12 units a level and had different boxes.
    private fun upgrade(p: SharedPreferences) {
        val done = Integer.bitCount(p.getInt("${name}_ticks", 0)) >= 3 &&
            p.getLong("${name}_openAt", 0) > System.currentTimeMillis()
        val boxes = groups.sumOf { it.exercises.size }
        p.edit()
            .putInt("${name}_units", p.getInt("${name}_total", p.getInt("${name}_points", 0) * 3) * 5)
            // Stay "complete" if you were resting; otherwise clear the old boxes.
            .putInt("${name}_ticks", if (done) (1 shl boxes) - 1 else 0)
            .apply()
    }

    private fun save(c: Context, test: Boolean, s: State) {
        prefs(c, test).edit()
            .putInt("${name}_units", s.total)
            .putLong("${name}_openAt", s.openAt)
            .putInt("${name}_ticks", s.ticks)
            .putLong("${name}_previous", s.previous)
            .putString("${name}_log", encode(s.history))
            .apply()
    }

    // Tick or untick a box.
    fun tick(c: Context, test: Boolean, box: Int, on: Boolean) {
        val old = state(c, test)
        if (old.expired()) return
        val now = System.currentTimeMillis()
        val ticks = if (on) old.ticks or (1 shl box) else old.ticks and (1 shl box).inv()
        var s = old.copy(ticks = ticks)
        if (!old.coolingDown()) {
            // The very first tick starts the first window.
            if (s.openAt == 0L) s = s.copy(openAt = now)
            if (s.count >= needed) s = s.copy(
                total = s.total + UNITS_PER_WORKOUT,
                previous = s.openAt,
                history = (s.history + Entry(true, now, names(ticks))).takeLast(HISTORY_KEPT),
                openAt = now + COOLDOWN_HOURS * hour(test)
            )
        } else if (s.count < needed) {
            // Unticked after completing: take it back and reopen that window.
            s = s.copy(
                total = s.total - UNITS_PER_WORKOUT, openAt = s.previous,
                history = s.history.dropLast(1)
            )
        }
        // Changed boxes while resting: update what that workout recorded.
        if (old.coolingDown() && s.count >= needed && s.history.lastOrNull()?.done == true) {
            s = s.copy(history = s.history.dropLast(1) + s.history.last().copy(names = names(ticks)))
        }
        save(c, test, s)
        schedule(c, test)
    }

    // Test mode: open a window right now instead of waiting for a tick.
    fun startTest(c: Context) {
        reset(c, true)
        save(c, true, State(this, 0, System.currentTimeMillis(), 0, 0))
        schedule(c, true)
    }

    // Set one alarm for the next thing worth telling you about.
    fun schedule(c: Context, test: Boolean) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        alarms.cancel(alarm(c, test, 0))
        val s = state(c, test)
        if (s.openAt == 0L) return
        val events = listOf(s.openAt to WINDOW_HOURS) +
            REMINDER_HOURS.map { s.openAt + (WINDOW_HOURS - it) * hour(test) to it } +
            (s.openAt + window(test) to 0) // 0 hours left = expired
        val (time, hoursLeft) = events.first { it.first > System.currentTimeMillis() }
        val intent = alarm(c, test, hoursLeft)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        }
    }

    fun reset(c: Context, test: Boolean) {
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c, test, 0))
        prefs(c, test).edit()
            .remove("${name}_units").remove("${name}_total").remove("${name}_openAt")
            .remove("${name}_ticks").remove("${name}_previous").remove("${name}_history").remove("${name}_log")
            .apply()
    }

    private fun alarm(c: Context, test: Boolean, hoursLeft: Int) = PendingIntent.getBroadcast(
        c, if (test) ordinal + 10 else ordinal,
        Intent(c, AlarmReceiver::class.java)
            .putExtra("workout", name).putExtra("test", test).putExtra("left", hoursLeft),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
