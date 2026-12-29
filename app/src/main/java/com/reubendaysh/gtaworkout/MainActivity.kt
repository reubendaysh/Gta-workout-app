package com.reubendaysh.gtaworkout

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val refreshers = mutableListOf<() -> Unit>()
    private lateinit var testMode: Switch
    private lateinit var preview: Button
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
                Workout.values().forEach {
                    if (on) it.startTest(this@MainActivity) else it.reset(this@MainActivity, true)
                }
                preview.visibility = if (on) View.VISIBLE else View.GONE
                if (!on) testMode.visibility = View.GONE
                refresh()
            }
        }
        page.addView(text("History", 16f, grey).apply { setPadding(0, dp(32), 0, dp(4)) })
        Workout.values().forEach { history(page, it) }
        // Hidden unless it's on. Hold your profile picture to show it.
        testMode.visibility = if (testMode.isChecked) View.VISIBLE else View.GONE
        page.addView(testMode, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(32) })

        preview = Button(this).apply {
            text = "Preview notification"
            visibility = if (testMode.isChecked) View.VISIBLE else View.GONE
            // Sends the same message the 24 hour alarm would.
            setOnClickListener {
                sendBroadcast(Intent(this@MainActivity, AlarmReceiver::class.java)
                    .putExtra("workout", Workout.STRENGTH.name)
                    .putExtra("test", true)
                    .putExtra("left", 24))
            }
        }
        page.addView(preview)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF111111.toInt())
            fitsSystemWindows = true
            addView(page)
        })
    }

    override fun onResume() {
        super.onResume()
        Workout.values().forEach { it.schedule(this, test) }
        tick.run()
    }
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
        photo.setOnLongClickListener { testMode.visibility = View.VISIBLE; true }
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

    // The last 10 windows: filled = completed, faded = partly, outline = missed.
    // Tap a circle to see what was ticked.
    private fun history(page: LinearLayout, workout: Workout) {
        page.addView(text(workout.title, 14f, Color.WHITE).apply { setPadding(0, dp(12), 0, dp(8)) })
        val line = LinearLayout(this)
        val dots = List(10) { View(this) }
        dots.forEach { dot ->
            val slot = FrameLayout(this)
            slot.addView(dot, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            line.addView(slot, LinearLayout.LayoutParams(0, dp(40), 1f))
        }
        page.addView(line)
        refreshers.add {
            val past = workout.state(this, test).history.takeLast(10)
            line.contentDescription = "${workout.title}: ${past.count { it.done }} of ${past.length} recent windows completed"
            dots.forEachIndexed { i, dot ->
                val result = past.getOrNull(i)
                dot.scaleX = if (result == null) 0.3f else 1f
                dot.scaleY = dot.scaleX
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (result == null) setColor(0xFF555555.toInt())
                    else if (result.done) setColor(workout.colour)
                    else {
                        setStroke(dp(2), workout.colour)
                        if (result.names.isNotEmpty()) setColor((workout.colour and 0x00FFFFFF) or 0x66000000)
                    }
                }
                val slot = dot.parent as View
                slot.setOnClickListener(result?.let { entry -> View.OnClickListener { details(workout, entry) } })
                slot.isClickable = result != null
            }
        }
    }

    private fun details(workout: Workout, entry: Entry) {
        val result = if (entry.done) "completed" else if (entry.names.isEmpty()) "missed" else "partly done"
        val date = if (entry.time == 0L) "Date not recorded"
            else SimpleDateFormat("EEE d MMM, h:mm a", Locale.getDefault()).format(Date(entry.time))
        val done = if (entry.names.isNotEmpty()) entry.names.joinToString("\n") { "• $it" }
            else if (entry.done) "Exercises not recorded" else "Nothing ticked"
        AlertDialog.Builder(this).setTitle("${workout.title}: $result")
            .setMessage("$date\n\n$done").setPositiveButton("Close", null).show()
    }

    private fun row(workout: Workout): LinearLayout {
        val ring = Ring(this, workout.colour)
        val label = text(workout.title, 22f, Color.WHITE)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(workout.colour)
        }
        val status = text("", 14f, grey)

        refreshers.add {
            val s = workout.state(this, test)
            ring.show(
                Math.floorDiv(s.shown(), UNITS_PER_LEVEL),
                Math.floorMod(s.shown(), UNITS_PER_LEVEL).toFloat() / UNITS_PER_LEVEL
            )
            if (s.coolingDown() || s.expired()) {
                bar.visibility = View.GONE
                status.text = if (s.expired()) "Workout window expired."
                    else "Workout complete. Rest and Recover."
            } else {
                val window = workout.window(test)
                val left = if (s.openAt == 0L) window
                    else s.openAt + window - System.currentTimeMillis()
                bar.visibility = View.VISIBLE
                bar.progress = (left * 1000 / window).toInt()
                val hour = workout.hour(test)
                status.text = "${(left + hour - 1) / hour}h" // round up to whole hours
            }
        }

        val words = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, 0, 0)
            addView(label); addView(bar); addView(status)
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(20), 0, dp(20))
            addView(ring, LinearLayout.LayoutParams(dp(96), dp(96)))
            addView(words, LinearLayout.LayoutParams(0, -2, 1f))
            isFocusable = true
            setOnClickListener {
                startActivity(Intent(this@MainActivity, ChecklistActivity::class.java)
                    .putExtra("workout", workout.name).putExtra("test", test))
            }
        }
    }

    private fun refresh() = refreshers.forEach { it() }

    private fun text(value: String, size: Float, colour: Int) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(colour)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
