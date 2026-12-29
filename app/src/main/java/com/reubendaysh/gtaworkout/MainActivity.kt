package com.reubendaysh.gtaworkout

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Android 13+ has to ask before an app may notify.
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val button = Button(this).apply {
            text = "Send test notification"
            setOnClickListener { sendNotification() }
        }
        setContentView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(button)
        })
    }

    private fun sendNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        // Every notification belongs to a "channel" you can mute in settings.
        manager.createNotificationChannel(
            NotificationChannel("reminders", "Reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        val notification = Notification.Builder(this, "reminders")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("It works")
            .setContentText("Notifications are working.")
            .build()
        manager.notify(1, notification)
    }
}
