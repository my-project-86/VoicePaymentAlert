package com.ramu.voicealert

import android.content.Context
import android.media.AudioManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.regex.Pattern

class PaymentNotificationService : NotificationListenerService(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private val allowedPackages = setOf(
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.android.mms",
        "com.google.android.apps.messaging"
    )

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val prefs = getSharedPreferences("VoiceAlertPrefs", Context.MODE_PRIVATE)
            val lang = prefs.getString("lang", "en_IN") ?: "en_IN"
            val locale = if (lang == "te_IN") Locale("te", "IN") else Locale("en", "IN")
            tts?.language = locale
            isTtsReady = true
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return
        if (!allowedPackages.contains(packageName)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getString("android.title") ?: ""
        val text = extras.getCharSequence("android.text")?.toString() ?: ""
        val fullMessage = "$title $text".lowercase()

        val creditKeywords = listOf("received", "credited", "paid you", "sent you", "deposited")
        if (creditKeywords.none { fullMessage.contains(it) }) return

        val amount = extractAmount("$title $text") ?: return
        speakAlert(amount)
    }

    private fun extractAmount(message: String): String? {
        val pattern = Pattern.compile("(?:Rs\\.?|INR|₹)\\s*(\\d+(?:,\\d+)*(?:\\.\\d{1,2})?)", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(message)
        return if (matcher.find()) {
            matcher.group(1)?.replace(",", "")
        } else {
            null
        }
    }

    private fun speakAlert(amount: String) {
        if (!isTtsReady) return
        val prefs = getSharedPreferences("VoiceAlertPrefs", Context.MODE_PRIVATE)
        val template = prefs.getString("template", "Mee account lo {amount} rupees paddai") ?: "Mee account lo {amount} rupees paddai"
        val maxVol = prefs.getBoolean("max_vol", true)

        if (maxVol) {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0)
        }

        val finalSpeech = template.replace("{amount}", amount)
        tts?.speak(finalSpeech, TextToSpeech.QUEUE_FLUSH, null, "PAYMENT_ALERT")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
