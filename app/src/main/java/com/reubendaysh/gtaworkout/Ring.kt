package com.reubendaysh.gtaworkout

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

// A circle that fills clockwise, with the level in the middle.
class Ring(context: Context) : View(context) {
    private var fraction = 0f
    private var label = "0"
    private val density = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8 * density
    }
    private val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 40 * density
    }

    fun show(level: Int, progress: Float) {
        label = level.toString()
        fraction = progress
        contentDescription = "Level $level, ${(progress * 100).toInt()} percent to next level"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val edge = line.strokeWidth / 2
        line.color = 0xFF333333.toInt()
        canvas.drawArc(edge, edge, width - edge, height - edge, 0f, 360f, false, line)
        line.color = Color.WHITE
        canvas.drawArc(edge, edge, width - edge, height - edge, -90f, 360f * fraction, false, line)
        canvas.drawText(label, width / 2f, height / 2f - (number.ascent() + number.descent()) / 2, number)
    }
}
