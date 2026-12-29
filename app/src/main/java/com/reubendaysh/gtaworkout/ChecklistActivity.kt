package com.reubendaysh.gtaworkout

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

// The tick box screen for one workout.
class ChecklistActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val workout by lazy { Workout.valueOf(intent.getStringExtra("workout")!!) }
    private val test by lazy { intent.getBooleanExtra("test", false) }
    private val boxes = mutableListOf<CheckBox>()
    private lateinit var message: TextView
    private var toast: Toast? = null

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        page.addView(Button(this).apply {
            text = "Back"
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(-2, -2))
        page.addView(TextView(this).apply {
            text = workout.title
            textSize = 28f
            setTextColor(workout.colour)
            setPadding(0, pad, 0, pad / 3)
        })
        message = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, pad / 2)
        }
        page.addView(message)
        page.addView(TextView(this).apply {
            text = "Hold an exercise for info."
            textSize = 12f
            setTextColor(Color.GRAY)
        })
        var index = 0 // boxes are numbered down the whole screen
        for (group in workout.groups) {
            page.addView(TextView(this).apply {
                text = group.name
                textSize = 14f
                setTextColor(Color.LTGRAY)
                setPadding(0, pad / 2, 0, 0)
            })
            for (exercise in group.exercises) {
                val number = index++
                val box = CheckBox(this).apply {
                    text = exercise.label
                    textSize = 18f
                    setTextColor(Color.WHITE)
                    buttonTintList = ColorStateList.valueOf(workout.colour)
                    setPadding(pad / 2, pad / 3, 0, pad / 3)
                    // A click only happens when you tap, not when the screen redraws.
                    setOnClickListener { toggle(number, isChecked) }
                    setOnLongClickListener {
                        AlertDialog.Builder(this@ChecklistActivity)
                            .setTitle(exercise.name).setMessage(exercise.info)
                            .setPositiveButton("Close", null).show()
                        true // handled, so holding doesn't tick the box
                    }
                }
                boxes.add(box)
                page.addView(box, LinearLayout.LayoutParams(-1, -2))
            }
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF111111.toInt())
            fitsSystemWindows = true
            addView(page)
        })
    }

    override fun onResume() { super.onResume(); tick.run() }
    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }

    private fun toggle(box: Int, on: Boolean) {
        val before = workout.state(this, test)
        workout.tick(this, test, box, on)
        val after = workout.state(this, test)
        refresh()
        if (!on || before.coolingDown()) return
        val level = Math.floorDiv(after.shown(), UNITS_PER_LEVEL)
        show(when {
            level > Math.floorDiv(before.shown(), UNITS_PER_LEVEL) -> "Level up! ${workout.title} level $level"
            after.coolingDown() -> "${workout.title} workout complete"
            after.count > before.count -> "Progress made: ${after.count} of ${workout.needed}"
            else -> return
        })
    }

    // A small message that fades by itself.
    private fun show(text: String) {
        toast?.cancel()
        toast = Toast.makeText(this, text, Toast.LENGTH_SHORT).also { it.show() }
    }

    private fun refresh() {
        val s = workout.state(this, test)
        boxes.forEachIndexed { index, box ->
            box.isChecked = s.ticks and (1 shl index) != 0
            box.isEnabled = !s.expired()
        }
        message.text = if (s.expired()) "Workout window expired."
            else if (s.coolingDown()) "Workout complete. Rest and Recover."
            else "Tick any ${workout.needed} to complete this workout."
    }
}
