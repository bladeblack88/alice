package com.bladeblack88.alicehome

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var status: TextView
    private lateinit var reply: TextView
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private var waitingCommand = false

    private val tick = object : Runnable {
        override fun run() {
            val now = Date()
            clock.text = SimpleDateFormat("HH:mm", Locale("ru", "RU")).format(now)
            date.text = SimpleDateFormat("EEEE, d MMMM", Locale("ru", "RU")).format(now)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        tts = TextToSpeech(this, this)
        makeDisplay()
        handler.post(tick)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun makeDisplay() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }
        val screen = FrameLayout(this).apply { addView(Scenery(this@MainActivity), FrameLayout.LayoutParams(-1,-1)) }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(24), dp(18), dp(12))
        }
        val brand = label("АЛИСА ДОМ", 12f, Color.LTGRAY).apply { letterSpacing = .2f }
        clock = label("12:35", 72f, Color.WHITE).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setShadowLayer(16f, 0f, 2f, Color.BLACK)
        }
        date = label("", 16f, Color.WHITE).apply { setShadowLayer(8f,0f,1f,Color.BLACK) }
        val cards = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        cards.addView(card("ПОГОДА", "—°", "Нет данных"), cardParams())
        cards.addView(card("БУДИЛЬНИК", "08:00", "Не задан"), cardParams())
        cards.addView(card("СОБЫТИЯ", "Нет", "Напоминаний"), cardParams())
        status = label("Скажите «Алиса»", 13f, Color.WHITE)
        content.addView(brand, LinearLayout.LayoutParams(-1, dp(30)))
        content.addView(clock, LinearLayout.LayoutParams(-1, dp(100)))
        content.addView(date, LinearLayout.LayoutParams(-1, dp(30)))
        content.addView(View(this), LinearLayout.LayoutParams(1,0,1f))
        content.addView(cards, LinearLayout.LayoutParams(-1, dp(76)))
        content.addView(status, LinearLayout.LayoutParams(-1, dp(38)))
        screen.addView(content, FrameLayout.LayoutParams(-1,-1))
        root.addView(screen, LinearLayout.LayoutParams(-1,0, .73f))
        val grille = SpeakerPanel(this)
        root.addView(grille, LinearLayout.LayoutParams(-1,0, .27f))
        reply = label("xiaomi  •  Скажите «Алиса»", 12f, Color.GRAY)
        grille.addView(reply, FrameLayout.LayoutParams(-1,-1))
        setContentView(root)
    }

    private fun label(s: String, size: Float, color: Int) = TextView(this).apply {
        text=s; textSize=size; setTextColor(color); gravity=Gravity.CENTER
    }

    private fun card(title: String, value: String, sub: String) = LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(dp(5),dp(6),dp(5),dp(6))
        background=android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.argb(150,25,20,40)); cornerRadius=dp(8).toFloat()
            setStroke(dp(1),Color.argb(55,255,255,255))
        }
        addView(label(title,8f,Color.LTGRAY))
        addView(label(value,17f,Color.WHITE))
        addView(label(sub,8f,Color.LTGRAY))
    }

    private fun cardParams()=LinearLayout.LayoutParams(0,-1,1f).apply { setMargins(dp(3),0,dp(3),0) }

    override fun onResume() {
        super.onResume()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) startWakeListening()
    }

    private fun startWakeListening() {
        if (active || isFinishing || !SpeechRecognizer.isRecognitionAvailable(this)) return
        active=true
        listenAgain(250)
    }

    private fun listenAgain(delay: Long=650) {
        if (!active) return
        handler.postDelayed({
            if (!active) return@postDelayed
            try {
                recognizer?.destroy()
                recognizer=SpeechRecognizer.createSpeechRecognizer(this)
                recognizer?.setRecognitionListener(object: RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { status.text=if(waitingCommand) "Слушаю команду…" else "Скажите «Алиса»" }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { status.text="Обрабатываю…" }
                    override fun onError(error: Int) { listenAgain() }
                    override fun onResults(results: Bundle?) {
                        val phrase=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        val lower=phrase.lowercase(Locale("ru","RU"))
                        if (!waitingCommand && lower.contains("алиса")) {
                            waitingCommand=true
                            val command=lower.substringAfter("алиса").trim(' ',',','.','!','?')
                            if(command.isNotBlank()) answer(command) else {
                                status.text="Да, я слушаю"
                                tts?.speak("Я слушаю",TextToSpeech.QUEUE_FLUSH,null,"wake")
                                listenAgain(900)
                            }
                        } else if(waitingCommand) answer(phrase) else listenAgain()
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)
                }
                recognizer?.startListening(intent)
            } catch (_: Exception) { listenAgain() }
        },delay)
    }

    private fun answer(phrase: String) {
        val q=phrase.lowercase(Locale("ru","RU"))
        val now=Date()
        val text=when {
            q.contains("время") || q.contains("час") -> "Сейчас "+SimpleDateFormat("HH:mm",Locale("ru","RU")).format(now)
            q.contains("дата") || q.contains("число") -> "Сегодня "+SimpleDateFormat("d MMMM, EEEE",Locale("ru","RU")).format(now)
            q.contains("привет") -> "Привет! Я здесь."
            q.contains("помощь") || q.contains("умеешь") -> "Пока могу сообщить время и дату. Остальные функции нужно подключить."
            else -> "Я услышала: $phrase. Пока я умею отвечать о времени и дате."
        }
        reply.text=text
        status.text="Алиса"
        waitingCommand=false
        tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"alice")
        listenAgain(1800)
    }

    override fun onRequestPermissionsResult(code:Int, permissions:Array<out String>, results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==41 && results.firstOrNull()==PackageManager.PERMISSION_GRANTED) startWakeListening()
        else status.text="Разреши доступ к микрофону"
    }
    override fun onInit(code:Int) { if(code==TextToSpeech.SUCCESS) tts?.language=Locale("ru","RU") }
    override fun onPause() { active=false; recognizer?.cancel(); super.onPause() }
    override fun onDestroy() {
        active=false; handler.removeCallbacksAndMessages(null); recognizer?.destroy()
        tts?.stop(); tts?.shutdown(); super.onDestroy()
    }
}

private class Scenery(context: android.content.Context): View(context) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas) {
        val w=width.toFloat(); val h=height.toFloat()
        p.shader=LinearGradient(0f,0f,0f,h,intArrayOf(Color.rgb(13,28,66),Color.rgb(100,65,112),Color.rgb(220,120,130),Color.rgb(12,15,24)),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,p); p.shader=null
        val r=java.util.Random(23); p.color=Color.argb(210,255,255,255)
        repeat(90) { c.drawCircle(r.nextFloat()*w,r.nextFloat()*h*.56f,r.nextFloat()*1.3f+.3f,p) }
        val back=Path().apply { moveTo(0f,h*.63f); lineTo(w*.13f,h*.39f); lineTo(w*.27f,h*.59f); lineTo(w*.45f,h*.42f); lineTo(w*.63f,h*.62f); lineTo(w*.82f,h*.4f); lineTo(w,h*.61f); lineTo(w,h); lineTo(0f,h); close() }
        p.color=Color.rgb(34,35,48); c.drawPath(back,p)
        val front=Path().apply { moveTo(0f,h*.73f); lineTo(w*.18f,h*.57f); lineTo(w*.32f,h*.72f); lineTo(w*.52f,h*.56f); lineTo(w*.72f,h*.74f); lineTo(w*.9f,h*.57f); lineTo(w,h*.69f); lineTo(w,h); lineTo(0f,h); close() }
        p.color=Color.rgb(9,12,19); c.drawPath(front,p)
    }
}

private class SpeakerPanel(context: android.content.Context): FrameLayout(context) {
    private val mesh=object: View(context) {
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas) {
            p.shader=LinearGradient(0f,0f,0f,height.toFloat(),Color.rgb(39,39,41),Color.rgb(13,13,15),Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,width.toFloat(),height.toFloat(),p); p.shader=null
            p.color=Color.argb(38,220,220,220)
            val step=5*resources.displayMetrics.density
            var y=0f
            while(y<height) { var x=0f; while(x<width) { c.drawCircle(x,y,.65f,p); x+=step }; y+=step }
        }
    }
    init { addView(mesh,LayoutParams(-1,-1)) }
}
