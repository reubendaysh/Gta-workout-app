package com.reubendaysh.gtaworkout

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

// ---- The rules. Change these numbers to tune the app. ----
// Progress is counted in "ticks", so nothing gets lost to rounding.
const val TICKS_TO_COMPLETE = 3   // boxes needed to complete a window
const val TICKS_PER_LEVEL = 12    // so one completed window is 25% of a level
const val MISS_PENALTY = 3        // a missed window takes off 25%
const val WINDOW_HOURS = 48
const val COOLDOWN_HOURS = 48
const val EXPIRED_HOURS = 2     // gap after a missed window
val REMINDER_HOURS = listOf(24, 12, 6) // notify with this long left
const val TEST_HOUR = 5_000L      // test mode: an "hour" lasts 5 seconds

// openAt = when the current or next window opens (0 = not started).
// previous = the window you completed, so it can be un-completed.
data class State(val total: Int, val openAt: Long, val ticks: Int, val previous: Long) {
    val count get() = Integer.bitCount(ticks) // ticks has one bit per box
    private fun waiting() = openAt > System.currentTimeMillis()
    fun coolingDown() = waiting() && count >= TICKS_TO_COMPLETE // resting after success
    fun expired() = waiting() && count < TICKS_TO_COMPLETE      // short gap after a miss
    // Banked progress, plus ticks in the window that is still open.
    fun shown() = if (waiting()) total else total + count
}

enum class Workout(val title: String, val colour: Int, val exercises: List<String>) {
    STRENGTH("Strength", 0xFFF2A33A.toInt(), listOf("Exercise 1", "Exercise 2", "Exercise 3", "Exercise 4")),
    CARDIO("Cardio", 0xFF4FA8FF.toInt(), listOf(
        "Walk 10 min", "Walk another 10 min", "Walk a final 10 min",
        "Jog 10 min", "Pedal machine 10 min"
    ));

    // Test mode has its own save file, so it can't touch your real progress.
    private fun prefs(c: Context, test: Boolean) =
        c.getSharedPreferences(if (test) "fitness_test" else "fitness", Context.MODE_PRIVATE)

    fun hour(test: Boolean) = if (test) TEST_HOUR else 60 * 60 * 1000L
    fun window(test: Boolean) = WINDOW_HOURS * hour(test)

    // Reads the save, first catching up on anything that happened while away.
    fun state(c: Context, test: Boolean): State {
        val p = prefs(c, test)
        val old = State(
            // The last version saved whole points (3 ticks each).
            p.getInt("${name}_total", p.getInt("${name}_points", 0) * 3),
            p.getLong("${name}_openAt", 0),
            p.getInt("${name}_ticks", 0),
            p.getLong("${name}_previous", 0)
        )
        var s = old
        val now = System.currentTimeMillis()
        // Cooldown is over: clear the completed boxes.
        if (s.openAt <= now && s.count >= TICKS_TO_COMPLETE) s = s.copy(ticks = 0)
        // Missed windows: keep the ticks, take the penalty, then open again after the gap.
        if (s.openAt != 0L && now >= s.openAt + window(test)) {
            val cycle = window(test) + EXPIRED_HOURS * hour(test)
            val missed = (now - s.openAt - window(test)) / cycle + 1
            s = s.copy(
                total = s.total + s.count - MISS_PENALTY * missed.toInt(),
                openAt = s.openAt + missed * cycle,
                ticks = 0
            )
        }
        if (s != old) save(c, test, s)
        return s
    }

    private fun save(c: Context, test: Boolean, s: State) {
        prefs(c, test).edit()
            .putInt("${name}_total", s.total)
            .putLong("${name}_openAt", s.openAt)
            .putInt("${name}_ticks", s.ticks)
            .putLong("${name}_previous", s.previous)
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
            if (s.count >= TICKS_TO_COMPLETE) s = s.copy(
                total = s.total + TICKS_TO_COMPLETE,
                previous = s.openAt,
                openAt = now + COOLDOWN_HOURS * hour(test)
            )
        } else if (s.count < TICKS_TO_COMPLETE) {
            // Unticked after completing: take it back and reopen that window.
            s = s.copy(total = s.total - TICKS_TO_COMPLETE, openAt = s.previous)
        }
        save(c, test, s)
        schedule(c, test)
    }

    // Test mode: open a window right now instead of waiting for a tick.
    fun startTest(c: Context) {
        reset(c, true)
        save(c, true, State(0, System.currentTimeMillis(), 0, 0))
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
            .remove("${name}_total").remove("${name}_openAt")
            .remove("${name}_ticks").remove("${name}_previous")
            .apply()
    }

    private fun alarm(c: Context, test: Boolean, hoursLeft: Int) = PendingIntent.getBroadcast(
        c, if (test) ordinal + 10 else ordinal,
        Intent(c, AlarmReceiver::class.java)
            .putExtra("workout", name).putExtra("test", test).putExtra("left", hoursLeft),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
