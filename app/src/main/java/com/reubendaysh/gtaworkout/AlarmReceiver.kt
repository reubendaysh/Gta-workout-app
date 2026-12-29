package com.reubendaysh.gtaworkout

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

private const val GAP = 10_000L // at least 10 seconds between notifications

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra("workout")
        if (name == null) {
            // Phone restarted or app updated: alarms were wiped, so set them again.
            Workout.values().forEach { it.schedule(context, false) }
            return
        }
        val workout = Workout.valueOf(name)
        val left = intent.getIntExtra("left", WINDOW_HOURS)

        if (!intent.getBooleanExtra("delayed", false)) {
            workout.schedule(context, intent.getBooleanExtra("test", false)) // line up the next one
            // Take the next free slot. If it isn't now, come back then.
            val prefs = context.getSharedPreferences("notifications", Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val last = prefs.getLong("last", 0)
            // (A "last" far in the future means the phone's clock changed: ignore it.)
            val slot = if (last > now + 60_000) now else maxOf(now, last + GAP)
            prefs.edit().putLong("last", slot).apply()
            if (slot > now) {
                later(context, workout, intent, slot)
                return
            }
        }
        post(context, workout, left)
    }

    private fun later(context: Context, workout: Workout, original: Intent, time: Long) {
        // Each workout and message type gets its own slot, so none overwrite each other.
        val pending = PendingIntent.getBroadcast(
            context, 100 + workout.ordinal * 100 + original.getIntExtra("left", 0),
            Intent(original).putExtra("delayed", true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
        }
    }

    private fun post(context: Context, workout: Workout, left: Int) {
        val lower = workout.title.lowercase()
        val (title, message) = when (left) {
            0 -> "${workout.title} workout window expired" to "Some progress was lost."
            WINDOW_HOURS -> "${workout.title} window open" to "Time for your $lower workout."
            24 -> "${workout.title} reminder" to "Don't forget your $lower workout."
            12 -> "${workout.title} window closing" to "There's still time to train."
            else -> "${workout.title}: last chance" to "Your window is about to close."
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("reminders", "Reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            workout.ordinal,
            Notification.Builder(context, "reminders")
                .setSmallIcon(R.drawable.ic_dumbbell)
                .setContentTitle(title)
                .setContentText(message)
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
        )
    }
}
