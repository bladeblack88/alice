package com.bladeblack88.alicehome

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

class MainActivity : Activity() {
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var status: TextView
    private lateinit var handler: Handler
    private var receiverRegistered = false
    private val voiceStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            status.text = intent?.getStringExtra("message") ?: "Состояние голосового модуля неизвестно"
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val now = Date()
            clock.text = SimpleDateFormat("HH:mm", Locale("ru", "RU")).format(now)
            date.text = SimpleDateFormat("EEEE, d MMMM", Locale("ru", "RU")).format(now)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("ru", "RU")) else it.toString() }
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handler = Handler(Looper.getMainLooper())
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()
        buildDisplay()
        handler.post(tick)
        val filter = IntentFilter("com.bladeblack88.alicehome.VOICE_STATE")
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(voiceStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(voiceStateReceiver, filter)
        }
        receiverRegistered = true

        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val missing = permissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 41) else startVoiceService()
    }

    private fun hideSystemUi() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }

    private fun startVoiceService() {
        try {
            val intent = Intent(this, VoiceService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
            status.text = "Запрашиваю запуск голосового модуля…"
        } catch (_: Exception) {
            status.text = "Голосовой модуль не запустился · проверьте разрешение микрофона"
        }
    }

    private fun buildDisplay() {
        val root = FrameLayout(this)
        root.addView(AmbientBackdrop(this), FrameLayout.LayoutParams(-1, -1))

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(34), dp(20), dp(34), dp(22))
        }
        root.addView(page, FrameLayout.LayoutParams(-1, -1))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "◉   АЛИСА ДОМ"
            textSize = 13f
            letterSpacing = 0.16f
            setTextColor(Color.rgb(226, 233, 255))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(34), 1f))
        val live = TextView(this).apply {
            text = "●  ДОМАШНИЙ ЭКРАН"
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(Color.rgb(178, 205, 218))
            background = rounded(Color.argb(42, 170, 205, 235), dp(18), Color.argb(55, 205, 225, 255))
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        header.addView(live)
        page.addView(header, LinearLayout.LayoutParams(-1, dp(42)))

        val main = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        page.addView(main, LinearLayout.LayoutParams(-1, 0, 1f))

        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(20), dp(4))
        }
        main.addView(left, LinearLayout.LayoutParams(0, -1, 1.12f))

        val greeting = TextView(this).apply {
            text = "ДОБРО ПОЖАЛОВАТЬ ДОМОЙ"
            textSize = 10f
            letterSpacing = 0.22f
            setTextColor(Color.rgb(169, 190, 225))
        }
        left.addView(greeting)
        clock = TextView(this).apply {
            text = "12:35"
            textSize = 88f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            includeFontPadding = false
            setShadowLayer(dp(22).toFloat(), 0f, dp(4).toFloat(), Color.argb(90, 0, 0, 0))
        }
        left.addView(clock, LinearLayout.LayoutParams(-1, dp(112)))
        date = TextView(this).apply {
            textSize = 17f
            setTextColor(Color.rgb(215, 222, 243))
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        left.addView(date)
        val weather = TextView(this).apply {
            text = "☼    Погода и прогноз доступны голосом"
            textSize = 12f
            setTextColor(Color.rgb(221, 229, 248))
            background = rounded(Color.argb(42, 210, 224, 255), dp(16), Color.argb(42, 220, 232, 255))
            setPadding(dp(15), dp(11), dp(15), dp(11))
        }
        val weatherParams = LinearLayout.LayoutParams(-2, -2)
        weatherParams.topMargin = dp(20)
        left.addView(weather, weatherParams)

        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), 0, dp(6))
        }
        main.addView(right, LinearLayout.LayoutParams(0, -1, 1f))

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        right.addView(row1, LinearLayout.LayoutParams(-1, 0, 1f))
        right.addView(row2, LinearLayout.LayoutParams(-1, 0, 1f))
        row1.addView(tile("⌂", "УМНЫЙ ДОМ", "Управление домом", "Подключение устройств — скоро"), tileParams())
        row1.addView(tile("♫", "МУЗЫКА", "Музыка и радио", "Подключение сервиса — скоро"), tileParams())
        row2.addView(tile("◷", "БУДИЛЬНИК", "Ваше расписание", "«Алиса, разбуди в 7:00»"), tileParams())
        row2.addView(tile("☼", "ПОГОДА", "Погода за окном", "«Алиса, какая погода?»"), tileParams())

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(8), dp(2), 0)
        }
        val orb = VoiceOrb(this)
        footer.addView(orb, LinearLayout.LayoutParams(dp(62), dp(62)))
        val voiceText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        val voiceTitle = TextView(this).apply {
            text = "Я рядом. Скажите «Алиса»"
            textSize = 14f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        status = TextView(this).apply {
            text = "Голосовой помощник готовится к запуску"
            textSize = 10f
            setTextColor(Color.rgb(166, 183, 213))
        }
        voiceText.addView(voiceTitle)
        voiceText.addView(status)
        footer.addView(voiceText, LinearLayout.LayoutParams(0, -2, 1f))
        val hint = TextView(this).apply {
            text = "SMART HOME  ·  01"
            textSize = 9f
            letterSpacing = 0.16f
            setTextColor(Color.rgb(155, 177, 208))
        }
        footer.addView(hint)
        page.addView(footer, LinearLayout.LayoutParams(-1, dp(64)))

        setContentView(root)
    }

    private fun tile(icon: String, title: String, subtitle: String, detail: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(15), dp(18), dp(14))
            val shape = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.argb(118, 48, 69, 111), Color.argb(70, 18, 29, 57))
            )
            shape.cornerRadius = dp(22).toFloat()
            shape.setStroke(dp(1), Color.argb(52, 220, 232, 255))
            background = shape
            elevation = dp(3).toFloat()
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val symbol = TextView(this).apply {
            text = icon
            textSize = 27f
            setTextColor(Color.rgb(185, 218, 255))
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        val symbolBg = GradientDrawable().apply {
            setColor(Color.argb(40, 145, 190, 255))
            cornerRadius = dp(14).toFloat()
        }
        symbol.background = symbolBg
        top.addView(symbol, LinearLayout.LayoutParams(dp(48), dp(44)))
        val heading = TextView(this).apply {
            text = title
            textSize = 10f
            letterSpacing = 0.13f
            setTextColor(Color.rgb(190, 208, 239))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val headingParams = LinearLayout.LayoutParams(0, -2, 1f)
        headingParams.leftMargin = dp(12)
        top.addView(heading, headingParams)
        card.addView(top, LinearLayout.LayoutParams(-1, dp(48)))

        val value = TextView(this).apply {
            text = subtitle
            textSize = 17f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
        }
        val vp = LinearLayout.LayoutParams(-1, -2)
        vp.topMargin = dp(12)
        card.addView(value, vp)
        val foot = TextView(this).apply {
            text = detail
            textSize = 11f
            setTextColor(Color.rgb(172, 192, 225))
            maxLines = 1
        }
        val fp = LinearLayout.LayoutParams(-1, -2)
        fp.topMargin = dp(5)
        card.addView(foot, fp)
        return card
    }

    private fun tileParams() = LinearLayout.LayoutParams(0, -1, 1f).apply {
        setMargins(dp(6), dp(6), dp(6), dp(6))
    }

    private fun rounded(fill: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = radius.toFloat()
        setStroke(dp(1), stroke)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == 41 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startVoiceService()
        } else {
            status.text = "Разрешите доступ к микрофону в настройках"
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        if (receiverRegistered) {
            try { unregisterReceiver(voiceStateReceiver) } catch (_: Exception) {}
            receiverRegistered = false
        }
        super.onDestroy()
    }
}

private class AmbientBackdrop(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(Color.rgb(9, 20, 48), Color.rgb(38, 48, 91), Color.rgb(113, 83, 119), Color.rgb(16, 25, 45)),
            floatArrayOf(0f, .42f, .72f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        paint.color = Color.argb(22, 185, 210, 255)
        canvas.drawCircle(w * .77f, h * .12f, h * .38f, paint)
        paint.color = Color.argb(18, 245, 194, 179)
        canvas.drawCircle(w * .83f, h * .16f, h * .24f, paint)

        val back = Path().apply {
            moveTo(0f, h * .76f)
            lineTo(w * .14f, h * .49f); lineTo(w * .28f, h * .69f)
            lineTo(w * .45f, h * .43f); lineTo(w * .62f, h * .68f)
            lineTo(w * .79f, h * .46f); lineTo(w, h * .7f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        paint.color = Color.argb(100, 19, 29, 58)
        canvas.drawPath(back, paint)

        val front = Path().apply {
            moveTo(0f, h * .86f)
            lineTo(w * .18f, h * .68f); lineTo(w * .34f, h * .82f)
            lineTo(w * .52f, h * .65f); lineTo(w * .72f, h * .84f)
            lineTo(w * .9f, h * .66f); lineTo(w, h * .78f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        paint.color = Color.argb(160, 7, 14, 30)
        canvas.drawPath(front, paint)

        paint.color = Color.argb(100, 220, 231, 255)
        val seed = java.util.Random(23)
        repeat(55) {
            canvas.drawCircle(seed.nextFloat() * w, seed.nextFloat() * h * .38f, seed.nextFloat() * 1.1f + .3f, paint)
        }
    }
}

private class VoiceOrb(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handler = Handler(Looper.getMainLooper())
    private val pulse = object : Runnable {
        override fun run() {
            invalidate()
            handler.postDelayed(this, 48)
        }
    }

    init {
        handler.post(pulse)
    }

    override fun onDraw(canvas: Canvas) {
        val t = android.os.SystemClock.uptimeMillis() / 1000.0
        val cx = width / 2f
        val cy = height / 2f
        val base = (width.coerceAtMost(height) / 2f) * .68f
        val wave = (sin(t * 2.0) + 1.0) * .5
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.4f
        paint.color = Color.argb((35 + wave * 35).toInt(), 117, 207, 255)
        canvas.drawCircle(cx, cy, base + 5f + wave.toFloat() * 5f, paint)
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, base,
            intArrayOf(Color.rgb(190, 229, 255), Color.rgb(83, 145, 231), Color.rgb(54, 72, 163), Color.TRANSPARENT),
            floatArrayOf(0f, .35f, .72f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, base, paint)
        paint.shader = null
        paint.color = Color.argb(210, 255, 255, 255)
        canvas.drawCircle(cx - base * .22f, cy - base * .28f, base * .09f, paint)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(pulse)
        super.onDetachedFromWindow()
    }
}
