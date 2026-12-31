package com.brighton.dlsbooster

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.min

class PulseView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var tone = Color.parseColor("#33C3FF")
    private var progress = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1600
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            progress = it.animatedValue as Float
            invalidate()
        }
    }

    fun setQuality(quality: String) {
        tone = Color.parseColor(
            when (quality) {
                "Excellent", "Good" -> "#39FF88"
                "Unstable" -> "#FFC400"
                "Poor", "No internet" -> "#FF3D57"
                else -> "#33C3FF"
            }
        )
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val max = min(x, y)
        val line = max * 0.05f

        paint.color = tone
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = line
        for (i in 0..1) {
            val p = (progress + i * 0.5f) % 1f
            paint.alpha = ((1 - p) * 180).toInt()
            canvas.drawCircle(x, y, max * (0.5f + 0.45f * p), paint)
        }

        paint.alpha = 255
        paint.style = Paint.Style.FILL
        canvas.drawCircle(x, y, max * 0.5f, paint)

        // WiFi symbol
        paint.color = Color.parseColor("#05070D")
        val base = y + max * 0.2f
        canvas.drawCircle(x, base, line * 1.3f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = line * 1.4f
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 1..3) {
            val r = max * 0.13f * i
            canvas.drawArc(x - r, base - r, x + r, base + r, 225f, 90f, false, paint)
        }
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) animator.start() else animator.cancel()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }
}
