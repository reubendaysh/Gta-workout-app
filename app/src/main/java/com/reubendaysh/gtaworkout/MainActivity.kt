package com.reubendaysh.gtaworkout

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.io.File

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val refreshers = mutableListOf<() -> Unit>()
    private lateinit var testMode: Switch
    private lateinit var photo: ImageView
    private val photoFile by lazy { File(filesDir, "profile") }
    private val profile by lazy { getSharedPreferences("profile", MODE_PRIVATE) }
    private val grey = 0xFF8C8C8C.toInt()

    private val tick = object : Runnable {
        override fun run() {
            refresh()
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
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        page.addView(header())
        Workout.values().forEach {
            page.addView(row(it))
            page.addView(View(this).apply { setBackgroundColor(0xFF333333.toInt()) },
                LinearLayout.LayoutParams(-1, dp(1)))
        }
        testMode = Switch(this).apply { text = "Test mode (1 minute timers)"; setTextColor(grey) }
        page.addView(testMode, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(32) })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF111111.toInt())
            fitsSystemWindows = true
            addView(page)
        })
    }

    override fun onResume() { super.onResume(); tick.run() }
    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }

    private fun header() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, dp(16))
        photo = ImageView(this@MainActivity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF333333.toInt())
            contentDescription = "Profile picture"
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setOval(0, 0, view.width, view.height)
            }
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1)
            }
        }
        showPhoto()
        addView(photo, LinearLayout.LayoutParams(dp(48), dp(48)))
        val name = text(profile.getString("name", "Tap to set name")!!, 20f, Color.WHITE)
        name.setPadding(dp(12), 0, 0, 0)
        name.setOnClickListener {
            val input = EditText(this@MainActivity).apply { setText(profile.getString("name", "")) }
            AlertDialog.Builder(this@MainActivity).setTitle("Your name").setView(input)
                .setPositiveButton("Save") { _, _ ->
                    val value = input.text.toString().trim()
                    if (value.isNotEmpty()) {
                        profile.edit().putString("name", value).apply()
                        name.text = value
                    }
                }
                .setNegativeButton("Cancel", null).show()
        }
        addView(name)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        contentResolver.openInputStream(uri)?.use { input ->
            photoFile.outputStream().use { input.copyTo(it) }
        }
        showPhoto()
    }

    private fun showPhoto() {
        if (!photoFile.exists()) return
        // Shrink big camera photos so they don't use up memory.
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photoFile.path, options)
        options.inSampleSize = maxOf(1, maxOf(options.outWidth, options.outHeight) / 512)
        options.inJustDecodeBounds = false
        photo.setImageBitmap(BitmapFactory.decodeFile(photoFile.path, options))
    }

    private fun row(workout: Workout): LinearLayout {
        val level = text("", 72f, Color.WHITE)
        val label = text("${workout.title} level", 16f, Color.WHITE)
        val points = text("", 14f, Color.WHITE).apply { gravity = Gravity.END }
        val status = text("", 14f, grey).apply { gravity = Gravity.END }

        refreshers.add {
            val total = workout.points(this)
            // floorDiv keeps levels right below zero: -1 point is level -1, 3 of 4.
            level.text = Math.floorDiv(total, POINTS_PER_LEVEL).toString()
            points.text = "${Math.floorMod(total, POINTS_PER_LEVEL)} of $POINTS_PER_LEVEL points"
            val left = workout.nextAt(this) - System.currentTimeMillis()
            status.text = if (left <= 0) "Ready now" else "Ready in ${time(left)}"
        }

        val leftSide = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(level); addView(label)
        }
        val rightSide = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(points); addView(status)
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, dp(20))
            addView(leftSide, LinearLayout.LayoutParams(0, -2, 1f))
            addView(rightSide)
            setOnClickListener { choose(workout) }
        }
    }

    // Tapping a row asks what to do.
    private fun choose(workout: Workout) {
        val dialog = AlertDialog.Builder(this).setTitle(workout.title)
        val open = workout.nextAt(this) <= System.currentTimeMillis()
        dialog.setMessage(if (open) "Did you finish a workout?" else "Still recharging.")
        if (open) dialog.setPositiveButton("Log workout") { _, _ ->
            workout.log(this, testMode.isChecked); refresh()
        }
        if (workout.canUndo(this)) dialog.setNeutralButton("Undo last") { _, _ ->
            workout.undo(this); refresh()
        }
        dialog.setNegativeButton("Cancel", null).show()
    }

    private fun refresh() = refreshers.forEach { it() }

    private fun time(ms: Long): String {
        val minutes = ms / 60_000
        return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m"
            else if (minutes >= 1) "${minutes}m" else "${ms / 1000}s"
    }

    private fun text(value: String, size: Float, colour: Int) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(colour)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
