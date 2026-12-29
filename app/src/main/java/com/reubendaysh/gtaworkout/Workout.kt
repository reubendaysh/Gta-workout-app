package com.reubendaysh.gtaworkout

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

// ---- The rules. Change these numbers to tune the app. ----
const val MAX_LEVEL = 4
const val WORKOUTS_PER_LEVEL = 4
const val HOUR = 60 * 60 * 1000L

enum class Workout(val title: String, val rechargeHours: Int, val colour: Int) {
    STRENGTH("Strength", 48, 0xFFF2A33A.toInt()),
    CARDIO("Cardio", 24, 0xFF4FA8FF.toInt());

    private fun prefs(c: Context) = c.getSharedPreferences("workouts", Context.MODE_PRIVATE)

    fun count(c: Context) = prefs(c).getInt("${name}_count", 0)
    fun nextAt(c: Context) = prefs(c).getLong("${name}_next", 0)
    fun rechargeLength(c: Context) = prefs(c).getLong("${name}_length", rechargeHours * HOUR)

    fun log(c: Context, testMode: Boolean) {
        val length = if (testMode) 60_000L else rechargeHours * HOUR
        prefs(c).edit()
            .putInt("${name}_count", count(c) + 1)
            .putLong("${name}_length", length)
            .putLong("${name}_next", System.currentTimeMillis() + length)
            .apply()
        schedule(c)
    }

    fun undo(c: Context) {
        prefs(c).edit()
            .putInt("${name}_count", maxOf(0, count(c) - 1))
            .putLong("${name}_next", 0)
            .apply()
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c))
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
