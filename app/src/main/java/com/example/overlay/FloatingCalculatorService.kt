package com.example.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.AngleMode
import com.example.domain.EvalResult
import com.example.domain.ScientificCalculatorEngine
import kotlin.math.abs

class FloatingCalculatorService : Service() {

    private lateinit var windowManager: WindowManager
    private var rootView: View? = null
    private var expandedCard: LinearLayout? = null
    private var bubbleView: TextView? = null
    private var displayView: TextView? = null
    private var previewView: TextView? = null
    private var isCollapsed = false

    private var expression = ""
    private var lastAnswer = 0.0
    private var justEvaluated = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundSafely()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (!canDrawOverlay()) {
            stopSelf()
            return
        }
        createOverlayUi()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (rootView == null && canDrawOverlay()) {
            createOverlayUi()
        }
        return START_NOT_STICKY
    }

    private fun canDrawOverlay(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
    }

    private fun startForegroundSafely() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating Mini Calculator",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the HisabCalc floating mini calculator active over other apps."
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingCalculatorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("HisabCalc Mini Calculator")
            .setContentText("Floating over apps • Tap Stop to close")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Close Mini Calc", stopIntent)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Fallback in case FGS restrictions reject start
        }
    }

    private fun createOverlayUi() {
        val density = resources.displayMetrics.density
        val dp = { v: Int -> (v * density).toInt() }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(24)
            y = dp(140)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Minimized floating bubble
        val bubble = TextView(this).apply {
            text = "Calc"
            textSize = 13f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#083C30"))
                setStroke(dp(2), Color.parseColor("#E6B84C"))
            }
            elevation = dp(8).toFloat()
        }
        bubbleView = bubble

        // Expanded calculator card
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F7FAF8"))
                setStroke(dp(2), Color.parseColor("#083C30"))
            }
            elevation = dp(10).toFloat()
        }
        expandedCard = card

        // Drag handle + Minimize / Close header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(2), dp(6))
        }
        val dragTitle = TextView(this).apply {
            text = "⋮⋮ Mini Calc"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#083C30"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minBtn = TextView(this).apply {
            text = "—"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#083C30"))
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                isCollapsed = true
                expandedCard?.visibility = View.GONE
                bubbleView?.visibility = View.VISIBLE
            }
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#C7383E"))
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener { stopSelf() }
        }
        header.addView(dragTitle)
        header.addView(minBtn)
        header.addView(closeBtn)
        card.addView(header)

        // Display area
        val displayBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#E8F0EC"))
            }
        }
        val displayTxt = TextView(this).apply {
            text = "0"
            textSize = 22f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#13201B"))
            gravity = Gravity.END
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
            layoutParams = LinearLayout.LayoutParams(dp(224), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val previewTxt = TextView(this).apply {
            text = ""
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#0E8A56"))
            gravity = Gravity.END
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(dp(224), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        displayView = displayTxt
        previewView = previewTxt
        displayBox.addView(displayTxt)
        displayBox.addView(previewTxt)
        card.addView(displayBox)

        // Keypad grid (5 rows x 4 cols)
        val grid = GridLayout(this).apply {
            columnCount = 4
            rowCount = 5
            setPadding(0, dp(8), 0, 0)
        }

        val keys = listOf(
            "AC", "⌫", "%", "÷",
            "7", "8", "9", "×",
            "4", "5", "6", "−",
            "1", "2", "3", "+",
            "0", ".", "00", "="
        )

        keys.forEach { key ->
            val btn = Button(this).apply {
                text = key
                textSize = 15f
                isAllCaps = false
                setPadding(0, 0, 0, 0)
                val bgColor = when (key) {
                    "=" -> Color.parseColor("#083C30")
                    "AC" -> Color.parseColor("#FADBD8")
                    "÷", "×", "−", "+" -> Color.parseColor("#D4ECE3")
                    else -> Color.WHITE
                }
                val fgColor = when (key) {
                    "=" -> Color.WHITE
                    "AC" -> Color.parseColor("#A93226")
                    "÷", "×", "−", "+" -> Color.parseColor("#083C30")
                    else -> Color.parseColor("#18211E")
                }
                setTextColor(fgColor)
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(bgColor)
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(54)
                    height = dp(42)
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                setOnClickListener { handleKey(key) }
            }
            grid.addView(btn)
        }

        card.addView(grid)
        container.addView(bubble)
        container.addView(card)

        attachDragListener(header, params, container, expandOnTap = false)
        attachDragListener(bubble, params, container, expandOnTap = true)

        rootView = container
        windowManager.addView(container, params)
    }

    private fun attachDragListener(
        target: View,
        params: WindowManager.LayoutParams,
        container: View,
        expandOnTap: Boolean
    ) {
        var initX = 0
        var initY = 0
        var downX = 0f
        var downY = 0f
        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    downX = event.rawX
                    downY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - downX).toInt()
                    params.y = initY + (event.rawY - downY).toInt()
                    try {
                        windowManager.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - downX) > 12f || abs(event.rawY - downY) > 12f
                    if (!moved && expandOnTap) {
                        isCollapsed = false
                        bubbleView?.visibility = View.GONE
                        expandedCard?.visibility = View.VISIBLE
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun handleKey(key: String) {
        when (key) {
            "AC" -> {
                expression = ""
                justEvaluated = false
                refreshDisplay()
            }
            "⌫" -> {
                if (expression.isNotEmpty()) {
                    expression = expression.dropLast(1)
                }
                justEvaluated = false
                refreshDisplay()
            }
            "=" -> {
                val expr = expression.trim()
                if (expr.isEmpty()) return
                when (val res = ScientificCalculatorEngine.evaluate(expr, AngleMode.DEG, lastAnswer)) {
                    is EvalResult.Success -> {
                        expression = res.formatted
                        lastAnswer = res.value
                        justEvaluated = true
                        displayView?.text = expression
                        previewView?.text = ""
                    }
                    is EvalResult.Error -> {
                        previewView?.text = res.message
                    }
                }
            }
            else -> {
                val isOp = key in setOf("+", "−", "×", "÷", "%")
                expression = if (justEvaluated) {
                    if (isOp) expression + key else key
                } else {
                    expression + key
                }
                justEvaluated = false
                refreshDisplay()
            }
        }
    }

    private fun refreshDisplay() {
        displayView?.text = expression.ifEmpty { "0" }
        val expr = expression.trim()
        if (expr.isEmpty()) {
            previewView?.text = ""
            return
        }
        val res = ScientificCalculatorEngine.evaluate(expr, AngleMode.DEG, lastAnswer)
        previewView?.text = when (res) {
            is EvalResult.Success -> if (res.formatted == expr) "" else "= ${res.formatted}"
            is EvalResult.Error -> ""
        }
    }

    override fun onDestroy() {
        rootView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootView = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.overlay.STOP_FLOATING_CALC"
        private const val CHANNEL_ID = "floating_mini_calc_channel"
        private const val NOTIFICATION_ID = 7071
    }
}
