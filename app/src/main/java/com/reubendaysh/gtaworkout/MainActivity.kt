package com.reubendaysh.gtaworkout

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val refreshers = mutableListOf<() -> Unit>()
    private lateinit var testMode: Switch

    // Redraws once a second so the countdowns move.
    private val tick = object : Runnable {
        override fun run() {
            refreshers.forEach { it() }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        page.addView(text("Fitness", 28f, Color.WHITE))
        Workout.values().forEach { page.addView(card(it), spaced()) }
        testMode = Switch(this).apply { text = "Test mode (1 minute recharge)" }
        page.addView(testMode, spaced())

        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF101114.toInt())
            fitsSystemWindows = true
            addView(page)
        })
    }

    override fun onResume() { super.onResume(); tick.run() }
    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }

    private fun card(workout: Workout): LinearLayout {
        val title = text(workout.title, 20f, workout.colour)
        val level = text("", 14f, Color.LTGRAY)
        val progress = bar(workout.colour)
        val window = text("", 14f, Color.WHITE)
        val recharge = bar(workout.colour)
        val log = Button(this).apply {
            text = "Log workout"
            setOnClickListener { workout.log(this@MainActivity, testMode.isChecked); tick() }
        }
        val undo = Button(this).apply {
            text = "Undo last"
            setOnClickListener { workout.undo(this@MainActivity); tick() }
        }

        refreshers.add {
            val count = workout.count(this)
            val number = minOf(MAX_LEVEL, 1 + count / WORKOUTS_PER_LEVEL)
            val done = if (number == MAX_LEVEL) WORKOUTS_PER_LEVEL else count % WORKOUTS_PER_LEVEL
            level.text = if (number == MAX_LEVEL) "Level $number/$MAX_LEVEL (max)"
                else "Level $number/$MAX_LEVEL: $done of $WORKOUTS_PER_LEVEL workouts"
            progress.progress = done * 1000 / WORKOUTS_PER_LEVEL

            val left = workout.nextAt(this) - System.currentTimeMillis()
            val open = left <= 0
            window.text = if (open) "Workout window open" else "Recharging: ${time(left)}"
            recharge.progress = if (open) 1000
                else (1000 - left * 1000 / workout.rechargeLength(this)).toInt()
            log.isEnabled = open
            undo.isEnabled = count > 0
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(0xFF1C1E24.toInt())
                cornerRadius = dp(16).toFloat()
            }
            listOf(title, level, progress, window, recharge, log, undo).forEach { addView(it) }
        }
    }

    private fun tick() = refreshers.forEach { it() }

    private fun time(ms: Long): String {
        val s = ms / 1000
        return "%dh %02dm %02ds".format(s / 3600, s / 60 % 60, s % 60)
    }

    private fun text(value: String, size: Float, colour: Int) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(colour)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun bar(colour: Int) =
        ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(colour)
        }

    private fun spaced() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
