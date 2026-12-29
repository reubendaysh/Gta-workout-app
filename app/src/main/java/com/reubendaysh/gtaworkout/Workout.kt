package com.reubendaysh.gtaworkout

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

// ---- The rules. Change these numbers to tune the app. ----
const val POINTS_PER_LEVEL = 4
const val TICKS_PER_POINT = 3
const val HOUR = 60 * 60 * 1000L
const val WINDOW = 48 * HOUR   // how long you have to train
const val COOLDOWN = 48 * HOUR // rest before the next window
const val TEST_TIME = 60_000L  // test mode uses 1 minute for both

// Test mode has its own save file, so it can't touch your real progress.
class State(val points: Int, val openAt: Long, val ticks: Int) // ticks: one bit per box

enum class Workout(val title: String, val exercises: List<String>) {
    STRENGTH("Strength", listOf("Exercise 1", "Exercise 2", "Exercise 3", "Exercise 4")),
    CARDIO("Cardio", listOf("Activity 1", "Activity 2", "Activity 3", "Activity 4"));

    private fun prefs(c: Context, test: Boolean) =
        c.getSharedPreferences(if (test) "fitness_test" else "fitness", Context.MODE_PRIVATE)

    fun windowLength(test: Boolean) = if (test) TEST_TIME else WINDOW
    fun cooldownLength(test: Boolean) = if (test) TEST_TIME else COOLDOWN

    // Reads the save, first applying any windows that were missed.
    // openAt = when the current or next window opens. 0 = not started yet.
    fun state(c: Context, test: Boolean): State {
        val p = prefs(c, test)
        var points = p.getInt("${name}_points", 0)
        var openAt = p.getLong("${name}_openAt", 0)
        var ticks = p.getInt("${name}_ticks", 0)
        val window = windowLength(test)
        val now = System.currentTimeMillis()
        if (openAt != 0L && now >= openAt + window) {
            val cycle = window + cooldownLength(test)
            val missed = (now - openAt - window) / cycle + 1
            points -= missed.toInt()
            openAt += missed * cycle
            ticks = 0
            save(c, test, State(points, openAt, ticks))
            p.edit().remove("${name}_undo").apply()
        }
        return State(points, openAt, ticks)
    }

    private fun save(c: Context, test: Boolean, s: State) {
        prefs(c, test).edit()
            .putInt("${name}_points", s.points)
            .putLong("${name}_openAt", s.openAt)
            .putInt("${name}_ticks", s.ticks)
            .apply()
    }

    // Tick or untick a box. Returns true if that earned a point.
    fun tick(c: Context, test: Boolean, box: Int, on: Boolean): Boolean {
        val old = state(c, test)
        val now = System.currentTimeMillis()
        if (old.openAt > now) return false // still cooling down
        val ticks = if (on) old.ticks or (1 shl box) else old.ticks and (1 shl box).inv()
        val earned = Integer.bitCount(ticks) >= TICKS_PER_POINT
        if (earned) {
            prefs(c, test).edit()
                .putString("${name}_undo", "${old.points},${old.openAt},${old.ticks}").apply()
            save(c, test, State(old.points + 1, now + cooldownLength(test), 0))
        } else {
            // The very first tick starts the first window's countdown.
            val openAt = if (old.openAt == 0L) now else old.openAt
            save(c, test, State(old.points, openAt, ticks))
        }
        schedule(c, test)
        return earned
    }

    fun canUndo(c: Context, test: Boolean) = prefs(c, test).contains("${name}_undo")

    fun undo(c: Context, test: Boolean) {
        val saved = prefs(c, test).getString("${name}_undo", null)?.split(",") ?: return
        save(c, test, State(saved[0].toInt(), saved[1].toLong(), saved[2].toInt()))
        prefs(c, test).edit().remove("${name}_undo").apply()
        schedule(c, test)
    }

    // Ask Android to wake us when the next window opens.
    fun schedule(c: Context, test: Boolean) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        alarms.cancel(alarm(c, test))
        val s = state(c, test)
        if (s.openAt == 0L) return
        val next = if (s.openAt > System.currentTimeMillis()) s.openAt
            else s.openAt + windowLength(test) + cooldownLength(test)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(c, test))
    }

    fun reset(c: Context, test: Boolean) {
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c, test))
        prefs(c, test).edit()
            .remove("${name}_points").remove("${name}_openAt")
            .remove("${name}_ticks").remove("${name}_undo")
            .apply()
    }

    private fun alarm(c: Context, test: Boolean) = PendingIntent.getBroadcast(
        c, if (test) ordinal + 10 else ordinal,
        Intent(c, AlarmReceiver::class.java).putExtra("workout", name).putExtra("test", test),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
