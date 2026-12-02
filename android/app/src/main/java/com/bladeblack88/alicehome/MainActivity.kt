package com.bladeblack88.alicehome

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var clock: TextView
    private lateinit var status: TextView
    private lateinit var dialog: TextView
    private var tts: TextToSpeech? = null
    private var speech: SpeechRecognizer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 13, 30)
        window.navigationBarColor = Color.rgb(9, 13, 30)
        tts = TextToSpeech(this, this)
        buildScreen()
        updateClock()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41)
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.rgb(9, 13, 30))
        }
        clock = TextView(this).apply {
            textSize = 48f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val heading = TextView(this).apply {
            text = "ДОМАШНИЙ ЭКРАН"
            textSize = 14f
            setTextColor(Color.rgb(130, 160, 255))
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "Я рядом. Нажми кнопку, чтобы поговорить"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 20)
        }
        val mic = Button(this).apply {
            text = "А"
            textSize = 38f
            setOnClickListener { startListening() }
        }
        dialog = TextView(this).apply {
            text = "Здесь появятся распознанные фразы и ответы"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(12, 32, 12, 32)
        }
        root.addView(heading)
        root.addView(clock)
        root.addView(status)
        root.addView(mic)
        root.addView(dialog)
        setContentView(root)
    }

    private fun updateClock() {
        clock.text = SimpleDateFormat("HH:mm\nd MMMM, EEEE", Locale("ru")).format(Date())
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Распознавание речи недоступно на этом устройстве"
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41)
            return
        }
        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { status.text = "Слушаю…" }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { status.text = "Обрабатываю…" }
                override fun onError(error: Int) { status.text = "Не удалось распознать речь. Попробуй ещё раз." }
                override fun onResults(results: Bundle?) {
                    val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    answer(phrase)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите, что нужно")
            }
            recognizer.startListening(intent)
        }
    }

    private fun answer(phrase: String) {
        val q = phrase.lowercase(Locale("ru")).trim()
        val now = Date()
        val reply = when {
            q.contains("время") || q.contains("который час") ->
                "Сейчас " + SimpleDateFormat("HH:mm", Locale("ru")).format(now)
            q.contains("дата") || q.contains("число") || q.contains("какой сегодня день") ->
                "Сегодня " + SimpleDateFormat("d MMMM, EEEE", Locale("ru")).format(now)
            q.contains("привет") || q.contains("здравствуй") -> "Привет! Я здесь. Чем помочь?"
            q.contains("помощь") || q.contains("что ты умеешь") ->
                "Пока я умею сообщать время и дату. Остальные функции добавим позже."
            else -> "Я услышала: $phrase. Пока я умею отвечать на вопросы о времени и дате."
        }
        dialog.text = "Ты: $phrase\n\nАлиса: $reply"
        status.text = "Готова помочь"
        tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "alice-reply")
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts?.language = Locale("ru", "RU")
    }

    override fun onDestroy() {
        speech?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
