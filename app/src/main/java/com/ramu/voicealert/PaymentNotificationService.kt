package com.ramu.voicealert

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

class PaymentNotificationService : NotificationListenerService(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) isTtsReady = true
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("master_enabled", true)) return

        val pkg = sbn?.packageName ?: return
        val matchedSource = PaymentSources.findByPackage(pkg) ?: return
        if (!prefs.getBoolean("src_$pkg", true)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getString("android.title") ?: ""
        val text = extras.getCharSequence("android.text")?.toString() ?: ""

        val isSms = matchedSource.category == "Bank SMS"
        if (isSms && prefs.getBoolean("verified_sms_only", true)) {
            if (!title.matches(Regex("^[A-Za-z]{2}-[A-Za-z0-9]{4,8}$"))) return
        }

        val fullMsg = "$title $text"
        val lower = fullMsg.lowercase(Locale.ROOT)
        val isCredit = lower.contains("credited") || lower.contains("received") || lower.contains("deposited") || lower.contains("paid you")
        val isDebit = lower.contains("debited") || lower.contains("sent") || lower.contains("paid to") || lower.contains("withdrawn")
        if (!isCredit || isDebit) return

        val matcher = Pattern.compile("(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE).matcher(fullMsg)
        if (matcher.find()) {
            val amount = matcher.group(1)?.replace(",", "")?.toDoubleOrNull() ?: return
            if (amount <= 0) return

            val displayLabel = if (isSms && title.isNotBlank()) title else matchedSource.displayName
            saveTransaction(displayLabel, amount)

            val minAlert = prefs.getInt("min_alert_amount", 0)
            if (amount >= minAlert) {
                announce(matchedSource, amount)
            }
        }
    }

    private fun saveTransaction(source: String, amount: Double) {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()
        val timeLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(nowMs))
        val formattedAmt = String.format(Locale.US, "%.2f", amount)
        val oldLog = prefs.getString("history_log", "") ?: ""
        val updatedLog = "$source|$timeLabel|$formattedAmt|$nowMs\n$oldLog".lines().take(200).joinToString("\n")

        prefs.edit()
            .putString("history_log", updatedLog)
            .apply()
    }

    private fun announce(source: SupportedSource, amount: Double) {
        if (!isTtsReady) return
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val langCode = prefs.getString("lang_mode", "te-IN") ?: "te-IN"
        val template = prefs.getString("template_mode", "app") ?: "app"
        val chimeType = prefs.getString("chime_type", "dingdong") ?: "dingdong"
        val speed = prefs.getFloat("voice_speed", 1.0f)
        val pitch = prefs.getFloat("voice_pitch", 1.0f)
        val repeatCount = prefs.getInt("repeat_count", 1)
        val forceMaxVol = prefs.getBoolean("force_max_vol", true)

        if (forceMaxVol) {
            try {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0)
            } catch (_: Exception) {}
        }

        val cleanAmt = if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
        val speech = PaymentSources.buildSpeechPhrase(langCode, template, cleanAmt, source.displayName, source.teluguSpeakName)

        val locale = if (langCode == "bilingual") Locale("te", "IN") else Locale.forLanguageTag(langCode)
        tts?.language = locale
        tts?.setSpeechRate(speed)
        tts?.setPitch(pitch)

        val speakTask = Runnable {
            tts?.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "pay_alert")
            if (repeatCount == 2) {
                Handler(Looper.getMainLooper()).postDelayed({
                    tts?.speak(speech, TextToSpeech.QUEUE_ADD, null, "pay_alert_2")
                }, 2600)
            }
        }

        if (chimeType != "none") {
            val tone = when (chimeType) {
                "coin" -> ToneGenerator.TONE_PROP_BEEP2
                "soft" -> ToneGenerator.TONE_PROP_BEEP
                else -> ToneGenerator.TONE_PROP_ACK
            }
            ToneGenerator(AudioManager.STREAM_MUSIC, 100).startTone(tone, 300)
            Handler(Looper.getMainLooper()).postDelayed(speakTask, 350)
        } else {
            speakTask.run()
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
