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
        testMode = Switch(this).apply {
            text = "Test mode (1 minute timers)"
            setTextColor(grey)
            isChecked = profile.getBoolean("test", false)
            setOnCheckedChangeListener { _, on ->
                profile.edit().putBoolean("test", on).apply()
                // Test progress starts from zero each time and is thrown away after.
                Workout.values().forEach { it.reset(this@MainActivity, true) }
                refresh()
            }
        }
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

    private val test get() = testMode.isChecked

    private fun row(workout: Workout): LinearLayout {
        val ring = Ring(this)
        val label = text(workout.title, 22f, Color.WHITE)
        val status = text("", 14f, grey)

        refreshers.add {
            val now = System.currentTimeMillis()
            val s = workout.state(this, test)
            // Ticks count as part of a point, so one box already moves the ring.
            val partial = Integer.bitCount(s.ticks).toFloat() / TICKS_PER_POINT
            val progress = (Math.floorMod(s.points, POINTS_PER_LEVEL) + partial) / POINTS_PER_LEVEL
            ring.show(Math.floorDiv(s.points, POINTS_PER_LEVEL), progress)
            status.text = when {
                s.openAt == 0L -> "Window open"
                s.openAt > now -> "Next window in ${time(s.openAt - now)}"
                else -> "Window closes in ${time(s.openAt + workout.windowLength(test) - now)}"
            }
        }

        val words = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, 0, 0)
            addView(label); addView(status)
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(20), 0, dp(20))
            addView(ring, LinearLayout.LayoutParams(dp(96), dp(96)))
            addView(words, LinearLayout.LayoutParams(0, -2, 1f))
            isFocusable = true
            setOnClickListener { checklist(workout) }
        }
    }

    // The tick box list for one workout.
    private fun checklist(workout: Workout) {
        val s = workout.state(this, test)
        val dialog = AlertDialog.Builder(this)
        if (s.openAt > System.currentTimeMillis()) {
            dialog.setTitle("${workout.title}: cooling down")
                .setMessage("Next window in ${time(s.openAt - System.currentTimeMillis())}.")
            if (workout.canUndo(this, test)) dialog.setNeutralButton("Undo last point") { _, _ ->
                workout.undo(this, test); refresh()
            }
        } else {
            val ticked = BooleanArray(workout.exercises.size) { s.ticks and (1 shl it) != 0 }
            dialog.setTitle("${workout.title}: tick any $TICKS_PER_POINT")
                .setMultiChoiceItems(workout.exercises.toTypedArray(), ticked) { list, box, on ->
                    val before = Math.floorDiv(workout.state(this, test).points, POINTS_PER_LEVEL)
                    val earned = workout.tick(this, test, box, on)
                    val after = workout.state(this, test)
                    refresh()
                    if (earned) {
                        list.dismiss()
                        val level = Math.floorDiv(after.points, POINTS_PER_LEVEL)
                        if (level > before) popup("Level up!", "${workout.title} is now level $level.")
                        else popup("Point earned", "${workout.title} is done for this window.")
                    } else if (on) {
                        popup("Progress made",
                            "${Integer.bitCount(after.ticks)} of $TICKS_PER_POINT towards a ${workout.title.lowercase()} point.")
                    }
                }
        }
        dialog.setPositiveButton("Close", null).show()
    }

    private fun popup(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("OK", null).show()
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
