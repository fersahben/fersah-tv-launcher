package com.example.hizlitv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class RamRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var percent: Int = 0
    private val rect = RectF()
    private val density = resources.displayMetrics.density

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        color = Color.parseColor("#38FFFFFF")
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.2f * density
        color = Color.parseColor("#FBBF24")
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 9.5f * density
        isFakeBoldText = true
    }

    fun setPercent(value: Int) {
        percent = value.coerceIn(0, 100)
        progressPaint.color = when {
            percent >= 82 -> Color.parseColor("#EF4444")
            percent >= 65 -> Color.parseColor("#FBBF24")
            else -> Color.parseColor("#34D399")
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 3f * density
        rect.set(pad, pad, width - pad, height - pad)
        canvas.drawOval(rect, trackPaint)
        val sweep = 360f * (percent / 100f)
        canvas.drawArc(rect, -90f, sweep, false, progressPaint)

        val cx = width / 2f
        val cy = height / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText("$percent%", cx, cy, textPaint)
    }
}
