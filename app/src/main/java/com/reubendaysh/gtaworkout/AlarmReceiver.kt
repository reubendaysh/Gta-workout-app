package com.reubendaysh.gtaworkout

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra("workout")
        if (name == null) {
            // Phone restarted or app updated: alarms were wiped, so set them again.
            Workout.values().forEach { it.schedule(context, false) }
            return
        }
        val workout = Workout.valueOf(name)
        val test = intent.getBooleanExtra("test", false)
        workout.schedule(context, test) // line up the one after this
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
                .setContentTitle("${workout.title} window open")
                .setContentText("You have ${if (test) "1 minute" else "48 hours"} to earn a point.")
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
        )
    }
}
