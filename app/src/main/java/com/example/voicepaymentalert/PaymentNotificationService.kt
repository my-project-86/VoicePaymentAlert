package com.example.voicepaymentalert

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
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
        val isPhonePe = pkg == "com.phonepe.app"
        val isGpay = pkg == "com.google.android.apps.nbu.paisa.user"
        val isPaytm = pkg == "net.one97.paytm"
        val isSms = pkg == "com.google.android.apps.messaging" || pkg == "com.android.mms" || pkg == "com.samsung.android.messaging"

        if (isPhonePe && !prefs.getBoolean("allow_phonepe", true)) return
        if (isGpay && !prefs.getBoolean("allow_gpay", true)) return
        if (isPaytm && !prefs.getBoolean("allow_paytm", true)) return
        if (isSms && !prefs.getBoolean("allow_sms", true)) return
        if (!isPhonePe && !isGpay && !isPaytm && !isSms) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getString("android.title") ?: ""
        val text = extras.getCharSequence("android.text")?.toString() ?: ""

        if (isSms && prefs.getBoolean("official_sms_only", false)) {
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

            val sourceLabel = when {
                isPhonePe -> "PhonePe"
                isGpay -> "Google Pay"
                isPaytm -> "Paytm"
                else -> if (title.isNotBlank()) title else "Bank SMS"
            }

            saveTransaction(sourceLabel, amount)
            announce(sourceLabel, amount)
        }
    }

    private fun saveTransaction(source: String, amount: Double) {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val newTotal = prefs.getFloat("today_total", 0f) + amount.toFloat()
        val newCount = prefs.getInt("today_count", 0) + 1
        val time = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
        val formattedAmt = String.format(Locale.US, "%.2f", amount)
        val oldLog = prefs.getString("history_log", "") ?: ""
        val updatedLog = "$source|$time|$formattedAmt\n$oldLog".lines().take(50).joinToString("\n")

        prefs.edit()
            .putFloat("today_total", newTotal)
            .putInt("today_count", newCount)
            .putString("history_log", updatedLog)
            .apply()
    }

    private fun announce(source: String, amount: Double) {
        if (!isTtsReady) return
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val isTelugu = prefs.getBoolean("telugu_mode", true)
        val playChime = prefs.getBoolean("chime_enabled", true)
        val withSrc = prefs.getBoolean("announce_source", true)
        val speed = prefs.getFloat("voice_speed", 1.0f)

        val cleanAmt = if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
        val teluguSrc = when (source) {
            "PhonePe" -> "ఫోన్ పే లో"
            "Google Pay" -> "గూగుల్ పే లో"
            "Paytm" -> "పేటీఎం లో"
            else -> "మీ ఖాతాలో"
        }
        val speech = when {
            isTelugu && withSrc -> "$teluguSrc $cleanAmt రూపాయలు జమ అయ్యాయి"
            isTelugu -> "మీ ఖాతాలో $cleanAmt రూపాయలు జమ అయ్యాయి"
            withSrc -> "Received $cleanAmt rupees on $source"
            else -> "Received $cleanAmt rupees"
        }

        tts?.language = if (isTelugu) Locale("te", "IN") else Locale("en", "IN")
        tts?.setSpeechRate(speed)

        if (playChime) {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100).startTone(ToneGenerator.TONE_PROP_ACK, 300)
            Handler(Looper.getMainLooper()).postDelayed({
                tts?.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "pay_alert")
            }, 350)
        } else {
            tts?.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "pay_alert")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
