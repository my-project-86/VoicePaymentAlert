package com.ramu.voicealert

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val prefs = getSharedPreferences("VoiceAlertPrefs", Context.MODE_PRIVATE)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        val btnPermission = Button(this).apply {
            text = "1. Grant Notification Permission"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val labelTemplate = TextView(this).apply {
            text = "\nVoice Message ({amount} daggara dabbulu cheptundi):"
        }

        val editTemplate = EditText(this).apply {
            setText(prefs.getString("template", "Mee account lo {amount} rupees paddai"))
        }

        val switchMaxVol = Switch(this).apply {
            text = "Auto Full Volume on Payment"
            isChecked = prefs.getBoolean("max_vol", true)
        }

        val btnSave = Button(this).apply {
            text = "Save Settings"
            setOnClickListener {
                prefs.edit()
                    .putString("template", editTemplate.text.toString())
                    .putBoolean("max_vol", switchMaxVol.isChecked)
                    .apply()
                Toast.makeText(this@MainActivity, "Settings Saved!", Toast.LENGTH_SHORT).show()
            }
        }

        val btnTest = Button(this).apply {
            text = "Test Voice (100 Rupees)"
            setOnClickListener {
                val msg = editTemplate.text.toString().replace("{amount}", "100")
                tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "TEST")
            }
        }

        layout.addView(btnPermission)
        layout.addView(labelTemplate)
        layout.addView(editTemplate)
        layout.addView(switchMaxVol)
        layout.addView(btnSave)
        layout.addView(btnTest)

        setContentView(layout)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("en", "IN")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
