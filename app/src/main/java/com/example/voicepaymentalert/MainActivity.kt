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
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private lateinit var tvStatusBadge: TextView
    private lateinit var tvTotalAmount: TextView
    private lateinit var tvTxnCount: TextView
    private lateinit var homeRecentContainer: LinearLayout
    private lateinit var fullHistoryContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tts = TextToSpeech(this, this)
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)

        tvStatusBadge = findViewById(R.id.tvStatusBadge)
        tvTotalAmount = findViewById(R.id.tvTotalAmount)
        tvTxnCount = findViewById(R.id.tvTxnCount)
        homeRecentContainer = findViewById(R.id.homeRecentContainer)
        fullHistoryContainer = findViewById(R.id.fullHistoryContainer)

        val pageHome = findViewById<View>(R.id.pageHome)
        val pageHistory = findViewById<View>(R.id.pageHistory)
        val pageApps = findViewById<View>(R.id.pageApps)
        val pageVoice = findViewById<View>(R.id.pageVoice)
        val tvHeaderTitle = findViewById<TextView>(R.id.tvHeaderTitle)

        findViewById<BottomNavigationView>(R.id.bottomNav).setOnItemSelectedListener { item ->
            pageHome.visibility = View.GONE
            pageHistory.visibility = View.GONE
            pageApps.visibility = View.GONE
            pageVoice.visibility = View.GONE
            when (item.itemId) {
                R.id.nav_home -> { pageHome.visibility = View.VISIBLE; tvHeaderTitle.text = "Soundbox Pro" }
                R.id.nav_history -> { pageHistory.visibility = View.VISIBLE; tvHeaderTitle.text = "Payment Ledger" }
                R.id.nav_apps -> { pageApps.visibility = View.VISIBLE; tvHeaderTitle.text = "Payment Sources" }
                R.id.nav_voice -> { pageVoice.visibility = View.VISIBLE; tvHeaderTitle.text = "Voice Studio" }
            }
            true
        }

        val tvSoundboxState = findViewById<TextView>(R.id.tvSoundboxState)
        val swMaster = findViewById<MaterialSwitch>(R.id.switchMasterSoundbox)
        swMaster.isChecked = prefs.getBoolean("master_enabled", true)
        tvSoundboxState.text = if (swMaster.isChecked) "Speaker ON" else "Muted"
        swMaster.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("master_enabled", checked).apply()
            tvSoundboxState.text = if (checked) "Speaker ON" else "Muted"
            tvSoundboxState.setTextColor(if (checked) Color.parseColor("#34D399") else Color.parseColor("#F87171"))
        }

        bindSwitch(R.id.swPhonePe, "allow_phonepe", true)
        bindSwitch(R.id.swGpay, "allow_gpay", true)
        bindSwitch(R.id.swPaytm, "allow_paytm", true)
        bindSwitch(R.id.swSms, "allow_sms", true)
        bindSwitch(R.id.swOfficialSmsOnly, "official_sms_only", false)
        bindSwitch(R.id.switchTelugu, "telugu_mode", true)
        bindSwitch(R.id.switchChime, "chime_enabled", true)
        bindSwitch(R.id.switchAnnounceSource, "announce_source", true)

        val sliderSpeed = findViewById<Slider>(R.id.sliderSpeed)
        sliderSpeed.value = prefs.getFloat("voice_speed", 1.0f)
        sliderSpeed.addOnChangeListener { _, value, _ ->
            prefs.edit().putFloat("voice_speed", value).apply()
        }

        findViewById<MaterialButton>(R.id.btnPermission).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<MaterialButton>(R.id.btnTestVoice).setOnClickListener { playTestAlert() }
        findViewById<MaterialButton>(R.id.btnPreviewVoiceStudio).setOnClickListener { playTestAlert() }
        findViewById<MaterialButton>(R.id.btnClearHistory).setOnClickListener {
            prefs.edit().putFloat("today_total", 0f).putInt("today_count", 0).putString("history_log", "").apply()
            refreshDashboard()
        }
    }

    private fun bindSwitch(id: Int, key: String, def: Boolean) {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val sw = findViewById<MaterialSwitch>(id)
        sw.isChecked = prefs.getBoolean(key, def)
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(key, checked).apply()
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = isNotificationServiceEnabled()
        tvStatusBadge.text = if (enabled) "● LIVE" else "● SETUP NEEDED"
        tvStatusBadge.setTextColor(if (enabled) Color.parseColor("#065F46") else Color.parseColor("#991B1B"))
        tvStatusBadge.background.setTint(if (enabled) Color.parseColor("#D1FAE5") else Color.parseColor("#FEE2E2"))
        refreshDashboard()
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return flat.split(":").any { ComponentName.unflattenFromString(it)?.packageName == packageName }
    }

    private fun refreshDashboard() {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        tvTotalAmount.text = String.format(Locale.US, "₹ %.2f", prefs.getFloat("today_total", 0f))
        tvTxnCount.text = "${prefs.getInt("today_count", 0)} Transactions Today"
        val entries = (prefs.getString("history_log", "") ?: "").split("\n").filter { it.isNotBlank() }

        populateList(homeRecentContainer, entries.take(4))
        populateList(fullHistoryContainer, entries)
    }

    private fun populateList(container: LinearLayout, entries: List<String>) {
        container.removeAllViews()
        if (entries.isEmpty()) {
            val tv = TextView(this).apply {
                text = "No transactions recorded yet."
                setTextColor(Color.parseColor("#64748B"))
                setPadding(8, 24, 8, 24)
            }
            container.addView(tv)
            return
        }
        entries.forEach { entry ->
            val parts = entry.split("|")
            if (parts.size == 3) {
                val card = MaterialCardView(this).apply {
                    radius = 32f
                    cardElevation = 1f
                    setCardBackgroundColor(Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = 20 }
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
                left.addView(TextView(this).apply {
                    text = parts[0]
                    setTextColor(Color.parseColor("#0F172A"))
                    textSize = 15f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                })
                left.addView(TextView(this).apply {
                    text = parts[1]
                    setTextColor(Color.parseColor("#64748B"))
                    textSize = 12f
                })
                row.addView(left)
                row.addView(TextView(this).apply {
                    text = "+ ₹ ${parts[2]}"
                    setTextColor(Color.parseColor("#059669"))
                    textSize = 16f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                })
                card.addView(row)
                container.addView(card)
            }
        }
    }

    private fun playTestAlert() {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val isTelugu = prefs.getBoolean("telugu_mode", true)
        val playChime = prefs.getBoolean("chime_enabled", true)
        val withSrc = prefs.getBoolean("announce_source", true)
        val speed = prefs.getFloat("voice_speed", 1.0f)

        val msg = when {
            isTelugu && withSrc -> "ఫోన్ పే లో 500 రూపాయలు జమ అయ్యాయి"
            isTelugu -> "మీ ఖాతాలో 500 రూపాయలు జమ అయ్యాయి"
            withSrc -> "Received 500 rupees on PhonePe"
            else -> "Received 500 rupees"
        }
        tts?.language = if (isTelugu) Locale("te", "IN") else Locale("en", "IN")
        tts?.setSpeechRate(speed)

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
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("te", "IN")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
