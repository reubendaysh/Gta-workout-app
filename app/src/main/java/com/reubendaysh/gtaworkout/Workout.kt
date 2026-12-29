package com.reubendaysh.gtaworkout

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

// ---- The rules. Change these numbers to tune the app. ----
const val POINTS_PER_LEVEL = 4
const val GRACE_HOURS = 48 // after a window opens, lose 1 point per this long
const val HOUR = 60 * 60 * 1000L

enum class Workout(val title: String, val rechargeHours: Int) {
    STRENGTH("Strength", 48),
    CARDIO("Cardio", 24);

    private fun prefs(c: Context) = c.getSharedPreferences("workouts", Context.MODE_PRIVATE)

    fun nextAt(c: Context) = prefs(c).getLong("${name}_next", 0)
    fun canUndo(c: Context) = prefs(c).contains("${name}_old_points")

    // Saved points, minus any lost since the window opened. No upper or lower limit.
    fun points(c: Context): Int {
        val saved = prefs(c).getInt("${name}_count", 0)
        val next = nextAt(c)
        if (next == 0L) return saved
        val grace = prefs(c).getLong("${name}_grace", GRACE_HOURS * HOUR)
        val late = System.currentTimeMillis() - next
        return saved - (maxOf(0L, late) / grace).toInt()
    }

    fun log(c: Context, testMode: Boolean) {
        val length = if (testMode) 60_000L else rechargeHours * HOUR
        val p = prefs(c)
        p.edit()
            // Remember how things were, for Undo.
            .putInt("${name}_old_points", points(c))
            .putLong("${name}_old_next", nextAt(c))
            .putLong("${name}_old_grace", p.getLong("${name}_grace", GRACE_HOURS * HOUR))
            .putInt("${name}_count", points(c) + 1)
            .putLong("${name}_grace", if (testMode) 60_000L else GRACE_HOURS * HOUR)
            .putLong("${name}_next", System.currentTimeMillis() + length)
            .apply()
        schedule(c)
    }

    fun undo(c: Context) {
        val p = prefs(c)
        p.edit()
            .putInt("${name}_count", p.getInt("${name}_old_points", 0))
            .putLong("${name}_next", p.getLong("${name}_old_next", 0))
            .putLong("${name}_grace", p.getLong("${name}_old_grace", GRACE_HOURS * HOUR))
            .remove("${name}_old_points")
            .apply()
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c))
        schedule(c)
    }

    // Ask Android to wake us when the window reopens.
    fun schedule(c: Context) {
        if (nextAt(c) <= System.currentTimeMillis()) return
        c.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt(c), alarm(c))
    }

    private fun alarm(c: Context) = PendingIntent.getBroadcast(
        c, ordinal,
        Intent(c, AlarmReceiver::class.java).putExtra("workout", name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
