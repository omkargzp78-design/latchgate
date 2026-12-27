package com.omkar.latchgate

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView

/** A non-focusable window sized to the timer only. Never takes keyboard focus. */
class SessionPill(private val context: Context) {
    private val window = context.getSystemService(WindowManager::class.java)
    private fun dp(n: Int) = (n * context.resources.displayMetrics.density).toInt()
    private var chip: TextView? = null
    private var hidden = false
    private var warned = false
    private var expanded = false
    private var last = Long.MAX_VALUE
    private var left = 0L
    private var title = ""
    private var accentColor = 0xFF22C55E.toInt()
    private val params = WindowManager.LayoutParams(
        -2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_SECURE, PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        x = dp(16)
        y = dp(80)
    }

    fun clear() {
        remove()
        hidden = false
        warned = false
        last = Long.MAX_VALUE
    }

    private fun remove() {
        chip?.let { runCatching { window.removeViewImmediate(it) } }
        chip = null
        expanded = false
    }

    fun tick(name: String, seconds: Long, prefs: Preferences, accentArgb: Int = 0xFF22C55E.toInt()) {
        accentColor = accentArgb
        if (!warned && prefs.on("buzz") && seconds in 1..30 && last in 31..120000) {
            warned = true
            @Suppress("DEPRECATION")
            runCatching {
                context.getSystemService(Vibrator::class.java)
                    .vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        last = seconds
        if (!prefs.on("pill") || hidden) { remove(); return }
        left = seconds
        title = name
        if (chip == null) {
            val v = TextView(context).apply {
                setPadding(dp(14), dp(9), dp(14), dp(9))
                minHeight = dp(42)
                gravity = Gravity.CENTER
                typeface = Typeface.MONOSPACE
                textSize = 14f
                maxWidth = context.resources.displayMetrics.widthPixels - dp(32)
                setOnClickListener {
                    if (expanded) { hidden = true; remove() }
                    else { expanded = true; render() }
                }
                setOnLongClickListener { hidden = true; remove(); true }
            }
            var dx = 0f
            var dy = 0f
            var startX = 0
            var startY = 0
            var drag = false
            val threshold = ViewConfiguration.get(context).scaledTouchSlop
            v.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        dx = event.rawX; dy = event.rawY; startX = params.x; startY = params.y; drag = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val x = event.rawX - dx
                        val y = event.rawY - dy
                        if (kotlin.math.abs(x) > threshold || kotlin.math.abs(y) > threshold) drag = true
                        if (drag) {
                            val screen = context.resources.displayMetrics
                            params.x = (startX + x.toInt()).coerceIn(0, (screen.widthPixels - v.width).coerceAtLeast(0))
                            params.y = (startY + y.toInt()).coerceIn(0, (screen.heightPixels - v.height - dp(48)).coerceAtLeast(0))
                            runCatching { window.updateViewLayout(v, params) }
                        }
                    }
                    MotionEvent.ACTION_UP -> if (!drag) v.performClick()
                }
                true
            }
            runCatching { window.addView(v, params); chip = v }.onFailure { hidden = true }
        }
        render()
    }

    private fun render() {
        val tint = when {
            left <= 30 -> Color.parseColor("#EF4444")
            left <= 90 -> Color.parseColor("#F59E0B")
            else -> accentColor
        }
        chip?.apply {
            text = (if (expanded) "$title\n" else "● ") + "%02d:%02d".format(left / 60, left % 60) +
                if (expanded) "\nTap to hide" else ""
            setTextColor(tint)
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.BLACK)
                setStroke(dp(1), tint)
            }
        }
    }
}
