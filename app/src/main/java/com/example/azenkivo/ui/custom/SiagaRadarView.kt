package com.example.azenkivo.ui.custom

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.example.azenkivo.R
import kotlin.math.pow

// Indikator muat radar sinyal darurat khusus Splash AZENKIVO
class SiagaRadarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val accentColor = ContextCompat.getColor(context, R.color.logo_aksen)

    private val guideRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.25f * density
        color = Color.argb(56, 255, 255, 255)
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.argb(120, 255, 255, 255)
    }

    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.75f * density
        color = Color.WHITE
    }

    private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = accentColor
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val sweepMatrix = Matrix()
    private var animator: ValueAnimator? = null
    private var progress = 0f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimation()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    private fun startAnimation() {
        animator?.cancel()
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (scale == 0f) {
            progress = 0.25f
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1800L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desired = (64 * density).toInt()
        setMeasuredDimension(
            resolveSize(desired, widthMeasureSpec),
            resolveSize(desired, heightMeasureSpec)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val cx = w / 2f
        val cy = h / 2f
        sweepPaint.shader = SweepGradient(
            cx,
            cy,
            intArrayOf(
                Color.argb(0, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Color.argb(24, 255, 255, 255),
                Color.argb(115, 232, 160, 167)
            ),
            floatArrayOf(0f, 0.62f, 0.85f, 1f)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val maxR = minOf(cx, cy) - 3f * density
        if (maxR <= 0f) return

        // Cincin panduan radar & 4 garis arah mata angin
        canvas.drawCircle(cx, cy, maxR, guideRingPaint)
        canvas.drawCircle(cx, cy, maxR * 0.56f, guideRingPaint)
        val tickLen = 4.5f * density
        canvas.drawLine(cx, cy - maxR, cx, cy - maxR + tickLen, tickPaint)
        canvas.drawLine(cx, cy + maxR, cx, cy + maxR - tickLen, tickPaint)
        canvas.drawLine(cx - maxR, cy, cx - maxR + tickLen, cy, tickPaint)
        canvas.drawLine(cx + maxR, cy, cx + maxR - tickLen, cy, tickPaint)

        // Sapuan radar berputar
        sweepMatrix.setRotate(progress * 360f - 90f, cx, cy)
        sweepPaint.shader?.setLocalMatrix(sweepMatrix)
        canvas.drawCircle(cx, cy, maxR, sweepPaint)

        // Dua gelombang sinyal SOS yang menyebar bergantian
        for (i in 0..1) {
            val phase = (progress + i * 0.5f) % 1f
            val eased = 1f - (1f - phase).pow(2.2f)
            val r = maxR * (0.22f + 0.78f * eased)
            wavePaint.alpha = ((1f - phase) * 185f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, r, wavePaint)
        }

        // Titik pusat beacon SOS (aksen merah lembut + inti putih)
        val pulse = 1f + 0.14f * kotlin.math.sin(progress * 2.0 * Math.PI).toFloat()
        haloPaint.alpha = 180
        canvas.drawCircle(cx, cy, 6.5f * density * pulse, haloPaint)
        canvas.drawCircle(cx, cy, 3.5f * density, corePaint)
    }
}
