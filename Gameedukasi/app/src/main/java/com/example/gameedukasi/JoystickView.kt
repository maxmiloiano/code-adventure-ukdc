package com.example.gameedukasi

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class JoystickView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var outerRadius = 0f
    private var innerRadius = 0f
    private var centerX = 0f
    private var centerY = 0f
    private var joystickX = 0f
    private var joystickY = 0f

    private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80000000")
        style = Paint.Style.FILL
    }
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC2196F3")
        style = Paint.Style.FILL
    }

    var onMoveListener: ((xPercent: Float, yPercent: Float) -> Unit)? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        outerRadius = min(w, h) / 2f
        innerRadius = outerRadius / 2.5f
        joystickX = centerX
        joystickY = centerY
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawCircle(centerX, centerY, outerRadius, outerPaint)
        canvas.drawCircle(joystickX, joystickY, innerRadius, innerPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val displacementX = event.x - centerX
                val displacementY = event.y - centerY
                val distance = sqrt(displacementX * displacementX + displacementY * displacementY)

                if (distance < outerRadius) {
                    joystickX = event.x
                    joystickY = event.y
                } else {
                    val ratio = outerRadius / distance
                    joystickX = centerX + displacementX * ratio
                    joystickY = centerY + displacementY * ratio
                }
                invalidate()

                val xPercent = (joystickX - centerX) / outerRadius
                val yPercent = (joystickY - centerY) / outerRadius
                onMoveListener?.invoke(xPercent, yPercent)
            }
            MotionEvent.ACTION_UP -> {
                joystickX = centerX
                joystickY = centerY
                invalidate()
                onMoveListener?.invoke(0f, 0f)
            }
        }
        return true
    }
}