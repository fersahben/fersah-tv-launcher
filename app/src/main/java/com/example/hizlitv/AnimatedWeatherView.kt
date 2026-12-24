package com.example.hizlitv

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

class AnimatedWeatherView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class WeatherKind {
        CLEAR_DAY, CLEAR_NIGHT, PARTLY_CLOUDY, CLOUDY, RAIN, STORM, SNOW
    }

    private var kind: WeatherKind = WeatherKind.CLOUDY
    private var phase: Float = 0f

    private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FBBF24")
        style = Paint.Style.FILL
    }
    private val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FDE047")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F1F5F9")
        style = Paint.Style.FILL
    }
    private val cloudBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        style = Paint.Style.FILL
    }
    private val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FACC15")
        style = Paint.Style.FILL
    }
    private val boltPath = Path()

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3200L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    fun setWeatherCode(wmoCode: Int) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isNight = hour < 6 || hour >= 20
        kind = when (wmoCode) {
            0 -> if (isNight) WeatherKind.CLEAR_NIGHT else WeatherKind.CLEAR_DAY
            1, 2 -> WeatherKind.PARTLY_CLOUDY
            3, 45, 48 -> WeatherKind.CLOUDY
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.RAIN
            71, 73, 75, 77, 85, 86 -> WeatherKind.SNOW
            95, 96, 99 -> WeatherKind.STORM
            else -> WeatherKind.CLOUDY
        }
        invalidate()
    }

    fun setAnimating(running: Boolean) {
        if (running && visibility == VISIBLE) {
            if (!animator.isStarted) animator.start()
            else if (animator.isPaused) animator.resume()
        } else {
            if (animator.isRunning) animator.pause()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibility == VISIBLE) animator.start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.cancel()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f

        val drift = sin(phase * Math.PI * 2.0).toFloat() * (s * 0.045f)

        when (kind) {
            WeatherKind.CLEAR_DAY -> drawSun(canvas, cx, cy, s * 0.24f, s * 0.07f)
            WeatherKind.CLEAR_NIGHT -> drawMoonAndStars(canvas, cx, cy, s)
            WeatherKind.PARTLY_CLOUDY -> {
                drawSun(canvas, cx - s * 0.14f, cy - s * 0.14f, s * 0.17f, s * 0.055f)
                drawCloud(canvas, cx + s * 0.05f + drift, cy + s * 0.12f, s * 0.62f, cloudPaint)
            }
            WeatherKind.CLOUDY -> {
                drawCloud(canvas, cx - s * 0.10f - drift * 0.7f, cy - s * 0.06f, s * 0.56f, cloudBackPaint)
                drawCloud(canvas, cx + s * 0.06f + drift, cy + s * 0.10f, s * 0.68f, cloudPaint)
            }
            WeatherKind.RAIN -> {
                drawRain(canvas, cx, cy + s * 0.14f, s)
                drawCloud(canvas, cx + drift * 0.5f, cy - s * 0.08f, s * 0.68f, cloudPaint)
            }
            WeatherKind.STORM -> {
                drawRain(canvas, cx, cy + s * 0.14f, s)
                drawLightning(canvas, cx, cy + s * 0.12f, s)
                drawCloud(canvas, cx + drift * 0.4f, cy - s * 0.10f, s * 0.70f, cloudBackPaint)
            }
            WeatherKind.SNOW -> {
                drawSnow(canvas, cx, cy + s * 0.14f, s)
                drawCloud(canvas, cx + drift * 0.5f, cy - s * 0.08f, s * 0.68f, cloudPaint)
            }
        }
    }

    private fun drawSun(canvas: Canvas, cx: Float, cy: Float, radius: Float, strokeW: Float) {
        canvas.drawCircle(cx, cy, radius, sunPaint)
        rayPaint.strokeWidth = strokeW
        val baseAngle = phase * 360f
        for (i in 0 until 8) {
            val rad = Math.toRadians((baseAngle + i * 45f).toDouble())
            val r1 = radius * 1.32f
            val r2 = radius * 1.72f
            canvas.drawLine(
                cx + (cos(rad) * r1).toFloat(),
                cy + (sin(rad) * r1).toFloat(),
                cx + (cos(rad) * r2).toFloat(),
                cy + (sin(rad) * r2).toFloat(),
                rayPaint
            )
        }
    }

    private fun drawMoonAndStars(canvas: Canvas, cx: Float, cy: Float, s: Float) {
        val r = s * 0.28f
        sunPaint.color = Color.parseColor("#E2E8F0")
        canvas.drawCircle(cx - s * 0.04f, cy, r, sunPaint)
        sunPaint.color = Color.parseColor("#FBBF24")
        val twinkle = (0.5f + 0.5f * sin(phase * Math.PI * 4.0)).toFloat()
        snowPaint.alpha = (120 + (135 * twinkle)).toInt()
        canvas.drawCircle(cx + s * 0.24f, cy - s * 0.22f, s * 0.045f, snowPaint)
        snowPaint.alpha = (255 - (135 * twinkle)).toInt()
        canvas.drawCircle(cx + s * 0.30f, cy + s * 0.06f, s * 0.032f, snowPaint)
        snowPaint.alpha = 255
    }

    private fun drawCloud(canvas: Canvas, cx: Float, cy: Float, width: Float, paint: Paint) {
        val rMain = width * 0.27f
        val rLeft = width * 0.20f
        val rRight = width * 0.22f
        val baseY = cy + rMain * 0.35f
        canvas.drawCircle(cx - width * 0.22f, baseY - rLeft * 0.4f, rLeft, paint)
        canvas.drawCircle(cx - width * 0.02f, baseY - rMain * 0.85f, rMain, paint)
        canvas.drawCircle(cx + width * 0.22f, baseY - rRight * 0.5f, rRight, paint)
        canvas.drawRoundRect(
            cx - width * 0.42f,
            baseY - rLeft * 0.9f,
            cx + width * 0.44f,
            baseY + rLeft * 0.45f,
            rLeft * 0.6f,
            rLeft * 0.6f,
            paint
        )
    }

    private fun drawRain(canvas: Canvas, cx: Float, topY: Float, s: Float) {
        rainPaint.strokeWidth = s * 0.065f
        val offsets = floatArrayOf(-0.20f, 0f, 0.20f)
        for (i in offsets.indices) {
            val p = (phase * 2f + i * 0.33f) % 1f
            val x = cx + offsets[i] * s - p * s * 0.08f
            val y = topY + p * s * 0.28f
            rainPaint.alpha = ((1f - p) * 255f).toInt().coerceIn(40, 255)
            canvas.drawLine(x, y, x - s * 0.04f, y + s * 0.11f, rainPaint)
        }
        rainPaint.alpha = 255
    }

    private fun drawSnow(canvas: Canvas, cx: Float, topY: Float, s: Float) {
        val offsets = floatArrayOf(-0.20f, 0f, 0.20f)
        for (i in offsets.indices) {
            val p = (phase + i * 0.33f) % 1f
            val x = cx + offsets[i] * s + sin((p * 6.28) + i).toFloat() * s * 0.05f
            val y = topY + p * s * 0.30f
            snowPaint.alpha = ((1f - p) * 255f).toInt().coerceIn(50, 255)
            canvas.drawCircle(x, y, s * 0.045f, snowPaint)
        }
        snowPaint.alpha = 255
    }

    private fun drawLightning(canvas: Canvas, cx: Float, topY: Float, s: Float) {
        val flash = (phase * 3f) % 1f
        if (flash > 0.28f) return
        boltPath.reset()
        boltPath.moveTo(cx + s * 0.02f, topY - s * 0.05f)
        boltPath.lineTo(cx - s * 0.09f, topY + s * 0.14f)
        boltPath.lineTo(cx, topY + s * 0.14f)
        boltPath.lineTo(cx - s * 0.06f, topY + s * 0.32f)
        boltPath.lineTo(cx + s * 0.10f, topY + s * 0.09f)
        boltPath.lineTo(cx + s * 0.01f, topY + s * 0.09f)
        boltPath.close()
        canvas.drawPath(boltPath, boltPaint)
    }
}
