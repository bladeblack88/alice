package com.bladeblack88.alicehome

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.*
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.TextToSpeech
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener as VoskRecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

class VoiceService : Service(), TextToSpeech.OnInitListener {
    private val handler = Handler(Looper.getMainLooper())
    private var voskModel: Model? = null
    private var speechService: SpeechService? = null
    private var modelLoading = false
    private var tts: TextToSpeech? = null
    private var running = false
    private var awaitingCommand = false
    private var lastSpeech = 0L
    private var cpuLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        try {
            createChannel()
            val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
            val notification = builder
                .setContentTitle("Алиса Дом")
                .setContentText("Ожидаю фразу «Алиса»")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSound(null)
                .setDefaults(0)
                .build()
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                updateNotification("Нет разрешения на микрофон. Откройте настройки приложения")
                publishState("Нет доступа к микрофону")
                stopSelf()
                return
            }
            if (Build.VERSION.SDK_INT >= 30) {
                startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            publishState("Запускаю голосовой модуль…")
            tts = TextToSpeech(this, this)
            cpuLock = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AliceHome:Voice").apply { setReferenceCounted(false); acquire() }
            running = true
            startVoskModel()
        } catch (e: Exception) {
            android.util.Log.e("AliceHome", "VoiceService startup failed", e)
            publishState("Ошибка запуска: " + e.javaClass.simpleName + ": " + (e.message ?: "нет подробностей"))
            running = false
            try { stopForeground(true) } catch (_: Exception) {}
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        running = true
        if (voskModel == null && !modelLoading) startVoskModel()
        return START_STICKY
    }

    private fun publishState(message: String) {
        val intent = Intent("com.bladeblack88.alicehome.VOICE_STATE").setPackage(packageName)
        intent.putExtra("message", message)
        sendBroadcast(intent)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "Голосовая активация", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); enableVibration(false); setShowBadge(false) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun startVoskModel() {
        if (modelLoading || voskModel != null || !running) return
        modelLoading = true
        publishState("Загружаю русскую офлайн-модель…")
        updateNotification("Загружаю офлайн-распознавание…")
        StorageService.unpack(this, "model-ru", "alice-vosk",
            { model ->
                voskModel = model
                modelLoading = false
                publishState("Модель загружена · включаю микрофон…")
                startContinuousRecognition()
                updateNotification("Слушаю фразу «Алиса»")
            },
            { error ->
                modelLoading = false
                val detail = error.message ?: error.javaClass.simpleName
                updateNotification("Ошибка загрузки модели: " + detail)
                publishState("Не удалось загрузить русскую модель: " + detail)
                android.util.Log.e("AliceHome", "Vosk model load failed", error)
            })
    }

    private fun startContinuousRecognition() {
        if (!running) return
        val model = voskModel ?: return
        try {
            speechService?.stop()
            speechService?.shutdown()
            val recognizer = Recognizer(model, 16000.0f)
            speechService = SpeechService(recognizer, 16000.0f).also { service ->
                service.startListening(object : VoskRecognitionListener {
                    override fun onResult(hypothesis: String?) {
                        processVoskText(hypothesis)
                    }
                    override fun onFinalResult(hypothesis: String?) {
                        processVoskText(hypothesis)
                    }
                    override fun onPartialResult(hypothesis: String?) {}
                    override fun onError(exception: Exception?) {
                        android.util.Log.e("AliceHome", "Vosk recognition error", exception)
                        val detail = exception?.message ?: exception?.javaClass?.simpleName ?: "неизвестная ошибка"
                        publishState("Ошибка микрофона: " + detail)
                        updateNotification("Ошибка микрофона: " + detail)
                        handler.postDelayed({ if (running) startContinuousRecognition() }, 2500)
                    }
                    override fun onTimeout() {
                        handler.post { if (running) startContinuousRecognition() }
                    }
                })
            }
            publishState("Слушаю · скажите «Алиса»")
        } catch (e: Exception) {
            android.util.Log.e("AliceHome", "Cannot start Vosk microphone", e)
            val detail = e.message ?: e.javaClass.simpleName
            publishState("Не удалось включить микрофон: " + detail)
            updateNotification("Не удалось включить микрофон: " + detail)
            handler.postDelayed({ if (running) startContinuousRecognition() }, 3000)
        }
    }

    private fun processVoskText(hypothesis: String?) {
        if (hypothesis.isNullOrBlank()) return
        try {
            val text = JSONObject(hypothesis).optString("text").trim()
            if (text.isNotBlank()) handler.post { if (running) handlePhrase(text) }
        } catch (_: Exception) { }
    }

    private fun updateNotification(message: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        manager.notify(NOTIFICATION_ID, builder.setContentTitle("Алиса Дом")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true).setOnlyAlertOnce(true).setSound(null).setDefaults(0).build())
    }

    private fun handlePhrase(raw: String) {
        val phrase = raw.lowercase(Locale("ru", "RU")).trim()
        if (!awaitingCommand) {
            if (phrase.contains("алиса")) {
                awaitingCommand = true
                val command = phrase.substringAfter("алиса").trim(' ', ',', '.', '!', '?')
                if (command.isNotBlank()) execute(command) else {
                    say("Да, я слушаю")
                }
            }
        } else execute(phrase)
    }

    private fun execute(command: String) {
        awaitingCommand = false
        lastSpeech = System.currentTimeMillis()
        val now = Date()
        when {
            command.contains("время") || command.contains("который час") ->
                respond("Сейчас " + SimpleDateFormat("HH:mm", Locale("ru", "RU")).format(now))
            command.contains("дата") || command.contains("число") || command.contains("день недели") ->
                respond("Сегодня " + SimpleDateFormat("d MMMM, EEEE", Locale("ru", "RU")).format(now))
            command.contains("поставь будильник") || command.contains("разбуди") || command.contains("будильник на") ->
                setAlarm(command)
            command.contains("погода") || command.contains("температура") ->
                getWeather()
            command.contains("привет") -> respond("Привет! Я здесь.")
            command.contains("помощь") || command.contains("умеешь") ->
                respond("Я могу сообщить время, дату, погоду и поставить будильник. Музыку и умный дом нужно подключить отдельно.")
            else -> respond("Я услышала. Пока я умею сообщать время, дату, погоду и ставить будильник.")
        }
    }

    private fun setAlarm(command: String) {
        val match = Regex("(\\d{1,2})[:.](\\d{2})").find(command)
            ?: Regex("(?:на|в)\\s+(\\d{1,2})").find(command)
        if (match == null) { respond("Назови время, например: поставь будильник на 7:30"); return }
        val hour = match.groupValues[1].toIntOrNull() ?: return
        val minute = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) { respond("Такое время не подходит"); return }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val intent = Intent(this, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(this, 77, intent, PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= 23) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
        else alarm.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
        respond("Будильник установлен на " + String.format(Locale.US, "%02d:%02d", hour, minute))
    }

    private fun getWeather() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            respond("Разреши доступ к местоположению в настройках приложения, чтобы узнать погоду"); return
        }
        thread {
            try {
                val lm = getSystemService(LOCATION_SERVICE) as LocationManager
                val providers = lm.getProviders(true)
                val location: Location? = providers.mapNotNull {
                    try { lm.getLastKnownLocation(it) } catch (_: SecurityException) { null }
                }.maxByOrNull { it.time }
                if (location == null) { handler.post { respond("Не удалось определить местоположение. Включи геолокацию и попробуй снова") }; return@thread }
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=${location.latitude}&longitude=${location.longitude}&current=temperature_2m,apparent_temperature,weather_code&timezone=auto")
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val current = json.getJSONObject("current")
                val temp = current.getDouble("temperature_2m").toInt()
                val feels = current.getDouble("apparent_temperature").toInt()
                val description = when (current.getInt("weather_code")) {
                    0 -> "ясно"; 1,2 -> "переменная облачность"; 3 -> "облачно"
                    45,48 -> "туман"; in 51..67 -> "дождь"; in 71..77 -> "снег"
                    in 80..82 -> "ливень"; in 95..99 -> "гроза"; else -> "переменная погода"
                }
                handler.post { respond("Сейчас $description, $temp градусов. Ощущается как $feels") }
                conn.disconnect()
            } catch (_: Exception) {
                handler.post { respond("Не получилось получить прогноз погоды. Проверь интернет") }
            }
        }
    }

    private fun respond(text: String) {
        say(text)
        val manager = getSystemService(NotificationManager::class.java)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        val notification = builder
            .setContentTitle("Алиса Дом")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true).setOnlyAlertOnce(true).setSound(null).setDefaults(0).build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun say(text: String) {
        val engine = tts ?: return
        speechService?.setPause(true)
        publishState("Алиса отвечает…")
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { handler.post { if (running) { speechService?.setPause(false); publishState("Слушаю · скажите «Алиса»") } } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { handler.post { if (running) { speechService?.setPause(false); publishState("Слушаю · скажите «Алиса»") } } }
        })
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "alice-${System.currentTimeMillis()}")
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        val engine = tts ?: return
        engine.language = Locale("ru", "RU")
        engine.setSpeechRate(0.94f)
        engine.setPitch(1.06f)
        if (Build.VERSION.SDK_INT >= 21) {
            val femaleRussian = engine.voices
                ?.filter { it.locale.language == "ru" }
                ?.sortedWith(compareByDescending<android.speech.tts.Voice> {
                    val name = it.name.lowercase(Locale.ROOT)
                    name.contains("female") || name.contains("-ruf") || name.contains("woman")
                }.thenByDescending { it.quality })
                ?.firstOrNull()
            if (femaleRussian != null) engine.voice = femaleRussian
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val restart = Intent(applicationContext, VoiceService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(restart) else startService(restart)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        speechService?.stop()
        speechService?.shutdown()
        speechService = null
        voskModel?.close()
        voskModel = null
        if (cpuLock?.isHeld == true) cpuLock?.release()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object { private const val CHANNEL = "alice_voice"; private const val NOTIFICATION_ID = 7101 }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("alice_alarm", "Будильник", NotificationManager.IMPORTANCE_HIGH))
        val notification = Notification.Builder(context, if (Build.VERSION.SDK_INT >= 26) "alice_alarm" else "")
            .setContentTitle("Алиса Дом — будильник")
            .setContentText("Пора вставать!")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setAutoCancel(true)
            .build()
        nm.notify(7102, notification)
        val tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsRef?.language = Locale("ru", "RU")
                ttsRef?.speak("Пора вставать!", TextToSpeech.QUEUE_FLUSH, null, "alarm")
            }
        }
        ttsRef = tts
    }
    companion object { private var ttsRef: TextToSpeech? = null }
}
