package com.ramu.voicealert

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

val DeepRoyalIndigo = Color(0xFF1E1B4B)
val SapphireAvatar = Color(0xFF3730A3)
val SoftCanvasBg = Color(0xFFECEFF6)
val DarkCanvasBg = Color(0xFF090D16)
val DarkCardBg = Color(0xFF121826)
val DarkElevatedBg = Color(0xFF1B2336)
val DarkBorderColor = Color(0xFF2B3650)
val GoldWaveAccent = Color(0xFFF59E0B)
val SkyWaveAccent = Color(0xFF38BDF8)

data class AppUiPalette(
    val isDark: Boolean,
    val themeMode: String,
    val canvasBg: Color,
    val cardBg: Color,
    val elevatedBg: Color,
    val borderColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val pillBg: Color,
    val pillSelectedBg: Color,
    val pillSelectedText: Color,
    val navBg: Color
)

fun appPalette(themeMode: String, systemDark: Boolean): AppUiPalette {
    val isDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    return if (isDark) {
        AppUiPalette(
            isDark = true,
            themeMode = themeMode,
            canvasBg = DarkCanvasBg,
            cardBg = DarkCardBg,
            elevatedBg = DarkElevatedBg,
            borderColor = DarkBorderColor,
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            pillBg = Color(0xFF1E293B),
            pillSelectedBg = Color(0xFF3730A3),
            pillSelectedText = Color.White,
            navBg = DarkCardBg
        )
    } else {
        AppUiPalette(
            isDark = false,
            themeMode = themeMode,
            canvasBg = SoftCanvasBg,
            cardBg = Color.White,
            elevatedBg = Color(0xFFF1F5F9),
            borderColor = Color(0xFFE2E8F0),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF64748B),
            pillBg = Color(0xFFEEF2FF),
            pillSelectedBg = Color(0xFFEEF2FF),
            pillSelectedText = SapphireAvatar,
            navBg = Color.White
        )
    }
}

@Composable
fun primaryActionButtonColors(enabled: Boolean = true): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = if (enabled) SapphireAvatar else Color(0xFF334155),
    contentColor = if (enabled) Color.White else Color(0xFFCBD5E1),
    disabledContainerColor = Color(0xFF334155),
    disabledContentColor = Color(0xFFCBD5E1)
)

@Composable
fun themedSwitchColors(palette: AppUiPalette): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = if (palette.isDark) Color(0xFF4F46E5) else SapphireAvatar,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = if (palette.isDark) Color(0xFF334155) else Color(0xFFCBD5E1),
    uncheckedBorderColor = if (palette.isDark) Color(0xFF475569) else Color(0xFF94A3B8)
)

@Composable
fun themedTextFieldColors(palette: AppUiPalette): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = palette.textPrimary,
    unfocusedTextColor = palette.textPrimary,
    focusedContainerColor = palette.elevatedBg,
    unfocusedContainerColor = palette.elevatedBg,
    focusedBorderColor = Color(0xFF818CF8),
    unfocusedBorderColor = palette.borderColor,
    focusedPlaceholderColor = palette.textSecondary,
    unfocusedPlaceholderColor = palette.textSecondary,
    focusedLabelColor = Color(0xFFA5B4FC),
    unfocusedLabelColor = palette.textSecondary,
    cursorColor = Color(0xFFA5B4FC)
)

data class TxnRecord(
    val source: String,
    val timeText: String,
    val amount: Double,
    val timestampMs: Long
)

data class DateFilterMeta(
    val id: String,
    val label: String,
    val sub: String,
    val cardHeading: String,
    val suffix: String
)

data class ChimeOption(
    val id: String,
    val name: String,
    val desc: String
)

data class TeamMember(
    val name: String,
    val phone: String,
    val active: Boolean
)

val CHIME_OPTIONS = listOf(
    ChimeOption("coin", "Coin Drop", "Bright double coin clink (Default)"),
    ChimeOption("dingdong", "Classic Ding-Dong", "Two-note soundbox chime"),
    ChimeOption("paytm_chime", "Paytm-Style Chime", "Three-step rising alert tone"),
    ChimeOption("phonepe_tone", "PhonePe-Style Tone", "Rapid double confirmation ping"),
    ChimeOption("gpay_bell", "GPay-Style Ripple", "Soft harmonic bell pulse"),
    ChimeOption("temple_bell", "Shop Morning Bell", "Long steady brass chime"),
    ChimeOption("none", "No Chime (Voice Only)", "Speak amount immediately without bell")
)

val DASHBOARD_FILTERS = listOf(
    DateFilterMeta("today", "Today", "Today's collections", "RECEIVED TODAY", "Today"),
    DateFilterMeta("yesterday", "Yesterday", "Previous day total", "RECEIVED YESTERDAY", "Yesterday"),
    DateFilterMeta("current_week", "Current Week", "This week so far", "RECEIVED THIS WEEK", "This Week"),
    DateFilterMeta("last_week", "Last Week", "Previous 7 days", "RECEIVED LAST WEEK", "Last Week"),
    DateFilterMeta("current_month", "Current Month", "This month total", "RECEIVED THIS MONTH", "This Month"),
    DateFilterMeta("last_month", "Last Month", "Previous month total", "RECEIVED LAST MONTH", "Last Month")
)

val LEDGER_FILTERS = DASHBOARD_FILTERS + listOf(
    DateFilterMeta("custom_range", "Custom Date Range", "Pick start & end dates", "CUSTOM RANGE", "")
)

fun langBadgeFor(code: String): String = when (code) {
    "te-IN" -> "త"
    "en-IN" -> "E"
    "hi-IN" -> "हि"
    "ta-IN" -> "த"
    "kn-IN" -> "ಕ"
    "ml-IN" -> "മ"
    "mr-IN" -> "म"
    "gu-IN" -> "ગુ"
    "pa-IN" -> "ਪੰ"
    "bn-IN" -> "বা"
    "or-IN" -> "ଓ"
    "as-IN" -> "অ"
    else -> "త+"
}

object HumanVoiceHelper {
    private fun splitRupeesAndPaise(rawAmount: String): Pair<Int, Int> {
        val cleaned = rawAmount.replace(",", "").replace("₹", "").trim()
        val num = cleaned.toDoubleOrNull() ?: 0.0
        val totalPaise = (num * 100.0).roundToInt()
        return (totalPaise / 100) to (totalPaise % 100)
    }

    private fun amountPhraseForLang(langCode: String, rawAmount: String): String {
        val (rupees, paise) = splitRupeesAndPaise(rawAmount)
        return when (langCode) {
            "te-IN" -> if (paise > 0) "$rupees రూపాయల $paise పైసలు" else "$rupees రూపాయలు"
            "hi-IN" -> if (paise > 0) "$rupees रुपये $paise पैसे" else "$rupees रुपये"
            "ta-IN" -> if (paise > 0) "$rupees ரூபாய் $paise பைசா" else "$rupees ரூபாய்"
            "kn-IN" -> if (paise > 0) "$rupees ರೂಪಾಯಿ $paise ಪೈಸೆ" else "$rupees ರೂಪಾಯಿ"
            "ml-IN" -> if (paise > 0) "$rupees രൂപ $paise പൈസ" else "$rupees രൂപ"
            "mr-IN" -> if (paise > 0) "$rupees रुपये $paise पैसे" else "$rupees रुपये"
            "gu-IN" -> if (paise > 0) "$rupees રૂપિયા $paise પૈસા" else "$rupees રૂપિયા"
            "pa-IN" -> if (paise > 0) "$rupees ਰੁਪਏ $paise ਪੈਸੇ" else "$rupees ਰੁਪਏ"
            "bn-IN" -> if (paise > 0) "$rupees টাকা $paise পয়সা" else "$rupees টাকা"
            "or-IN" -> if (paise > 0) "$rupees ଟଙ୍କା $paise ପଇସା" else "$rupees ଟଙ୍କା"
            "as-IN" -> if (paise > 0) "$rupees টকা $paise পইচা" else "$rupees টকা"
            "bilingual" -> if (paise > 0) "$rupees rupees and $paise paise" else "$rupees rupees"
            else -> if (paise > 0) "$rupees rupees and $paise paise" else "$rupees rupees"
        }
    }

    fun buildHumanPhrase(
        langCode: String,
        templateMode: String,
        rawAmount: String,
        appName: String,
        teluguAppPrefix: String = "ఫోన్ పే లో"
    ): String {
        val amt = amountPhraseForLang(langCode, rawAmount)
        val cleanApp = appName.trim().ifEmpty { "UPI" }
        val teSource = teluguAppPrefix.trim().ifEmpty { "$cleanApp లో" }

        return when (langCode) {
            "te-IN" -> if (templateMode == "short") "$amt, జమ అయ్యాయి." else "$teSource, $amt, జమ అయ్యాయి."
            "hi-IN" -> if (templateMode == "short") "$amt, प्राप्त हुए।" else "$cleanApp पर, $amt, प्राप्त हुए।"
            "ta-IN" -> if (templateMode == "short") "$amt, வரவு வைக்கப்பட்டுள்ளது." else "$cleanApp மூலம், $amt, பெறப்பட்டது."
            "kn-IN" -> if (templateMode == "short") "$amt, ಜಮೆಯಾಗಿದೆ." else "$cleanApp ಮೂಲಕ, $amt, ಸ್ವೀಕರಿಸಲಾಗಿದೆ."
            "ml-IN" -> if (templateMode == "short") "$amt, ലഭിച്ചു." else "$cleanApp വഴി, $amt, ലഭിച്ചു."
            "mr-IN" -> if (templateMode == "short") "$amt, जमा झाले आहेत." else "$cleanApp वर, $amt, प्राप्त झाले."
            "gu-IN" -> if (templateMode == "short") "$amt, જમા થયા છે." else "$cleanApp પર, $amt, મળ્યા છે."
            "pa-IN" -> if (templateMode == "short") "$amt, ਪ੍ਰਾਪਤ ਹੋਏ ਹਨ।" else "$cleanApp ਉੱਤੇ, $amt, ਪ੍ਰਾਪਤ ਹੋਏ।"
            "bn-IN" -> if (templateMode == "short") "$amt, জমা হয়েছে।" else "$cleanApp থেকে, $amt, পাওয়া গেছে।"
            "or-IN" -> if (templateMode == "short") "$amt, ଜମା ହୋଇଛି।" else "$cleanApp ମାଧ୍ୟମରେ, $amt, ମିଳିଛି।"
            "as-IN" -> if (templateMode == "short") "$amt, জমা হৈছে।" else "$cleanApp যোগে, $amt, লাভ কৰা হৈছে।"
            "bilingual" -> {
                val enPart = if (templateMode == "short") "Received $amt." else "Received $amt, on $cleanApp."
                val tePart = if (templateMode == "short") "${amountPhraseForLang("te-IN", rawAmount)}, జమ అయ్యాయి." else "$teSource, ${amountPhraseForLang("te-IN", rawAmount)}, జమ అయ్యాయి."
                "$enPart $tePart"
            }
            else -> if (templateMode == "short") "Received $amt." else "Received $amt, on $cleanApp."
        }
    }
}

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastAnnouncedAmount: Double = -1.0
    private var lastAnnouncedTimeMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(android.R.style.Theme_DeviceDefault_NoActionBar)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.decorView.setBackgroundColor(android.graphics.Color.parseColor("#1E1B4B"))
        super.onCreate(savedInstanceState)

        // Use system preferred TTS engine so user's active voice pack works reliably
        tts = TextToSpeech(this, this)

        setContent {
            val prefs = remember { getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE) }
            val systemDark = isSystemInDarkTheme()
            val themeMode = remember { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
            val palette = remember(themeMode.value, systemDark) { appPalette(themeMode.value, systemDark) }

            MaterialTheme(
                colorScheme = if (palette.isDark) {
                    darkColorScheme(
                        primary = SapphireAvatar,
                        onPrimary = Color.White,
                        secondary = DeepRoyalIndigo,
                        onSecondary = Color.White,
                        background = palette.canvasBg,
                        onBackground = palette.textPrimary,
                        surface = palette.cardBg,
                        onSurface = palette.textPrimary,
                        surfaceTint = Color.Transparent
                    )
                } else {
                    lightColorScheme(
                        primary = SapphireAvatar,
                        onPrimary = Color.White,
                        secondary = DeepRoyalIndigo,
                        onSecondary = Color.White,
                        background = palette.canvasBg,
                        onBackground = palette.textPrimary,
                        surface = palette.cardBg,
                        onSurface = palette.textPrimary,
                        surfaceTint = Color.Transparent
                    )
                }
            ) {
                var showSplash by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    delay(1250)
                    showSplash = false
                }

                Box(modifier = Modifier.fillMaxSize().background(DeepRoyalIndigo)) {
                    SmartAlertMainContainer(
                        splashFinished = !showSplash,
                        palette = palette,
                        onThemeModeChange = { mode ->
                            themeMode.value = mode
                            prefs.edit().putString("theme_mode", mode).apply()
                        },
                        onPlayTest = { playSingleTestAudio() },
                        onPlayChimeOnly = { playChimeTone(it) }
                    )

                    AnimatedVisibility(
                        visible = showSplash,
                        enter = fadeIn(animationSpec = tween(120)),
                        exit = fadeOut(animationSpec = tween(360))
                    ) {
                        AnimatedLaunchSplash()
                    }
                }
            }
        }
    }

    private fun boostVolumesIfEnabled(forceMax: Boolean) {
        if (!forceMax) return
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            listOf(AudioManager.STREAM_ALARM, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_RING).forEach { stream ->
                val maxVol = am.getStreamMaxVolume(stream)
                if (am.getStreamVolume(stream) < maxVol) {
                    am.setStreamVolume(stream, maxVol, 0)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun playChimeTone(chimeType: String) {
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
            "paytm_chime" -> {
                tg.startTone(ToneGenerator.TONE_CDMA_PIP, 90)
                mainHandler.postDelayed({ tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 95) }, 110)
                mainHandler.postDelayed({ tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 160) }, 220)
            }
            "phonepe_tone" -> {
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 80)
                mainHandler.postDelayed({ tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 110) }, 105)
            }
            "gpay_bell" -> {
                tg.startTone(ToneGenerator.TONE_CDMA_PIP, 140)
                mainHandler.postDelayed({ tg.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 180) }, 170)
            }
            "temple_bell" -> {
                tg.startTone(ToneGenerator.TONE_PROP_BEEP, 340)
            }
            else -> {
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 110)
            }
        }
    }

    private fun isDuplicateWithinWindow(amount: Double, windowMs: Long = 8000L): Boolean {
        val now = System.currentTimeMillis()
        val isDup = (now - lastAnnouncedTimeMs) in 0..windowMs && abs(amount - lastAnnouncedAmount) < 0.01
        if (!isDup) {
            lastAnnouncedAmount = amount
            lastAnnouncedTimeMs = now
        }
        return isDup
    }

    private fun enqueueAnnouncement(
        rawAmount: String,
        sourceName: String,
        teluguPrefix: String,
        playChime: Boolean = true,
        checkDedup: Boolean = false
    ) {
        val amtDouble = rawAmount.replace(",", "").replace("₹", "").trim().toDoubleOrNull() ?: 0.0
        if (checkDedup && isDuplicateWithinWindow(amtDouble)) {
            return
        }

        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val forceMax = prefs.getBoolean("force_max_vol", true)
        boostVolumesIfEnabled(forceMax)

        val langCode = prefs.getString("lang_mode", "te-IN") ?: "te-IN"
        val template = prefs.getString("template_mode", "app") ?: "app"
        val chimeType = prefs.getString("chime_type", "coin") ?: "coin"
        val speed = prefs.getFloat("voice_speed", 0.92f)
        val pitch = prefs.getFloat("voice_pitch", 1.02f)
        val repeatCount = prefs.getInt("repeat_count", 1)

        val phrase = HumanVoiceHelper.buildHumanPhrase(langCode, template, rawAmount, sourceName, teluguPrefix)
        val engine = tts

        if (playChime && chimeType != "none") {
            playChimeTone(chimeType)
        }

        if (engine != null && ttsReady) {
            val targetLocale = when (langCode) {
                "bilingual", "en-IN" -> Locale("en", "IN")
                else -> Locale.forLanguageTag(langCode)
            }
            val avail = engine.isLanguageAvailable(targetLocale)
            if (avail == TextToSpeech.LANG_MISSING_DATA || avail == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale("en", "IN")
            } else {
                engine.language = targetLocale
            }
            engine.setSpeechRate(speed)
            engine.setPitch(pitch)

            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            engine.setAudioAttributes(audioAttrs)

            val params = Bundle().apply {
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
            }

            // QUEUE_ADD so multiple rapid alerts (e.g. 2, 3, 1) all speak in sequence without cutting each other
            engine.playSilentUtterance(if (playChime && chimeType != "none") 380L else 120L, TextToSpeech.QUEUE_ADD, UUID.randomUUID().toString())
            engine.speak(phrase, TextToSpeech.QUEUE_ADD, params, UUID.randomUUID().toString())
            if (repeatCount == 2) {
                engine.playSilentUtterance(500L, TextToSpeech.QUEUE_ADD, UUID.randomUUID().toString())
                engine.speak(phrase, TextToSpeech.QUEUE_ADD, params, UUID.randomUUID().toString())
            }
        } else {
            Toast.makeText(this, "TTS engine not ready yet — check phone Text-to-speech settings", Toast.LENGTH_SHORT).show()
        }
    }

    // Tests multiple rapid alerts (2, 3, 1) in sequence + duplicate guard check
    private fun playTestBatchDemo() {
        lastAnnouncedAmount = -1.0
        lastAnnouncedTimeMs = 0L
        enqueueAnnouncement("2", "PhonePe Gift Card", "ఫోన్ పే గిఫ్ట్ కార్డ్ లో", playChime = true, checkDedup = true)
        mainHandler.postDelayed({
            enqueueAnnouncement("3", "PhonePe Gift Card", "ఫోన్ పే గిఫ్ట్ కార్డ్ లో", playChime = false, checkDedup = true)
        }, 450)
        mainHandler.postDelayed({
            enqueueAnnouncement("1", "PhonePe Gift Card", "ఫోన్ పే గిఫ్ట్ కార్డ్ లో", playChime = false, checkDedup = true)
        }, 900)
    }

    private fun playSingleTestAudio() {
        enqueueAnnouncement("500", "PhonePe", "ఫోన్ పే లో", playChime = true, checkDedup = false)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.language = Locale("te", "IN")
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {}
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        Toast.makeText(this@MainActivity, "Voice synthesis error — install language voice pack in TTS settings", Toast.LENGTH_SHORT).show()
                    }
                }
            })
        } else {
            ttsReady = false
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun AnimatedLaunchSplash() {
    val scaleAnim = remember { Animatable(0.75f) }
    val infiniteWave = rememberInfiniteTransition(label = "splashWave")
    val wavePulse by infiniteWave.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "waveScale"
    )

    LaunchedEffect(Unit) {
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(DeepRoyalIndigo, Color(0xFF282466), SapphireAvatar)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .scale(scaleAnim.value)
                    .shadow(20.dp, RoundedCornerShape(30.dp))
                    .clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(DeepRoyalIndigo, SapphireAvatar)))
                    .border(1.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().scale(wavePulse)) {
                    val w = size.width
                    val h = size.height
                    val stroke = 3.5.dp.toPx()

                    drawArc(GoldWaveAccent, 140f, 80f, false, Offset(w * 0.24f, h * 0.28f), Size(w * 0.52f, h * 0.44f), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(SkyWaveAccent, 135f, 90f, false, Offset(w * 0.16f, h * 0.21f), Size(w * 0.68f, h * 0.58f), style = Stroke(stroke, cap = StrokeCap.Round))

                    drawArc(GoldWaveAccent, -40f, 80f, false, Offset(w * 0.24f, h * 0.28f), Size(w * 0.52f, h * 0.44f), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(SkyWaveAccent, -45f, 90f, false, Offset(w * 0.16f, h * 0.21f), Size(w * 0.68f, h * 0.58f), style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Text("₹", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(Modifier.height(20.dp))
            Text("Smart Alert", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(4.dp))
            Text("Instant UPI Voice Soundbox", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun SmartAlertMainContainer(
    splashFinished: Boolean,
    palette: AppUiPalette,
    onThemeModeChange: (String) -> Unit,
    onPlayTest: () -> Unit,
    onPlayChimeOnly: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var settingsSubPage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = selectedTab == 3 && settingsSubPage != null) {
        settingsSubPage = null
    }

    var isPermissionOk by remember { mutableStateOf(checkListenerPermission(context)) }
    var isBatteryOk by remember { mutableStateOf(checkBatteryUnrestricted(context)) }
    var manualReviewSheet by remember { mutableStateOf(false) }

    var historyList by remember { mutableStateOf(loadTxnRecords(prefs)) }
    var masterOn by remember { mutableStateOf(prefs.getBoolean("master_enabled", true)) }
    var sharedLedgerFilter by remember { mutableStateOf("today") }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isPermissionOk = checkListenerPermission(context)
                isBatteryOk = checkBatteryUnrestricted(context)
                historyList = loadTxnRecords(prefs)
                masterOn = prefs.getBoolean("master_enabled", true)
                if (isPermissionOk && isBatteryOk) {
                    manualReviewSheet = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val showPermissionGate = splashFinished && (!isPermissionOk || !isBatteryOk || manualReviewSheet)

    if (showPermissionGate) {
        Dialog(
            onDismissRequest = {
                if (isPermissionOk && isBatteryOk) manualReviewSheet = false
            },
            properties = DialogProperties(
                dismissOnBackPress = isPermissionOk && isBatteryOk,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                    color = palette.cardBg,
                    tonalElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(palette.borderColor)
                                .align(Alignment.CenterHorizontally)
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFEEF2FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = SapphireAvatar, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Required App Permissions", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                                Text("Grant both permissions below to continue", fontSize = 11.sp, color = palette.textSecondary)
                            }
                            if (isPermissionOk && isBatteryOk) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(palette.elevatedBg)
                                        .clickable { manualReviewSheet = false },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        val row1Shape = RoundedCornerShape(18.dp)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(row1Shape)
                                .clickable {
                                    if (isPermissionOk) {
                                        Toast.makeText(context, "Notification Access is already Allowed ✓", Toast.LENGTH_SHORT).show()
                                    } else {
                                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                    }
                                },
                            color = if (isPermissionOk) palette.pillBg else palette.elevatedBg,
                            shape = row1Shape,
                            border = BorderStroke(1.5.dp, if (isPermissionOk) SapphireAvatar else palette.borderColor)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFE0E7FF)), contentAlignment = Alignment.Center) {
                                    if (isPermissionOk) Text("✓", color = SapphireAvatar, fontWeight = FontWeight.ExtraBold)
                                    else Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = SapphireAvatar, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("1. Notification Listener Access", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                                    Text("Reads PhonePe, GPay, Paytm & Bank SMS alerts", fontSize = 10.sp, color = palette.textSecondary)
                                }
                                Surface(
                                    color = if (isPermissionOk) Color(0xFFE0E7FF) else SapphireAvatar,
                                    shape = RoundedCornerShape(10.dp),
                                    tonalElevation = 0.dp
                                ) {
                                    Text(
                                        if (isPermissionOk) "Allowed ✓" else "Allow",
                                        color = if (isPermissionOk) SapphireAvatar else Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        val row2Shape = RoundedCornerShape(18.dp)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(row2Shape)
                                .clickable {
                                    if (isBatteryOk) {
                                        Toast.makeText(context, "Battery Optimization is already Unrestricted ✓", Toast.LENGTH_SHORT).show()
                                    } else {
                                        try {
                                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                        }
                                    }
                                },
                            color = if (isBatteryOk) palette.pillBg else palette.elevatedBg,
                            shape = row2Shape,
                            border = BorderStroke(1.5.dp, if (isBatteryOk) SapphireAvatar else palette.borderColor)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFFEF3C7)), contentAlignment = Alignment.Center) {
                                    if (isBatteryOk) Text("✓", color = Color(0xFFB45309), fontWeight = FontWeight.ExtraBold)
                                    else Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("2. Unrestricted Background Battery", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                                    Text("Keeps voice alerts active when screen is locked", fontSize = 10.sp, color = palette.textSecondary)
                                }
                                Surface(
                                    color = if (isBatteryOk) Color(0xFFE0E7FF) else SapphireAvatar,
                                    shape = RoundedCornerShape(10.dp),
                                    tonalElevation = 0.dp
                                ) {
                                    Text(
                                        if (isBatteryOk) "Allowed ✓" else "Allow",
                                        color = if (isBatteryOk) SapphireAvatar else Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        val bothReady = isPermissionOk && isBatteryOk
                        Button(
                            onClick = {
                                if (bothReady) {
                                    manualReviewSheet = false
                                } else {
                                    Toast.makeText(context, "Please allow both permissions above to continue", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = primaryActionButtonColors(bothReady),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                if (bothReady) "Continue to Smart Alert →" else "Grant Both Permissions to Continue",
                                color = if (bothReady) Color.White else Color(0xFFE2E8F0),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Color(0xFFE0E7FF)), contentAlignment = Alignment.Center) {
                                Text("✓", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = SapphireAvatar)
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("100% Secure • Made in India", fontSize = 11.sp, color = palette.textSecondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.canvasBg)) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedTab) {
                0 -> HomeScreen(
                    palette = palette,
                    isPermissionOk = isPermissionOk && isBatteryOk,
                    masterOn = masterOn,
                    allTxns = historyList,
                    onTestClick = onPlayTest,
                    onOpenPermissions = { manualReviewSheet = true },
                    onViewAll = { filterId ->
                        sharedLedgerFilter = filterId
                        selectedTab = 1
                    }
                )
                1 -> LedgerScreen(
                    palette = palette,
                    allTxns = historyList,
                    initialFilter = sharedLedgerFilter
                )
                2 -> MyQrScreen(palette = palette, prefs = prefs)
                3 -> SettingsContainer(
                    palette = palette,
                    onThemeModeChange = onThemeModeChange,
                    prefs = prefs,
                    subPage = settingsSubPage,
                    onNavigateSubPage = { settingsSubPage = it },
                    masterOn = masterOn,
                    isPermissionOk = isPermissionOk,
                    isBatteryOk = isBatteryOk,
                    onMasterToggle = {
                        masterOn = it
                        prefs.edit().putBoolean("master_enabled", it).apply()
                    },
                    onOpenPermissionGate = { manualReviewSheet = true },
                    onPlayChimeOnly = onPlayChimeOnly,
                    onTestVoice = onPlayTest
                )
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = palette.navBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, palette.borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val navItems = listOf(
                    Triple("Home", Icons.Rounded.Home, 0),
                    Triple("Ledger", Icons.Rounded.ReceiptLong, 1),
                    Triple("My QR", Icons.Rounded.QrCode2, 2),
                    Triple("Settings", Icons.Rounded.Tune, 3)
                )
                navItems.forEach { (label, icon, idx) ->
                    val active = selectedTab == idx
                    val pillShape = RoundedCornerShape(16.dp)
                    if (active) {
                        Surface(
                            modifier = Modifier
                                .clip(pillShape)
                                .clickable {
                                    selectedTab = idx
                                    settingsSubPage = null
                                },
                            color = palette.pillSelectedBg,
                            shape = pillShape,
                            tonalElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = label,
                                    tint = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    label,
                                    color = if (palette.isDark) Color.White else SapphireAvatar,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .clickable {
                                    selectedTab = idx
                                    settingsSubPage = null
                                }
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = label, tint = palette.textSecondary, modifier = Modifier.size(21.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    palette: AppUiPalette,
    isPermissionOk: Boolean,
    masterOn: Boolean,
    allTxns: List<TxnRecord>,
    onTestClick: () -> Unit,
    onOpenPermissions: () -> Unit,
    onViewAll: (String) -> Unit
) {
    var amountFilterId by remember { mutableStateOf("today") }
    var showFilterSheet by remember { mutableStateOf(false) }

    val activeMeta = DASHBOARD_FILTERS.find { it.id == amountFilterId } ?: DASHBOARD_FILTERS[0]
    val filteredCardTxns = remember(allTxns, amountFilterId) { filterRecordsByPeriod(allTxns, amountFilterId, null, null) }
    val cardTotal = filteredCardTxns.sumOf { it.amount }

    val infiniteTransition = rememberInfiniteTransition(label = "badgePulse")
    val badgeScale by infiniteTransition.animateFloat(
        initialValue = 0.92f, targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse), label = "pulseScale"
    )

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = palette.cardBg,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            CleanFilterBottomSheet(
                palette = palette,
                title = "Select Summary Period",
                options = DASHBOARD_FILTERS,
                selectedId = amountFilterId,
                onSelect = {
                    amountFilterId = it
                    showFilterSheet = false
                },
                onClose = { showFilterSheet = false }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 86.dp)
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(DeepRoyalIndigo, Color(0xFF282466), Color(0xFF312E81))
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Smart Alert", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Instant UPI Voice Ledger", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                        }

                        val isLive = isPermissionOk && masterOn
                        Surface(
                            color = if (isLive) Color.White.copy(alpha = 0.15f) else Color(0xFFEF4444).copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (isLive) Color.White.copy(alpha = 0.35f) else Color(0xFFF87171).copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .scale(if (isLive) badgeScale else 1f)
                                        .clip(CircleShape)
                                        .background(if (isLive) Color(0xFF34D399) else Color(0xFFF87171))
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (!isPermissionOk) "SETUP" else if (masterOn) "LIVE" else "MUTED",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(top = 84.dp, start = 18.dp, end = 18.dp)
                        .fillMaxWidth()
                ) {
                    Surface(
                        modifier = Modifier
                            .padding(top = 32.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        color = palette.cardBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, palette.borderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 42.dp, start = 20.dp, end = 20.dp, bottom = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val pillShape = RoundedCornerShape(10.dp)
                            Surface(
                                modifier = Modifier.clip(pillShape).clickable { showFilterSheet = true },
                                color = palette.pillBg,
                                shape = pillShape,
                                tonalElevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        activeMeta.cardHeading,
                                        color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.1.sp
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            val wholePart = String.format(Locale.US, "%,d", cardTotal.toInt())
                            val decimalPart = String.format(Locale.US, ".%02d", ((cardTotal - cardTotal.toInt()) * 100).toInt())

                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = Color(0xFF059669), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)) {
                                        append("₹ ")
                                    }
                                    withStyle(SpanStyle(color = palette.textPrimary, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)) {
                                        append(wholePart)
                                    }
                                    withStyle(SpanStyle(color = palette.textSecondary, fontSize = 24.sp, fontWeight = FontWeight.Bold)) {
                                        append(decimalPart)
                                    }
                                }
                            )

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.elevatedBg)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE0E7FF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.SouthWest, contentDescription = null, tint = SapphireAvatar, modifier = Modifier.size(14.dp))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${filteredCardTxns.size} Payments ${activeMeta.suffix}",
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    listOf(8.dp, 14.dp, 10.dp, 16.dp, 9.dp).forEachIndexed { i, barH ->
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(barH)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(if (i % 2 == 0) SkyWaveAccent else SapphireAvatar)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.size(64.dp).align(Alignment.TopCenter),
                        shape = CircleShape,
                        color = palette.cardBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.5.dp, palette.borderColor)
                    ) {
                        Box(
                            modifier = Modifier.padding(6.dp).clip(CircleShape).background(palette.pillBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(12.dp, 22.dp, 15.dp, 26.dp, 13.dp).forEachIndexed { idx, h ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.5.dp)
                                            .height(h)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (idx % 2 == 0) SkyWaveAccent else SapphireAvatar)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val tileShape = RoundedCornerShape(22.dp)
                Surface(
                    modifier = Modifier.weight(1f).clip(tileShape).clickable { onTestClick() },
                    shape = tileShape,
                    color = palette.cardBg,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFEEF2FF)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = SapphireAvatar, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Test Audio", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
                        Text("Play ₹500 alert", fontSize = 11.sp, color = palette.textSecondary)
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f).clip(tileShape).clickable { onOpenPermissions() },
                    shape = tileShape,
                    color = palette.cardBg,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFECFDF5)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Permissions", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
                        Text(
                            if (isPermissionOk) "All Granted ✓" else "Action needed",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPermissionOk) Color(0xFF059669) else Color(0xFFD97706)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Payments", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary, modifier = Modifier.weight(1f))
                Text(
                    "See All",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onViewAll(amountFilterId) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (allTxns.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp).fillMaxWidth(),
                    color = palette.cardBg,
                    tonalElevation = 0.dp,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("No alert notifications detected yet", color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else {
            items(allTxns.take(5)) { txn ->
                TxnItemCard(txn, palette)
            }
        }
    }
}

@Composable
fun TxnItemCard(txn: TxnRecord, palette: AppUiPalette) {
    val accentColor = when {
        txn.source.contains("PhonePe", true) -> Color(0xFF5F259F)
        txn.source.contains("Google", true) -> Color(0xFF1A73E8)
        txn.source.contains("Paytm", true) -> Color(0xFF00BAF2)
        else -> SapphireAvatar
    }
    Surface(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp).fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.cardBg,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, palette.borderColor)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(txn.source.take(1).uppercase(), color = accentColor, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(txn.source, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
                Text(txn.timeText, fontSize = 11.sp, color = palette.textSecondary)
            }
            Text("+ ₹${String.format(Locale.US, "%.2f", txn.amount)}", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Color(0xFF059669))
        }
    }
}

@Composable
fun CleanFilterBottomSheet(
    palette: AppUiPalette,
    title: String,
    options: List<DateFilterMeta>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(32.dp))
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = palette.textPrimary, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
        }

        options.forEach { f ->
            val sel = f.id == selectedId
            val rowShape = RoundedCornerShape(16.dp)
            Surface(
                modifier = Modifier.fillMaxWidth().clip(rowShape).clickable { onSelect(f.id) },
                color = if (sel) palette.pillSelectedBg else palette.elevatedBg,
                shape = rowShape,
                tonalElevation = 0.dp,
                border = BorderStroke(1.5.dp, if (sel) SapphireAvatar else palette.borderColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(f.label, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
                        Text(f.sub, fontSize = 11.sp, color = palette.textSecondary)
                    }
                    if (sel) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(SapphireAvatar), contentAlignment = Alignment.Center) {
                            Text("✓", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    } else {
                        Text("›", color = palette.textSecondary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(Color(0xFFE0E7FF)), contentAlignment = Alignment.Center) {
                Text("✓", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = SapphireAvatar)
            }
            Spacer(Modifier.width(6.dp))
            Text("100% Secure • Made in India", fontSize = 11.sp, color = palette.textSecondary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(palette: AppUiPalette, allTxns: List<TxnRecord>, initialFilter: String) {
    var activeFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showRangeBottomSheet by remember { mutableStateOf(false) }
    var startRangeMs by remember { mutableStateOf<Long?>(null) }
    var endRangeMs by remember { mutableStateOf<Long?>(null) }

    val filteredTxns = remember(allTxns, activeFilter, startRangeMs, endRangeMs) {
        filterRecordsByPeriod(allTxns, activeFilter, startRangeMs, endRangeMs)
    }
    val filteredSum = filteredTxns.sumOf { it.amount }

    val activeLabel = if (activeFilter == "custom_range" && startRangeMs != null && endRangeMs != null) {
        val fmt = SimpleDateFormat("dd MMM", Locale.US)
        "${fmt.format(Date(startRangeMs!!))} – ${fmt.format(Date(endRangeMs!!))}"
    } else {
        LEDGER_FILTERS.find { it.id == activeFilter }?.label ?: "Today"
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = palette.cardBg,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            CleanFilterBottomSheet(
                palette = palette,
                title = "Filter Ledger History",
                options = LEDGER_FILTERS,
                selectedId = activeFilter,
                onSelect = { chosen ->
                    showFilterSheet = false
                    if (chosen == "custom_range") showRangeBottomSheet = true else activeFilter = chosen
                },
                onClose = { showFilterSheet = false }
            )
        }
    }

    if (showRangeBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRangeBottomSheet = false },
            containerColor = palette.cardBg,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            CustomCalendarRangeSheet(
                palette = palette,
                initialStartMs = startRangeMs,
                initialEndMs = endRangeMs,
                onApply = { sMs, eMs ->
                    startRangeMs = sMs
                    endRangeMs = eMs
                    activeFilter = "custom_range"
                    showRangeBottomSheet = false
                },
                onClose = { showRangeBottomSheet = false }
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(palette.cardBg).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Ledger History", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                Text(
                    "${filteredTxns.size} payments • ₹${String.format(Locale.US, "%,.2f", filteredSum)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF059669)
                )
            }

            val btnShape = RoundedCornerShape(12.dp)
            Surface(
                modifier = Modifier.clip(btnShape).clickable { showFilterSheet = true },
                color = palette.pillBg,
                shape = btnShape,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, palette.borderColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeLabel, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (filteredTxns.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No transactions found for $activeLabel", color = palette.textSecondary, fontSize = 13.sp)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 86.dp)) {
                items(filteredTxns) { TxnItemCard(it, palette) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyQrScreen(palette: AppUiPalette, prefs: android.content.SharedPreferences) {
    val context = LocalContext.current
    var shopName by remember { mutableStateOf(prefs.getString("merchant_name", "Sri Balaji General Store") ?: "Sri Balaji General Store") }
    var upiId by remember { mutableStateOf(prefs.getString("merchant_upi", "balajistore@ybl") ?: "balajistore@ybl") }
    var showEditSheet by remember { mutableStateOf(false) }

    if (showEditSheet) {
        var tempShop by remember { mutableStateOf(shopName) }
        var tempUpi by remember { mutableStateOf(upiId) }
        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            containerColor = palette.cardBg,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Edit Merchant QR Details", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                OutlinedTextField(
                    value = tempShop,
                    onValueChange = { tempShop = it },
                    label = { Text("Shop / Merchant Name") },
                    colors = themedTextFieldColors(palette),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = tempUpi,
                    onValueChange = { tempUpi = it },
                    label = { Text("UPI ID (e.g. name@ybl)") },
                    colors = themedTextFieldColors(palette),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = {
                        shopName = tempShop.ifBlank { shopName }
                        upiId = tempUpi.ifBlank { upiId }
                        prefs.edit().putString("merchant_name", shopName).putString("merchant_upi", upiId).apply()
                        showEditSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = primaryActionButtonColors(true),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Save QR Details", color = Color.White, fontWeight = FontWeight.ExtraBold) }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 86.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().background(palette.cardBg).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Merchant Payment QR", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                    Text("Show QR to receive instant voice alerts", fontSize = 11.sp, color = palette.textSecondary)
                }
                val editShape = RoundedCornerShape(12.dp)
                Surface(
                    modifier = Modifier.clip(editShape).clickable { showEditSheet = true },
                    color = palette.pillBg,
                    shape = editShape,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Text(
                        "Edit QR",
                        color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = palette.cardBg,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(color = palette.pillBg, shape = RoundedCornerShape(50), tonalElevation = 0.dp) {
                            Text(
                                "ALL UPI APPS ACCEPTED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        Text(shopName, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = palette.textPrimary)
                        Text(upiId, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)

                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White)
                                .border(2.dp, Color(0xFFE0E7FF), RoundedCornerShape(24.dp))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val u = size.width / 10f
                                val dark = DeepRoyalIndigo
                                drawRect(dark, Offset(0f, 0f), Size(u * 2.8f, u * 2.8f), style = Stroke(u * 0.45f))
                                drawRect(dark, Offset(u * 0.75f, u * 0.75f), Size(u * 1.3f, u * 1.3f))

                                drawRect(dark, Offset(u * 7.2f, 0f), Size(u * 2.8f, u * 2.8f), style = Stroke(u * 0.45f))
                                drawRect(dark, Offset(u * 7.95f, u * 0.75f), Size(u * 1.3f, u * 1.3f))

                                drawRect(dark, Offset(0f, u * 7.2f), Size(u * 2.8f, u * 2.8f), style = Stroke(u * 0.45f))
                                drawRect(dark, Offset(u * 0.75f, u * 7.95f), Size(u * 1.3f, u * 1.3f))

                                val dots = listOf(
                                    4 to 0, 5 to 1, 4 to 2, 6 to 2, 0 to 4, 2 to 4, 7 to 4, 9 to 4,
                                    1 to 5, 8 to 5, 4 to 7, 6 to 7, 5 to 8, 7 to 8, 9 to 8, 4 to 9, 8 to 9
                                )
                                dots.forEach { (gx, gy) ->
                                    drawRect(dark, Offset(gx * u, gy * u), Size(u * 0.75f, u * 0.75f))
                                }
                            }

                            Box(
                                modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0xFFEEF2FF)).border(2.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("₹", color = SapphireAvatar, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("PhonePe", "GPay", "Paytm", "BHIM").forEach { app ->
                                Surface(color = palette.elevatedBg, shape = RoundedCornerShape(8.dp), tonalElevation = 0.dp) {
                                    Text(app, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("UPI ID", upiId))
                            Toast.makeText(context, "Copied: $upiId", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, if (palette.isDark) Color(0xFF818CF8) else SapphireAvatar)
                    ) { Text("Copy UPI ID", fontWeight = FontWeight.ExtraBold, color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar, fontSize = 12.sp) }

                    Button(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Pay $shopName via UPI: $upiId")
                            }
                            context.startActivity(Intent.createChooser(share, "Share QR Details"))
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = primaryActionButtonColors(true),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Share QR", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
fun AlignedSubPageTopBar(palette: AppUiPalette, title: String, subtitle: String, onBack: () -> Unit, trailingAction: (@Composable () -> Unit)? = null) {
    Surface(
        color = palette.cardBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.pillBg)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = palette.textPrimary, lineHeight = 20.sp)
                    Text(subtitle, fontSize = 11.sp, color = palette.textSecondary, lineHeight = 14.sp)
                }

                if (trailingAction != null) {
                    trailingAction()
                }
            }
            HorizontalDivider(color = palette.borderColor, thickness = 1.dp)
        }
    }
}

@Composable
fun SettingsContainer(
    palette: AppUiPalette,
    onThemeModeChange: (String) -> Unit,
    prefs: android.content.SharedPreferences,
    subPage: String?,
    onNavigateSubPage: (String?) -> Unit,
    masterOn: Boolean,
    isPermissionOk: Boolean,
    isBatteryOk: Boolean,
    onMasterToggle: (Boolean) -> Unit,
    onOpenPermissionGate: () -> Unit,
    onPlayChimeOnly: (String) -> Unit,
    onTestVoice: () -> Unit
) {
    when (subPage) {
        "sources" -> SourcesSubPage(palette = palette, prefs = prefs, onBack = { onNavigateSubPage(null) })
        "voice" -> VoiceStudioSubPage(palette = palette, prefs = prefs, onBack = { onNavigateSubPage(null) }, onTestVoice = onTestVoice)
        "team" -> TeamAlertsSubPage(palette = palette, prefs = prefs, onBack = { onNavigateSubPage(null) })
        else -> SettingsListHome(
            palette = palette,
            onThemeModeChange = onThemeModeChange,
            prefs = prefs,
            masterOn = masterOn,
            isPermissionOk = isPermissionOk,
            isBatteryOk = isBatteryOk,
            onMasterToggle = onMasterToggle,
            onNavigateSubPage = onNavigateSubPage,
            onOpenPermissionGate = onOpenPermissionGate,
            onPlayChimeOnly = onPlayChimeOnly
        )
    }
}

@Composable
fun AppIconBadge(drawable: Drawable?, fallbackLetter: String) {
    val bitmap = remember(drawable) {
        try {
            drawable?.toBitmap(width = 96, height = 96)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEEF2FF)),
            contentAlignment = Alignment.Center
        ) {
            Text(fallbackLetter, fontWeight = FontWeight.ExtraBold, color = SapphireAvatar, fontSize = 16.sp)
        }
    }
}

@Composable
fun SourcesSubPage(palette: AppUiPalette, prefs: android.content.SharedPreferences, onBack: () -> Unit) {
    val context = LocalContext.current
    var installedApps by remember { mutableStateOf(PaymentSources.getInstalledSources(context)) }
    val enabledMap = remember {
        mutableStateMapOf<String, Boolean>().apply {
            installedApps.forEach { put(it.source.packageName, prefs.getBoolean("src_${it.source.packageName}", true)) }
        }
    }
    val allSelected = installedApps.isNotEmpty() && installedApps.all { enabledMap[it.source.packageName] == true }

    Column(Modifier.fillMaxSize()) {
        AlignedSubPageTopBar(
            palette = palette,
            title = "Payment Apps & Sources",
            subtitle = "${installedApps.count { enabledMap[it.source.packageName] == true }} of ${installedApps.size} apps active",
            onBack = onBack,
            trailingAction = {
                val rescanShape = RoundedCornerShape(12.dp)
                Surface(
                    modifier = Modifier.clip(rescanShape).clickable {
                        installedApps = PaymentSources.getInstalledSources(context)
                        installedApps.forEach { enabledMap[it.source.packageName] = prefs.getBoolean("src_${it.source.packageName}", true) }
                    },
                    color = palette.pillBg,
                    shape = rescanShape,
                    tonalElevation = 0.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rescan", color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 86.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.pillBg,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Select All Payment Apps", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                            Text("Enable or disable voice alerts for all apps", fontSize = 11.sp, color = palette.textSecondary)
                        }
                        Switch(
                            checked = allSelected,
                            onCheckedChange = { target ->
                                val editor = prefs.edit()
                                installedApps.forEach { app ->
                                    enabledMap[app.source.packageName] = target
                                    editor.putBoolean("src_${app.source.packageName}", target)
                                }
                                editor.apply()
                            },
                            colors = themedSwitchColors(palette)
                        )
                    }
                }
            }

            items(installedApps) { item ->
                val pkg = item.source.packageName
                val isChecked = enabledMap[pkg] ?: true
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.cardBg,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIconBadge(drawable = item.appIcon, fallbackLetter = item.resolvedName.take(1))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.resolvedName, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
                            Text("${item.source.category} • $pkg", fontSize = 10.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(
                            checked = isChecked,
                            onCheckedChange = {
                                enabledMap[pkg] = it
                                prefs.edit().putBoolean("src_$pkg", it).apply()
                            },
                            colors = themedSwitchColors(palette)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceStudioSubPage(palette: AppUiPalette, prefs: android.content.SharedPreferences, onBack: () -> Unit, onTestVoice: () -> Unit) {
    var langMode by remember { mutableStateOf(prefs.getString("lang_mode", "te-IN") ?: "te-IN") }
    var showLangSheet by remember { mutableStateOf(false) }
    var templateMode by remember { mutableStateOf(prefs.getString("template_mode", "app") ?: "app") }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("voice_speed", 0.92f)) }
    var pitch by remember { mutableFloatStateOf(prefs.getFloat("voice_pitch", 1.02f)) }

    val activeLangObj = PaymentSources.SUPPORTED_LANGUAGES.find { it.code == langMode } ?: PaymentSources.SUPPORTED_LANGUAGES[0]
    val previewSentence = remember(langMode, templateMode) {
        HumanVoiceHelper.buildHumanPhrase(langMode, templateMode, "500", "PhonePe", "ఫోన్ పే లో")
    }

    if (showLangSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLangSheet = false },
            containerColor = palette.cardBg,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(32.dp))
                    Text("Select Your Language", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = palette.textPrimary, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable { showLangSheet = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PaymentSources.SUPPORTED_LANGUAGES) { lang ->
                        val sel = lang.code == langMode
                        val rowShape = RoundedCornerShape(16.dp)
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(rowShape).clickable {
                                langMode = lang.code
                                prefs.edit().putString("lang_mode", lang.code).apply()
                                showLangSheet = false
                            },
                            color = if (sel) palette.pillSelectedBg else palette.elevatedBg,
                            shape = rowShape,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.5.dp, if (sel) SapphireAvatar else palette.borderColor)
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFE0E7FF)), contentAlignment = Alignment.Center) {
                                    Text(langBadgeFor(lang.code), color = SapphireAvatar, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(lang.nativeName, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
                                    Text(lang.englishName, fontSize = 11.sp, color = palette.textSecondary)
                                }
                                if (sel) {
                                    Box(Modifier.size(24.dp).clip(CircleShape).background(SapphireAvatar), contentAlignment = Alignment.Center) {
                                        Text("✓", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        AlignedSubPageTopBar(
            palette = palette,
            title = "Voice & Language Studio",
            subtitle = "Select language, phrase style, speed & pitch",
            onBack = onBack
        )

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.cardBg,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, palette.borderColor)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Announcement Language", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                    val langCardShape = RoundedCornerShape(16.dp)
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(langCardShape).clickable { showLangSheet = true },
                        color = palette.elevatedBg,
                        shape = langCardShape,
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.5.dp, palette.borderColor)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFE0E7FF)), contentAlignment = Alignment.Center) {
                                Text(langBadgeFor(activeLangObj.code), color = SapphireAvatar, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(activeLangObj.nativeName, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                                Text("${activeLangObj.englishName} • Tap to change", fontSize = 10.sp, color = palette.textSecondary)
                            }
                            Surface(color = palette.pillBg, shape = RoundedCornerShape(8.dp), tonalElevation = 0.dp) {
                                Text("Change", color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                    }

                    Text("Speech Phrase Format", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("short" to "Amount Only", "app" to "With App Name").forEach { (id, label) ->
                            val active = templateMode == id
                            val chipShape = RoundedCornerShape(12.dp)
                            Surface(
                                modifier = Modifier.weight(1f).clip(chipShape).clickable {
                                    templateMode = id
                                    prefs.edit().putString("template_mode", id).apply()
                                },
                                color = if (active) palette.pillSelectedBg else palette.elevatedBg,
                                shape = chipShape,
                                tonalElevation = 0.dp,
                                border = BorderStroke(1.5.dp, if (active) SapphireAvatar else palette.borderColor)
                            ) {
                                Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (active) palette.pillSelectedText else palette.textSecondary)
                                }
                            }
                        }
                    }

                    Surface(
                        color = palette.elevatedBg,
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("LIVE SPEECH PREVIEW (${activeLangObj.englishName.uppercase()})", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                            Spacer(Modifier.height(4.dp))
                            Text("\"$previewSentence\"", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Speed: ${String.format(Locale.US, "%.2fx", speed)}", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                            Slider(value = speed, onValueChange = { speed = it; prefs.edit().putFloat("voice_speed", it).apply() }, valueRange = 0.7f..1.35f)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Pitch: ${String.format(Locale.US, "%.2f", pitch)}", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                            Slider(value = pitch, onValueChange = { pitch = it; prefs.edit().putFloat("voice_pitch", it).apply() }, valueRange = 0.8f..1.3f)
                        }
                    }

                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = primaryActionButtonColors(true),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Current Voice Configuration", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun TeamAlertsSubPage(palette: AppUiPalette, prefs: android.content.SharedPreferences, onBack: () -> Unit) {
    val members = remember {
        mutableStateListOf<TeamMember>().apply {
            val saved = prefs.getString("team_members_raw", "Suresh (Counter 1)|+91 98480 12345|1") ?: ""
            saved.lines().filter { it.contains("|") }.forEach { line ->
                val p = line.split("|")
                if (p.size >= 3) add(TeamMember(p[0], p[1], p[2] == "1"))
            }
        }
    }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }

    fun persistMembers() {
        val raw = members.joinToString("\n") { "${it.name}|${it.phone}|${if (it.active) "1" else "0"}" }
        prefs.edit().putString("team_members_raw", raw).apply()
    }

    Column(Modifier.fillMaxSize()) {
        AlignedSubPageTopBar(
            palette = palette,
            title = "Team & Staff Voice Alerts",
            subtitle = "Let cashiers hear payment alerts when you're away",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 86.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    color = palette.pillBg,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("How Team Alerts Work", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Add your shop cashier or partner's number so incoming UPI payment alerts also speak on their phone without sharing your bank login.",
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            itemsIndexed(members) { idx, m ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.cardBg,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFE0E7FF)), contentAlignment = Alignment.Center) {
                            Text("${idx + 1}", color = SapphireAvatar, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                            Text("${m.phone} • Staff Voice Alerts", fontSize = 11.sp, color = palette.textSecondary)
                        }
                        Switch(
                            checked = m.active,
                            onCheckedChange = {
                                members[idx] = m.copy(active = it)
                                persistMembers()
                            },
                            colors = themedSwitchColors(palette)
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cardBg,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, palette.borderColor)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add New Staff / Partner", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("Staff Name (e.g. Kiran - Counter 2)", fontSize = 12.sp) },
                            colors = themedTextFieldColors(palette),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = newPhone,
                            onValueChange = { newPhone = it },
                            placeholder = { Text("Mobile Number (+91 98XXX XXXXX)", fontSize = 12.sp) },
                            colors = themedTextFieldColors(palette),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                if (newName.isNotBlank() && newPhone.isNotBlank()) {
                                    members.add(TeamMember(newName.trim(), newPhone.trim(), true))
                                    persistMembers()
                                    newName = ""
                                    newPhone = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            colors = primaryActionButtonColors(true),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("+ Add Team Member", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsListHome(
    palette: AppUiPalette,
    onThemeModeChange: (String) -> Unit,
    prefs: android.content.SharedPreferences,
    masterOn: Boolean,
    isPermissionOk: Boolean,
    isBatteryOk: Boolean,
    onMasterToggle: (Boolean) -> Unit,
    onNavigateSubPage: (String) -> Unit,
    onOpenPermissionGate: () -> Unit,
    onPlayChimeOnly: (String) -> Unit
) {
    val context = LocalContext.current
    var forceMaxVol by remember { mutableStateOf(prefs.getBoolean("force_max_vol", true)) }
    var chimeType by remember { mutableStateOf(prefs.getString("chime_type", "coin") ?: "coin") }
    var perAppSounds by remember { mutableStateOf(prefs.getBoolean("per_app_sounds", true)) }
    var minAmount by remember { mutableIntStateOf(prefs.getInt("min_alert_amount", 0)) }
    var repeatCount by remember { mutableIntStateOf(prefs.getInt("repeat_count", 1)) }
    var verifiedSmsOnly by remember { mutableStateOf(prefs.getBoolean("verified_sms_only", true)) }
    var autoResetEnabled by remember { mutableStateOf(prefs.getBoolean("auto_reset_enabled", true)) }
    var autoResetMode by remember { mutableStateOf(prefs.getString("auto_reset_mode", "default") ?: "default") }
    var customHour12 by remember { mutableIntStateOf(prefs.getInt("custom_reset_hour12", 6)) }
    var customMinute by remember { mutableIntStateOf(prefs.getInt("custom_reset_minute", 0)) }
    var customAmpm by remember { mutableStateOf(prefs.getString("custom_reset_ampm", "AM") ?: "AM") }

    var activeBottomSheet by remember { mutableStateOf<String?>(null) }
    var showTimeBottomSheet by remember { mutableStateOf(false) }

    val langCode = prefs.getString("lang_mode", "te-IN") ?: "te-IN"
    val activeLangObj = PaymentSources.SUPPORTED_LANGUAGES.find { it.code == langCode } ?: PaymentSources.SUPPORTED_LANGUAGES[0]
    val activeChimeObj = CHIME_OPTIONS.find { it.id == chimeType } ?: CHIME_OPTIONS[0]
    val formattedCustom = String.format(Locale.US, "%02d:%02d %s", customHour12, customMinute, customAmpm)
    val resetSummary = if (!autoResetEnabled) "Off" else if (autoResetMode == "default") "Default (12:00 AM)" else "Custom ($formattedCustom)"
    val themePillLabel = when (palette.themeMode) {
        "dark" -> "Dark"
        "light" -> "Light"
        else -> "Default"
    }

    if (showTimeBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTimeBottomSheet = false },
            containerColor = palette.cardBg,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            CustomShiftTimeSheet(
                palette = palette,
                initialHour = customHour12,
                initialMin = customMinute,
                initialAmpm = customAmpm,
                onConfirm = { h, m, ap ->
                    customHour12 = h
                    customMinute = m
                    customAmpm = ap
                    autoResetMode = "custom"
                    prefs.edit()
                        .putString("auto_reset_mode", "custom")
                        .putInt("custom_reset_hour12", h)
                        .putInt("custom_reset_minute", m)
                        .putString("custom_reset_ampm", ap)
                        .apply()
                    showTimeBottomSheet = false
                },
                onClose = { showTimeBottomSheet = false }
            )
        }
    }

    if (activeBottomSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeBottomSheet = null },
            containerColor = palette.cardBg,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            when (activeBottomSheet) {
                "theme" -> Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("App Theme", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                    listOf(
                        Triple("system", "Default (System)", "Follows your mobile light or dark theme"),
                        Triple("light", "Light Theme", "Clean light canvas with Royal Indigo accents"),
                        Triple("dark", "Dark Theme", "Low-glare dark mode for night & counter use")
                    ).forEach { (modeId, titleText, descText) ->
                        val sel = palette.themeMode == modeId
                        val optShape = RoundedCornerShape(16.dp)
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(optShape).clickable {
                                onThemeModeChange(modeId)
                            },
                            color = if (sel) palette.pillSelectedBg else palette.elevatedBg,
                            shape = optShape,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.5.dp, if (sel) SapphireAvatar else palette.borderColor)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFEEF2FF)), contentAlignment = Alignment.Center) {
                                    Icon(
                                        when (modeId) {
                                            "dark" -> Icons.Rounded.DarkMode
                                            "light" -> Icons.Rounded.LightMode
                                            else -> Icons.Rounded.PhoneAndroid
                                        },
                                        contentDescription = null,
                                        tint = SapphireAvatar,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(titleText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
                                    Text(descText, fontSize = 11.sp, color = palette.textSecondary)
                                }
                                if (sel) {
                                    Box(Modifier.size(24.dp).clip(CircleShape).background(SapphireAvatar), contentAlignment = Alignment.Center) {
                                        Text("✓", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                "chimes" -> Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Alert Chime & App Sounds", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                    Surface(
                        color = palette.pillBg,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.dp, palette.borderColor)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Different Sound Per App", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                                Text("PhonePe, GPay & Paytm play distinct tones", fontSize = 10.sp, color = palette.textSecondary)
                            }
                            Switch(
                                checked = perAppSounds,
                                onCheckedChange = { perAppSounds = it; prefs.edit().putBoolean("per_app_sounds", it).apply() },
                                colors = themedSwitchColors(palette)
                            )
                        }
                    }

                    CHIME_OPTIONS.forEach { c ->
                        val sel = chimeType == c.id
                        val optShape = RoundedCornerShape(14.dp)
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(optShape).clickable {
                                chimeType = c.id
                                prefs.edit().putString("chime_type", c.id).apply()
                                onPlayChimeOnly(c.id)
                            },
                            color = if (sel) palette.pillSelectedBg else palette.elevatedBg,
                            shape = optShape,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.5.dp, if (sel) SapphireAvatar else palette.borderColor)
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                                    Text(c.desc, fontSize = 10.sp, color = palette.textSecondary)
                                }
                                if (sel) {
                                    Box(Modifier.size(22.dp).clip(CircleShape).background(SapphireAvatar), contentAlignment = Alignment.Center) {
                                        Text("✓", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                "rules" -> Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Smart Filtering & Rules", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Minimum Amount to Announce", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        Text(if (minAmount == 0) "All Payments" else "₹$minAmount+ Only", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0, 10, 50, 100).forEach { amt ->
                            val sel = minAmount == amt
                            val amtShape = RoundedCornerShape(12.dp)
                            Surface(
                                modifier = Modifier.weight(1f).clip(amtShape).clickable {
                                    minAmount = amt
                                    prefs.edit().putInt("min_alert_amount", amt).apply()
                                },
                                color = if (sel) SapphireAvatar else palette.elevatedBg,
                                shape = amtShape,
                                tonalElevation = 0.dp
                            ) {
                                Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(if (amt == 0) "All" else "₹$amt+", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) Color.White else palette.textSecondary)
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Repeat Announcement", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                            Text("Speak payment twice in noisy shops", fontSize = 11.sp, color = palette.textSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2).forEach { c ->
                                val sel = repeatCount == c
                                val repShape = RoundedCornerShape(10.dp)
                                Surface(
                                    modifier = Modifier.clip(repShape).clickable { repeatCount = c; prefs.edit().putInt("repeat_count", c).apply() },
                                    color = if (sel) SapphireAvatar else palette.elevatedBg,
                                    shape = repShape,
                                    tonalElevation = 0.dp
                                ) {
                                    Text("${c}x", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) Color.White else palette.textSecondary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Verified Bank SMS Filter", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                            Text("Only 6-character sender IDs (e.g. VM-HDFCBK)", fontSize = 11.sp, color = palette.textSecondary)
                        }
                        Switch(
                            checked = verifiedSmsOnly,
                            onCheckedChange = { verifiedSmsOnly = it; prefs.edit().putBoolean("verified_sms_only", it).apply() },
                            colors = themedSwitchColors(palette)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                "reset" -> Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Daily Counter Reset", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Auto-Reset Daily Total", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                            Text("Schedule: $resetSummary", fontSize = 11.sp, color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar, fontWeight = FontWeight.Bold)
                        }
                        Switch(
                            checked = autoResetEnabled,
                            onCheckedChange = { autoResetEnabled = it; prefs.edit().putBoolean("auto_reset_enabled", it).apply() },
                            colors = themedSwitchColors(palette)
                        )
                    }
                    if (autoResetEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            val optShape = RoundedCornerShape(12.dp)
                            Surface(
                                modifier = Modifier.weight(1f).clip(optShape).clickable {
                                    autoResetMode = "default"
                                    prefs.edit().putString("auto_reset_mode", "default").apply()
                                },
                                color = if (autoResetMode == "default") SapphireAvatar else palette.elevatedBg,
                                shape = optShape,
                                tonalElevation = 0.dp
                            ) {
                                Box(Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                    Text("Default (12:00 AM)", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (autoResetMode == "default") Color.White else palette.textSecondary)
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f).clip(optShape).clickable {
                                    activeBottomSheet = null
                                    showTimeBottomSheet = true
                                },
                                color = if (autoResetMode == "custom") SapphireAvatar else palette.elevatedBg,
                                shape = optShape,
                                tonalElevation = 0.dp
                            ) {
                                Box(Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                    Text(if (autoResetMode == "custom") "Custom ($formattedCustom)" else "Custom Time", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (autoResetMode == "custom") Color.White else palette.textSecondary)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                "support" -> Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Contact Support", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                    val mailShape = RoundedCornerShape(16.dp)
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(mailShape).clickable {
                            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@smartalert.in"))
                            context.startActivity(Intent.createChooser(mail, "Email Support"))
                        },
                        color = palette.elevatedBg,
                        shape = mailShape,
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.dp, palette.borderColor)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFE0E7FF)), contentAlignment = Alignment.Center) {
                                Text("✉", color = SapphireAvatar, fontWeight = FontWeight.ExtraBold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Email Support", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
                                Text("support@smartalert.in", fontSize = 11.sp, color = palette.textSecondary)
                            }
                            Text("→", fontWeight = FontWeight.ExtraBold, color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                "refer" -> Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Refer a Merchant Friend", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                    Surface(
                        color = palette.pillBg,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.dp, palette.borderColor)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("YOUR INVITE CODE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                                Text("SMARTALERT25", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar)
                            }
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Code", "SMARTALERT25"))
                                    Toast.makeText(context, "Code SMARTALERT25 copied!", Toast.LENGTH_SHORT).show()
                                },
                                colors = primaryActionButtonColors(true),
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Copy Code", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                        }
                    }
                    Button(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Try Smart Alert UPI Soundbox App! Use invite code SMARTALERT25.")
                            }
                            context.startActivity(Intent.createChooser(share, "Share Smart Alert"))
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        colors = primaryActionButtonColors(true),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Share Invite Link", color = Color.White, fontWeight = FontWeight.ExtraBold) }
                    Spacer(Modifier.height(10.dp))
                }

                else -> Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Privacy & Data Security", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                    Text("• Zero Server Upload: Payment notifications and SMS alerts are read locally on your phone to speak amounts aloud.", fontSize = 12.sp, color = palette.textSecondary)
                    Text("• No Bank Passwords / PINs: Smart Alert never asks for UPI PIN, OTP, or bank login credentials.", fontSize = 12.sp, color = palette.textSecondary)
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 86.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().background(palette.cardBg).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Settings", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                    Text("Manage soundbox, apps, team & alerts", fontSize = 11.sp, color = palette.textSecondary)
                }
                Surface(color = palette.pillBg, shape = RoundedCornerShape(8.dp), tonalElevation = 0.dp) {
                    Text(
                        "Smart Alert",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Quick Master Speaker Card
        item {
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = DeepRoyalIndigo,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, if (palette.isDark) Color(0xFF312E81) else DeepRoyalIndigo)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Master Soundbox Speaker", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color.White)
                            Text(if (masterOn) "Active • Speaking incoming payments" else "Muted • Silent logging only", fontSize = 10.sp, color = Color.White.copy(alpha = 0.72f))
                        }
                        Switch(checked = masterOn, onCheckedChange = onMasterToggle, colors = themedSwitchColors(palette))
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Force 100% Max Volume", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                        Switch(
                            checked = forceMaxVol,
                            onCheckedChange = { forceMaxVol = it; prefs.edit().putBoolean("force_max_vol", it).apply() },
                            colors = themedSwitchColors(palette)
                        )
                    }
                }
            }
        }

        // Clean Settings List Group 1
        item {
            Text("SOUNDBOX & PAYMENT APPS", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = palette.textSecondary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(cardShape),
                shape = cardShape,
                color = palette.cardBg,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, palette.borderColor)
            ) {
                Column {
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFEEF2FF),
                        badgeContent = { Icon(Icons.Rounded.Apps, contentDescription = null, tint = SapphireAvatar, modifier = Modifier.size(19.dp)) },
                        title = "Payment Apps & Sources",
                        subtitle = "Choose which UPI & Bank apps trigger alerts",
                        pillText = "Apps",
                        onClick = { onNavigateSubPage("sources") }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFEDE9FE),
                        badgeContent = { Text(langBadgeFor(activeLangObj.code), color = Color(0xFF6D28D9), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) },
                        title = "Voice & Language Studio",
                        subtitle = "${activeLangObj.nativeName} • ${activeLangObj.englishName}",
                        pillText = activeLangObj.englishName,
                        onClick = { onNavigateSubPage("voice") }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFFEF3C7),
                        badgeContent = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(19.dp)) },
                        title = "Alert Chime & App Sounds",
                        subtitle = activeChimeObj.name,
                        pillText = activeChimeObj.name,
                        onClick = { activeBottomSheet = "chimes" }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFE0F2FE),
                        badgeContent = { Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(19.dp)) },
                        title = "Team & Staff Voice Alerts",
                        subtitle = "Share incoming payment alerts with counter staff",
                        pillText = "Team",
                        onClick = { onNavigateSubPage("team") }
                    )
                }
            }
        }

        // Clean Settings List Group 2
        item {
            Text("THEME, RULES & SCHEDULE", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = palette.textSecondary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(cardShape),
                shape = cardShape,
                color = palette.cardBg,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, palette.borderColor)
            ) {
                Column {
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFEEF2FF),
                        badgeContent = {
                            Icon(
                                when (palette.themeMode) {
                                    "dark" -> Icons.Rounded.DarkMode
                                    "light" -> Icons.Rounded.LightMode
                                    else -> Icons.Rounded.PhoneAndroid
                                },
                                contentDescription = null,
                                tint = SapphireAvatar,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        title = "App Theme",
                        subtitle = when (palette.themeMode) {
                            "dark" -> "Dark Theme active"
                            "light" -> "Light Theme active"
                            else -> "Default (${if (palette.isDark) "Dark" else "Light"} from phone)"
                        },
                        pillText = themePillLabel,
                        onClick = { activeBottomSheet = "theme" }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFE0E7FF),
                        badgeContent = { Icon(Icons.Rounded.FilterList, contentDescription = null, tint = SapphireAvatar, modifier = Modifier.size(19.dp)) },
                        title = "Smart Filtering & Rules",
                        subtitle = "Min: ${if (minAmount == 0) "All" else "₹$minAmount+"} • Repeat: ${repeatCount}x",
                        onClick = { activeBottomSheet = "rules" }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFFEF3C7),
                        badgeContent = { Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(19.dp)) },
                        title = "Daily Counter Reset",
                        subtitle = "Schedule: $resetSummary",
                        onClick = { activeBottomSheet = "reset" }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFECFDF5),
                        badgeContent = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(19.dp)) },
                        title = "System Permissions & Battery",
                        subtitle = if (isPermissionOk && isBatteryOk) "All permissions active" else "Tap to review permissions",
                        pillText = if (isPermissionOk && isBatteryOk) "Active" else "Check",
                        onClick = onOpenPermissionGate
                    )
                }
            }
        }

        // Clean Settings List Group 3
        item {
            Text("HELP, SUPPORT & COMMUNITY", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = palette.textSecondary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(cardShape),
                shape = cardShape,
                color = palette.cardBg,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, palette.borderColor)
            ) {
                Column {
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFE0F2FE),
                        badgeContent = { Text("?", color = Color(0xFF0284C7), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) },
                        title = "Contact Support",
                        subtitle = "Email & setup troubleshooting",
                        onClick = { activeBottomSheet = "support" }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFEDE9FE),
                        badgeContent = { Text("↗", color = Color(0xFF6D28D9), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) },
                        title = "Refer a Friend",
                        subtitle = "Share Smart Alert with shopkeepers",
                        pillText = "Share",
                        onClick = { activeBottomSheet = "refer" }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFFEF3C7),
                        badgeContent = { Text("★", color = Color(0xFFD97706), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) },
                        title = "Rate Us on Play Store",
                        subtitle = "Support our app with a quick review",
                        onClick = { Toast.makeText(context, "Thank you for rating Smart Alert 5 Stars!", Toast.LENGTH_SHORT).show() }
                    )
                    HorizontalDivider(color = palette.borderColor)
                    SettingsMenuRow(
                        palette = palette,
                        avatarBg = Color(0xFFEEF2FF),
                        badgeContent = { Icon(Icons.Rounded.Shield, contentDescription = null, tint = SapphireAvatar, modifier = Modifier.size(18.dp)) },
                        title = "Privacy Policy & Terms",
                        subtitle = "100% local on-device alert processing",
                        onClick = { activeBottomSheet = "privacy" }
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsMenuRow(
    palette: AppUiPalette,
    avatarBg: Color = Color(0xFFEEF2FF),
    badgeContent: @Composable () -> Unit,
    title: String,
    subtitle: String,
    pillText: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            badgeContent()
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
            Text(subtitle, fontSize = 10.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (pillText != null) {
            Surface(color = palette.pillBg, shape = RoundedCornerShape(8.dp), tonalElevation = 0.dp) {
                Text(
                    pillText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (palette.isDark) Color(0xFFC7D2FE) else SapphireAvatar,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textSecondary)
    }
}

@Composable
fun CustomCalendarRangeSheet(
    palette: AppUiPalette,
    initialStartMs: Long?,
    initialEndMs: Long?,
    onApply: (Long, Long) -> Unit,
    onClose: () -> Unit
) {
    val todayCal = remember { Calendar.getInstance() }
    var viewYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var viewMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }

    var startDayCal by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                if (initialStartMs != null) timeInMillis = initialStartMs
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
        )
    }
    var endDayCal by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                if (initialEndMs != null) timeInMillis = initialEndMs
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
        )
    }
    var pickingStage by remember { mutableStateOf("start") }

    val fmtFull = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val fmtMonthYear = remember { SimpleDateFormat("MMMM yyyy", Locale.US) }
    val monthHeaderCal = remember(viewYear, viewMonth) {
        Calendar.getInstance().apply { set(viewYear, viewMonth, 1) }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Select Date Range", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                Text("Tap start date, then tap end date", fontSize = 11.sp, color = palette.textSecondary)
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.textSecondary)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.weight(1f),
                color = palette.elevatedBg,
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 0.dp,
                border = BorderStroke(1.5.dp, if (pickingStage == "start") SapphireAvatar else palette.borderColor)
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text("FROM DATE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                    Text(fmtFull.format(startDayCal.time), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                color = palette.elevatedBg,
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 0.dp,
                border = BorderStroke(1.5.dp, if (pickingStage == "end") SapphireAvatar else palette.borderColor)
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text("TO DATE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                    Text(fmtFull.format(endDayCal.time), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.elevatedBg).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(palette.cardBg).clickable {
                    if (viewMonth == 0) { viewMonth = 11; viewYear-- } else viewMonth--
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = SapphireAvatar)
            }
            Text(fmtMonthYear.format(monthHeaderCal.time), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = palette.textPrimary)
            Box(
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(palette.cardBg).clickable {
                    if (viewMonth == 11) { viewMonth = 0; viewYear++ } else viewMonth++
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SapphireAvatar)
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { day ->
                Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
            }
        }

        val firstDayOfWeek = monthHeaderCal.get(Calendar.DAY_OF_WEEK) - 1
        val daysInMonth = monthHeaderCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalCells = ((firstDayOfWeek + daysInMonth + 6) / 7) * 7

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in 0 until (totalCells / 7)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val dayNum = (row * 7 + col) - firstDayOfWeek + 1
                        if (dayNum in 1..daysInMonth) {
                            val cellCal = Calendar.getInstance().apply {
                                set(viewYear, viewMonth, dayNum, 0, 0, 0); set(Calendar.MILLISECOND, 0)
                            }
                            val cellMs = cellCal.timeInMillis
                            val sMs = startDayCal.timeInMillis
                            val eMs = endDayCal.timeInMillis
                            val isEdge = cellMs == sMs || cellMs == eMs
                            val inRange = cellMs in (sMs + 1) until eMs

                            val bg = when {
                                isEdge -> SapphireAvatar
                                inRange -> palette.pillSelectedBg
                                else -> palette.elevatedBg
                            }
                            val fg = when {
                                isEdge -> Color.White
                                inRange -> palette.pillSelectedText
                                else -> palette.textPrimary
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .clickable {
                                        if (pickingStage == "start") {
                                            startDayCal = cellCal; endDayCal = cellCal; pickingStage = "end"
                                        } else {
                                            if (cellMs < startDayCal.timeInMillis) {
                                                endDayCal = startDayCal; startDayCal = cellCal
                                            } else endDayCal = cellCal
                                            pickingStage = "start"
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("$dayNum", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = fg)
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).height(36.dp))
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onApply(startDayCal.timeInMillis, endDayCal.timeInMillis) },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = primaryActionButtonColors(true),
            shape = RoundedCornerShape(14.dp)
        ) { Text("Apply Date Range", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun CustomShiftTimeSheet(
    palette: AppUiPalette,
    initialHour: Int,
    initialMin: Int,
    initialAmpm: String,
    onConfirm: (Int, Int, String) -> Unit,
    onClose: () -> Unit
) {
    var tempHour by remember { mutableIntStateOf(initialHour) }
    var tempMin by remember { mutableIntStateOf(initialMin) }
    var tempAmpm by remember { mutableStateOf(initialAmpm) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Set Daily Reset Time", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
                Text("Choose when today's counter resets to ₹0.00", fontSize = 11.sp, color = palette.textSecondary)
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.textSecondary)
            }
        }

        Surface(color = SapphireAvatar, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(String.format(Locale.US, "%02d", tempHour), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFC7D2FE))
                Text(" : ", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.6f))
                Text(String.format(Locale.US, "%02d", tempMin), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Spacer(Modifier.width(10.dp))
                Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Text(tempAmpm, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("QUICK SHIFT PRESETS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    Triple(12, 0, "AM") to "12:00 AM",
                    Triple(6, 0, "AM") to "06:00 AM",
                    Triple(9, 0, "AM") to "09:00 AM",
                    Triple(10, 0, "PM") to "10:00 PM"
                ).forEach { (preset, label) ->
                    val pShape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier.weight(1f).clip(pShape).clickable {
                            tempHour = preset.first; tempMin = preset.second; tempAmpm = preset.third
                        },
                        color = palette.elevatedBg,
                        shape = pShape,
                        tonalElevation = 0.dp
                    ) {
                        Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("SELECT HOUR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
            listOf(listOf(1, 2, 3, 4, 5, 6), listOf(7, 8, 9, 10, 11, 12)).forEach { rowHours ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    rowHours.forEach { h ->
                        val active = tempHour == h
                        val hShape = RoundedCornerShape(10.dp)
                        Surface(
                            modifier = Modifier.weight(1f).clip(hShape).clickable { tempHour = h },
                            color = if (active) SapphireAvatar else palette.elevatedBg,
                            shape = hShape,
                            tonalElevation = 0.dp
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(String.format(Locale.US, "%02d", h), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (active) Color.White else palette.textPrimary)
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("MINUTE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        val active = tempMin == m
                        val mShape = RoundedCornerShape(10.dp)
                        Surface(
                            modifier = Modifier.weight(1f).clip(mShape).clickable { tempMin = m },
                            color = if (active) SapphireAvatar else palette.elevatedBg,
                            shape = mShape,
                            tonalElevation = 0.dp
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(String.format(Locale.US, "%02d", m), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (active) Color.White else palette.textPrimary)
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(0.7f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PERIOD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("AM", "PM").forEach { ap ->
                        val active = tempAmpm == ap
                        val apShape = RoundedCornerShape(10.dp)
                        Surface(
                            modifier = Modifier.weight(1f).clip(apShape).clickable { tempAmpm = ap },
                            color = if (active) SapphireAvatar else palette.elevatedBg,
                            shape = apShape,
                            tonalElevation = 0.dp
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(ap, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (active) Color.White else palette.textPrimary)
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onConfirm(tempHour, tempMin, tempAmpm) },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = primaryActionButtonColors(true),
            shape = RoundedCornerShape(14.dp)
        ) { Text("Confirm Reset Time", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
        Spacer(Modifier.height(10.dp))
    }
}

fun checkListenerPermission(context: Context): Boolean {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
    return flat.split(":").any { ComponentName.unflattenFromString(it)?.packageName == context.packageName }
}

fun checkBatteryUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

fun loadTxnRecords(prefs: android.content.SharedPreferences): List<TxnRecord> {
    return (prefs.getString("history_log", "") ?: "")
        .split("\n")
        .filter { it.contains("|") }
        .mapNotNull {
            val p = it.split("|")
            when (p.size) {
                4 -> TxnRecord(p[0], p[1], p[2].toDoubleOrNull() ?: 0.0, p[3].toLongOrNull() ?: System.currentTimeMillis())
                3 -> TxnRecord(p[0], p[1], p[2].toDoubleOrNull() ?: 0.0, System.currentTimeMillis())
                else -> null
            }
        }
}

fun filterRecordsByPeriod(records: List<TxnRecord>, filterId: String, startMs: Long?, endMs: Long?): List<TxnRecord> {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
    val startOfToday = cal.timeInMillis
    val dayMs = 24L * 60 * 60 * 1000

    return when (filterId) {
        "today" -> records.filter { it.timestampMs >= startOfToday }
        "yesterday" -> records.filter { it.timestampMs in (startOfToday - dayMs) until startOfToday }
        "current_week" -> {
            val c = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            records.filter { it.timestampMs >= c.timeInMillis }
        }
        "last_week" -> {
            val c = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val thisWeekStart = c.timeInMillis
            records.filter { it.timestampMs in (thisWeekStart - 7 * dayMs) until thisWeekStart }
        }
        "current_month" -> {
            val c = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            records.filter { it.timestampMs >= c.timeInMillis }
        }
        "last_month" -> {
            val c = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val thisMonthStart = c.timeInMillis
            c.add(Calendar.MONTH, -1)
            records.filter { it.timestampMs in c.timeInMillis until thisMonthStart }
        }
        "custom_range" -> {
            if (startMs != null && endMs != null) records.filter { it.timestampMs in startMs..(endMs + dayMs - 1) } else records
        }
        else -> records
    }
}
