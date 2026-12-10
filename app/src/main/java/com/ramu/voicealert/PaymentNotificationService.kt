package com.ramu.voicealert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.regex.Pattern
import kotlin.math.abs

class PaymentNotificationService : NotificationListenerService(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isTtsReady: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastAmount: Double = -1.0
    private var lastTimeMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.language = Locale("te", "IN")
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {}
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {}
            })
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notif = sbn ?: return
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("master_enabled", true)) return

        val pkg = notif.packageName ?: return
        if (!prefs.getBoolean("src_$pkg", true)) return

        val matchedSource = PaymentSources.findByPackage(pkg) ?: return
        val extras = notif.notification?.extras ?: return
        val title = extras.getString("android.title") ?: ""
        val text = extras.getCharSequence("android.text")?.toString() ?: ""
        val bigText = extras.getCharSequence("android.bigText")?.toString() ?: ""
        val subText = extras.getCharSequence("android.subText")?.toString() ?: ""

        val isSms = matchedSource.category == "Bank SMS"
        if (isSms && prefs.getBoolean("verified_sms_only", true)) {
            if (!title.matches(Regex("^[A-Za-z]{2}-[A-Za-z0-9]{4,8}$"))) return
        }

        val fullMsg = "$title $text $bigText $subText".trim()
        val lower = fullMsg.lowercase(Locale.ROOT)

        val isCredit = lower.contains("credited") ||
            lower.contains("received") ||
            lower.contains("deposited") ||
            lower.contains("paid you") ||
            lower.contains("added") ||
            lower.contains("cashback") ||
            fullMsg.contains("+ ₹") ||
            fullMsg.contains("+₹")

        val isDebit = lower.contains("debited") ||
            lower.contains("sent ") ||
            lower.contains("paid to") ||
            lower.contains("withdrawn") ||
            fullMsg.contains("- ₹") ||
            fullMsg.contains("-₹")

        if (!isCredit || isDebit) return

        val amount = extractAmount(fullMsg) ?: return
        if (amount <= 0.0) return

        val now = System.currentTimeMillis()
        if ((now - lastTimeMs) in 0..8000L && abs(amount - lastAmount) < 0.01) {
            return
        }
        lastAmount = amount
        lastTimeMs = now

        val displayLabel = if (isSms && title.isNotBlank()) title else matchedSource.displayName
        saveTransaction(displayLabel, amount)

        val minAlert = prefs.getInt("min_alert_amount", 0).toDouble()
        if (amount >= minAlert) {
            announce(matchedSource, amount)
        }
    }

    private fun extractAmount(msg: String): Double? {
        val patterns = listOf(
            "(?:rs\\.?|inr|₹)\\s*([0-9]+(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?)",
            "\\+\\s*₹?\\s*([0-9]+(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?)",
            "([0-9]+(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?)\\s*(?:rs\\.?|inr|rupees|రూపాయలు)"
        )
        for (pat in patterns) {
            val m = Pattern.compile(pat, Pattern.CASE_INSENSITIVE).matcher(msg)
            if (m.find()) {
                val raw = m.group(1)?.replace(",", "")?.trim() ?: continue
                val parsed = raw.toDoubleOrNull()
                if (parsed != null && parsed > 0.0) return parsed
            }
        }
        return null
    }

    private fun saveTransaction(source: String, amount: Double) {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()
        val timeLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(nowMs))
        val formattedAmt = String.format(Locale.US, "%.2f", amount)
        val oldLog = prefs.getString("history_log", "") ?: ""
        val updatedLog = "$source|$timeLabel|$formattedAmt|$nowMs\n$oldLog"
            .lines()
            .filter { it.isNotBlank() }
            .take(200)
            .joinToString("\n")
        prefs.edit().putString("history_log", updatedLog).apply()
    }

    private fun boostAlarmVolume(forceMax: Boolean) {
        if (!forceMax) return
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxAlarm = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) < maxAlarm) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun playChime(chimeType: String) {
        if (chimeType == "none") return
        val tg = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        when (chimeType) {
            "coin" -> {
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 95)
                mainHandler.postDelayed({ tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 130) }, 125)
            }
            "dingdong" -> {
                tg.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 170)
                mainHandler.postDelayed({ tg.startTone(ToneGenerator.TONE_PROP_PROMPT, 220) }, 200)
            }
            else -> tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 110)
        }
    }

    private fun announce(source: SupportedSource, amount: Double) {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val forceMax = prefs.getBoolean("force_max_vol", true)
        boostAlarmVolume(forceMax)

        val chimeType = prefs.getString("chime_type", "coin") ?: "coin"
        playChime(chimeType)

        val engine = tts ?: return
        if (!isTtsReady) return

        val langCode = prefs.getString("lang_mode", "te-IN") ?: "te-IN"
        val template = prefs.getString("template_mode", "app") ?: "app"
        val speed = prefs.getFloat("voice_speed", 0.92f)
        val pitch = prefs.getFloat("voice_pitch", 1.02f)
        val repeatCount = prefs.getInt("repeat_count", 1)

        val amtStr = if (amount % 1.0 == 0.0) amount.toInt().toString() else String.format(Locale.US, "%.2f", amount)
        val phrase = HumanVoiceHelper.buildHumanPhrase(langCode, template, amtStr, source.displayName, "${source.displayName} లో")

        val locale = when (langCode) {
            "bilingual", "en-IN" -> Locale("en", "IN")
            else -> Locale.forLanguageTag(langCode)
        }
        val avail = engine.isLanguageAvailable(locale)
        engine.language = if (avail == TextToSpeech.LANG_MISSING_DATA || avail == TextToSpeech.LANG_NOT_SUPPORTED) {
            Locale("en", "IN")
        } else {
            locale
        }
        engine.setSpeechRate(speed)
        engine.setPitch(pitch)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        engine.setAudioAttributes(attrs)

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
        }

        engine.playSilentUtterance(if (chimeType != "none") 380L else 100L, TextToSpeech.QUEUE_ADD, UUID.randomUUID().toString())
        engine.speak(phrase, TextToSpeech.QUEUE_ADD, params, UUID.randomUUID().toString())
        if (repeatCount == 2) {
            engine.playSilentUtterance(500L, TextToSpeech.QUEUE_ADD, UUID.randomUUID().toString())
            engine.speak(phrase, TextToSpeech.QUEUE_ADD, params, UUID.randomUUID().toString())
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
