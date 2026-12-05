package com.example.voicepaymentalert

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.TextUtils
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private lateinit var tvStatusBadge: TextView
    private lateinit var tvTotalAmount: TextView
    private lateinit var tvTxnCount: TextView
    private lateinit var historyContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tts = TextToSpeech(this, this)
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)

        tvStatusBadge = findViewById(R.id.tvStatusBadge)
        tvTotalAmount = findViewById(R.id.tvTotalAmount)
        tvTxnCount = findViewById(R.id.tvTxnCount)
        historyContainer = findViewById(R.id.historyContainer)

        val switchTelugu = findViewById<MaterialSwitch>(R.id.switchTelugu)
        val switchChime = findViewById<MaterialSwitch>(R.id.switchChime)

        switchTelugu.isChecked = prefs.getBoolean("telugu_mode", true)
        switchChime.isChecked = prefs.getBoolean("chime_enabled", true)

        switchTelugu.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("telugu_mode", isChecked).apply()
        }
        switchChime.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("chime_enabled", isChecked).apply()
        }

        findViewById<MaterialButton>(R.id.btnPermission).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<MaterialButton>(R.id.btnTestVoice).setOnClickListener {
            playAlert(500.0, switchTelugu.isChecked, switchChime.isChecked)
        }

        findViewById<TextView>(R.id.btnClearHistory).setOnClickListener {
            prefs.edit().putFloat("today_total", 0f).putInt("today_count", 0).putString("history_log", "").apply()
            refreshDashboard()
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionBadge()
        refreshDashboard()
    }

    private fun updatePermissionBadge() {
        val enabled = isNotificationServiceEnabled()
        tvStatusBadge.text = if (enabled) "● ACTIVE" else "● PERMISSION NEEDED"
        tvStatusBadge.setTextColor(if (enabled) Color.parseColor("#065F46") else Color.parseColor("#991B1B"))
        tvStatusBadge.background.setTint(if (enabled) Color.parseColor("#D1FAE5") else Color.parseColor("#FEE2E2"))
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        if (!TextUtils.isEmpty(flat)) {
            val names = flat.split(":")
            for (name in names) {
                val cn = ComponentName.unflattenFromString(name)
                if (cn != null && TextUtils.equals(packageName, cn.packageName)) return true
            }
        }
        return false
    }

    private fun refreshDashboard() {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val total = prefs.getFloat("today_total", 0f)
        val count = prefs.getInt("today_count", 0)
        val log = prefs.getString("history_log", "") ?: ""

        tvTotalAmount.text = String.format(Locale.US, "₹ %.2f", total)
        tvTxnCount.text = "$count Payments Today"

        historyContainer.removeAllViews()
        if (log.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No payments received yet today."
                setTextColor(Color.parseColor("#6B7280"))
                textSize = 13f
                setPadding(8, 24, 8, 24)
            }
            historyContainer.addView(emptyTv)
            return
        }

        log.split("\n").filter { it.isNotBlank() }.forEach { entry ->
            val parts = entry.split("|")
            if (parts.size == 3) {
                val card = MaterialCardView(this).apply {
                    radius = 32f
                    cardElevation = 1f
                    setCardBackgroundColor(Color.WHITE)
                    val params = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    params.bottomMargin = 20
                    layoutParams = params
                }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(36, 30, 36, 30)
                }
                val left = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val titleTv = TextView(this).apply {
                    text = parts[0]
                    setTextColor(Color.parseColor("#111827"))
                    textSize = 14f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }
                val timeTv = TextView(this).apply {
                    text = parts[1]
                    setTextColor(Color.parseColor("#6B7280"))
                    textSize = 12f
                }
                val amtTv = TextView(this).apply {
                    text = "+ ₹ ${parts[2]}"
                    setTextColor(Color.parseColor("#059669"))
                    textSize = 16f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }
                left.addView(titleTv)
                left.addView(timeTv)
                row.addView(left)
                row.addView(amtTv)
                card.addView(row)
                historyContainer.addView(card)
            }
        }
    }

    private fun playAlert(amount: Double, isTelugu: Boolean, playChime: Boolean) {
        val cleanAmt = if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
        val msg = if (isTelugu) "మీ ఖాతాలో $cleanAmt రూపాయలు జమ అయ్యాయి" else "Received $cleanAmt rupees"
        tts?.language = if (isTelugu) Locale("te", "IN") else Locale("en", "IN")

        if (playChime) {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100).startTone(ToneGenerator.TONE_PROP_ACK, 300)
            Handler(Looper.getMainLooper()).postDelayed({
                tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "test")
            }, 350)
        } else {
            tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "test")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("te", "IN")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
