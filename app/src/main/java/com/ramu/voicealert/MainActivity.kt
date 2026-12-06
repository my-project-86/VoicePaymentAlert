package com.ramu.voicealert

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val PrimaryDarkIndigo = Color(0xFF1E1B4B)
val AccentNavy = Color(0xFF3730A3)
val LightSurfaceBg = Color(0xFFF4F5FA)
val EmeraldMint = Color(0xFF10B981)
val DarkCardBg = Color(0xFF13112E)

data class TxnRecord(
    val source: String,
    val timeText: String,
    val amount: Double,
    val timestampMs: Long
)

data class DateFilterMeta(
    val id: String,
    val label: String,
    val cardHeading: String,
    val suffix: String
)

val DASHBOARD_FILTERS = listOf(
    DateFilterMeta("today", "Today", "RECEIVED TODAY", "Today"),
    DateFilterMeta("yesterday", "Yesterday", "RECEIVED YESTERDAY", "Yesterday"),
    DateFilterMeta("current_week", "Current Week", "RECEIVED THIS WEEK", "This Week"),
    DateFilterMeta("last_week", "Last Week", "RECEIVED LAST WEEK", "Last Week"),
    DateFilterMeta("current_month", "Current Month", "RECEIVED THIS MONTH", "This Month"),
    DateFilterMeta("last_month", "Last Month", "RECEIVED LAST MONTH", "Last Month")
)

val LEDGER_FILTERS = DASHBOARD_FILTERS + listOf(
    DateFilterMeta("custom_range", "Custom Date Range", "CUSTOM RANGE", "")
)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = PrimaryDarkIndigo,
                    secondary = EmeraldMint,
                    background = LightSurfaceBg,
                    surface = Color.White
                )
            ) {
                SmartAlertApp(
                    onPlayTest = { playTestAudio() },
                    onPlayChimeOnly = { playChimeTone(it) }
                )
            }
        }
    }

    private fun playChimeTone(chimeType: String) {
        if (chimeType == "none") return
        val tone = when (chimeType) {
            "coin" -> ToneGenerator.TONE_PROP_BEEP2
            "soft" -> ToneGenerator.TONE_PROP_BEEP
            else -> ToneGenerator.TONE_PROP_ACK
        }
        ToneGenerator(AudioManager.STREAM_MUSIC, 100).startTone(tone, 300)
    }

    private fun playTestAudio() {
        val prefs = getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE)
        val langCode = prefs.getString("lang_mode", "te-IN") ?: "te-IN"
        val template = prefs.getString("template_mode", "app") ?: "app"
        val chimeType = prefs.getString("chime_type", "dingdong") ?: "dingdong"
        val speed = prefs.getFloat("voice_speed", 1.0f)
        val pitch = prefs.getFloat("voice_pitch", 1.0f)
        val repeatCount = prefs.getInt("repeat_count", 1)

        val msg = PaymentSources.buildSpeechPhrase(langCode, template, "500", "PhonePe", "ఫోన్ పే లో")
        val locale = if (langCode == "bilingual") Locale("te", "IN") else Locale.forLanguageTag(langCode)
        tts?.language = locale
        tts?.setSpeechRate(speed)
        tts?.setPitch(pitch)

        val speakTask = Runnable {
            tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "test")
            if (repeatCount == 2) {
                Handler(Looper.getMainLooper()).postDelayed({
                    tts?.speak(msg, TextToSpeech.QUEUE_ADD, null, "test_2")
                }, 2600)
            }
        }

        if (chimeType != "none") {
            playChimeTone(chimeType)
            Handler(Looper.getMainLooper()).postDelayed(speakTask, 350)
        } else {
            speakTask.run()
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

@Composable
fun SmartAlertApp(onPlayTest: () -> Unit, onPlayChimeOnly: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var isPermissionOk by remember { mutableStateOf(checkListenerPermission(context)) }
    var isBatteryOk by remember { mutableStateOf(checkBatteryUnrestricted(context)) }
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
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Scaffold(
        containerColor = LightSurfaceBg,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                val items = listOf(
                    Triple("Home", Icons.Rounded.Home, 0),
                    Triple("Ledger", Icons.Rounded.ReceiptLong, 1),
                    Triple("Sources", Icons.Rounded.Apps, 2),
                    Triple("Settings", Icons.Rounded.Tune, 3)
                )
                items.forEach { (label, icon, idx) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrimaryDarkIndigo,
                            selectedTextColor = PrimaryDarkIndigo,
                            indicatorColor = PrimaryDarkIndigo.copy(alpha = 0.1f)
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> HomeScreen(
                    isPermissionOk = isPermissionOk,
                    masterOn = masterOn,
                    allTxns = historyList,
                    onTestClick = onPlayTest,
                    onOpenPermission = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    onViewAll = { filterId ->
                        sharedLedgerFilter = filterId
                        selectedTab = 1
                    }
                )
                1 -> LedgerScreen(
                    allTxns = historyList,
                    initialFilter = sharedLedgerFilter
                )
                2 -> SourcesScreen(prefs)
                3 -> SettingsScreen(
                    prefs = prefs,
                    masterOn = masterOn,
                    isPermissionOk = isPermissionOk,
                    isBatteryOk = isBatteryOk,
                    onMasterToggle = {
                        masterOn = it
                        prefs.edit().putBoolean("master_enabled", it).apply()
                    },
                    onOpenPermission = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    onOpenBattery = {
                        try {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    },
                    onPlayChimeOnly = onPlayChimeOnly,
                    onTestVoice = onPlayTest
                )
            }
        }
    }
}

@Composable
fun LightBrandEmblem(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(66.dp),
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 6.dp,
        border = BorderStroke(1.5.dp, Color(0xFFE2E8F0))
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val strokeWidth = 2.2.dp.toPx()

                drawArc(
                    color = EmeraldMint,
                    startAngle = 140f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(w * 0.21f, h * 0.26f),
                    size = Size(w * 0.58f, h * 0.48f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = EmeraldMint,
                    startAngle = 135f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w * 0.12f, h * 0.18f),
                    size = Size(w * 0.76f, h * 0.64f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = EmeraldMint,
                    startAngle = -40f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(w * 0.21f, h * 0.26f),
                    size = Size(w * 0.58f, h * 0.48f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = EmeraldMint,
                    startAngle = -45f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w * 0.12f, h * 0.18f),
                    size = Size(w * 0.76f, h * 0.64f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Text(
                text = "₹",
                color = PrimaryDarkIndigo,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun HomeScreen(
    isPermissionOk: Boolean,
    masterOn: Boolean,
    allTxns: List<TxnRecord>,
    onTestClick: () -> Unit,
    onOpenPermission: () -> Unit,
    onViewAll: (String) -> Unit
) {
    var amountFilterId by remember { mutableStateOf("today") }
    var filterMenuExpanded by remember { mutableStateOf(false) }

    val activeMeta = DASHBOARD_FILTERS.find { it.id == amountFilterId } ?: DASHBOARD_FILTERS[0]
    val filteredCardTxns = remember(allTxns, amountFilterId) { filterRecordsByPeriod(allTxns, amountFilterId, null, null) }
    val cardTotal = filteredCardTxns.sumOf { it.amount }

    val infiniteTransition = rememberInfiniteTransition(label = "badgePulse")
    val badgeScale by infiniteTransition.animateFloat(
        initialValue = 0.92f, targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse), label = "pulseScale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF110E30), PrimaryDarkIndigo, AccentNavy)
                            )
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        drawCircle(
                            color = Color.White.copy(alpha = 0.045f),
                            radius = w * 0.42f,
                            center = Offset(w * 0.92f, h * 0.15f),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawCircle(
                            color = EmeraldMint.copy(alpha = 0.07f),
                            radius = w * 0.16f,
                            center = Offset(w * 0.92f, h * 0.15f)
                        )
                    }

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
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = EmeraldMint, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Smart Alert", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text("Instant UPI Voice Ledger", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                        }

                        val isLive = isPermissionOk && masterOn
                        Surface(
                            color = if (isLive) EmeraldMint.copy(alpha = 0.18f) else Color(0xFFEF4444).copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (isLive) EmeraldMint.copy(alpha = 0.5f) else Color(0xFFF87171).copy(alpha = 0.5f))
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
                                        .background(if (isLive) EmeraldMint else Color(0xFFF87171))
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
                    Card(
                        modifier = Modifier
                            .padding(top = 32.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 42.dp, start = 20.dp, end = 20.dp, bottom = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Exact HTML Floating Overlay Dropdown Pill
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    modifier = Modifier.clickable { filterMenuExpanded = !filterMenuExpanded },
                                    color = PrimaryDarkIndigo.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            activeMeta.cardHeading,
                                            color = AccentNavy,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.1.sp
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AccentNavy, modifier = Modifier.size(14.dp))
                                    }
                                }

                                if (filterMenuExpanded) {
                                    Popup(
                                        alignment = Alignment.TopCenter,
                                        offset = IntOffset(0, 88),
                                        onDismissRequest = { filterMenuExpanded = false },
                                        properties = PopupProperties(focusable = true)
                                    ) {
                                        Surface(
                                            modifier = Modifier.width(185.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.White,
                                            shadowElevation = 12.dp,
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                        ) {
                                            Column {
                                                DASHBOARD_FILTERS.forEachIndexed { idx, filter ->
                                                    val sel = filter.id == amountFilterId
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(if (sel) PrimaryDarkIndigo.copy(alpha = 0.05f) else Color.White)
                                                            .clickable {
                                                                amountFilterId = filter.id
                                                                filterMenuExpanded = false
                                                            }
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            filter.label,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (sel) PrimaryDarkIndigo else Color(0xFF334155),
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (sel) {
                                                            Text("✓", color = EmeraldMint, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                                        }
                                                    }
                                                    if (idx < DASHBOARD_FILTERS.lastIndex) {
                                                        HorizontalDivider(color = Color(0xFFF1F5F9))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            val wholePart = String.format(Locale.US, "%,d", cardTotal.toInt())
                            val decimalPart = String.format(Locale.US, ".%02d", ((cardTotal - cardTotal.toInt()) * 100).toInt())

                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = EmeraldMint, fontSize = 26.sp, fontWeight = FontWeight.Bold)) {
                                        append("₹ ")
                                    }
                                    withStyle(SpanStyle(color = PrimaryDarkIndigo, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)) {
                                        append(wholePart)
                                    }
                                    withStyle(SpanStyle(color = Color(0xFF94A3B8), fontSize = 24.sp, fontWeight = FontWeight.Bold)) {
                                        append(decimalPart)
                                    }
                                }
                            )

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFFF1F5F9))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldMint.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.SouthWest, contentDescription = null, tint = EmeraldMint, modifier = Modifier.size(14.dp))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${filteredCardTxns.size} Payments ${activeMeta.suffix}",
                                        color = Color(0xFF1E293B),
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
                                                .background(if (i % 2 == 0) EmeraldMint else AccentNavy)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LightBrandEmblem(modifier = Modifier.align(Alignment.TopCenter))
                }
            }
        }

        if (!isPermissionOk) {
            item {
                Card(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFD32F2F))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("System Access Off", fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C), fontSize = 13.sp)
                            Text("Enable Notification Access for Smart Alert", color = Color(0xFFC62828), fontSize = 11.sp)
                        }
                        Button(
                            onClick = onOpenPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("Allow", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SquareControlTile(
                    title = "Test Audio",
                    subtitle = "Play ₹500 alert",
                    icon = Icons.Rounded.Campaign,
                    tint = PrimaryDarkIndigo,
                    modifier = Modifier.weight(1f),
                    onClick = onTestClick
                )
                SquareControlTile(
                    title = "Permissions",
                    subtitle = if (isPermissionOk) "Active" else "Action needed",
                    icon = Icons.Rounded.VerifiedUser,
                    tint = EmeraldMint,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPermission
                )
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Payments", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo, modifier = Modifier.weight(1f))
                Text("See All", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentNavy, modifier = Modifier.clickable { onViewAll(amountFilterId) })
            }
        }

        if (allTxns.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("No alert notifications detected yet", color = Color.Gray, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else {
            items(allTxns.take(5)) { txn ->
                TxnItemCard(txn)
            }
        }
    }
}

@Composable
fun SquareControlTile(title: String, subtitle: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDarkIndigo)
            Text(subtitle, fontSize = 11.sp, color = Color.Gray)
        }
    }
}

@Composable
fun TxnItemCard(txn: TxnRecord) {
    val accentColor = when {
        txn.source.contains("PhonePe", true) -> Color(0xFF5F259F)
        txn.source.contains("Google", true) -> Color(0xFF1A73E8)
        txn.source.contains("Paytm", true) -> Color(0xFF00BAF2)
        else -> PrimaryDarkIndigo
    }
    Card(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp).fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Text(txn.source.take(1).uppercase(), color = accentColor, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(txn.source, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDarkIndigo)
                Text(txn.timeText, fontSize = 11.sp, color = Color.Gray)
            }
            Text("+ ₹${String.format(Locale.US, "%.2f", txn.amount)}", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = EmeraldMint)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(allTxns: List<TxnRecord>, initialFilter: String) {
    var activeFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showRangeBottomSheet by remember { mutableStateOf(false) }
    var startRangeMs by remember { mutableStateOf<Long?>(null) }
    var endRangeMs by remember { mutableStateOf<Long?>(null) }

    val filteredTxns = remember(allTxns, activeFilter, startRangeMs, endRangeMs) {
        filterRecordsByPeriod(allTxns, activeFilter, startRangeMs, endRangeMs)
    }
    val filteredSum = filteredTxns.sumOf { it.amount }

    val activeLabel = if (activeFilter == "custom_range" && startRangeMs != null && endRangeMs != null) {
        val fmt = SimpleDateFormat("dd MMM", Locale.US)
        "📅 ${fmt.format(Date(startRangeMs!!))} – ${fmt.format(Date(endRangeMs!!))}"
    } else {
        LEDGER_FILTERS.find { it.id == activeFilter }?.label ?: "Today"
    }

    // Exact HTML Custom Date Range Bottom Sheet
    if (showRangeBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRangeBottomSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            CustomCalendarRangeSheet(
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
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Ledger History", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                Text(
                    "${filteredTxns.size} payments • ₹${String.format(Locale.US, "%,.2f", filteredSum)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldMint
                )
            }

            Box {
                Surface(
                    modifier = Modifier.clickable { dropdownExpanded = !dropdownExpanded },
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (dropdownExpanded) PrimaryDarkIndigo else Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeLabel, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = PrimaryDarkIndigo, modifier = Modifier.size(16.dp))
                    }
                }

                if (dropdownExpanded) {
                    Popup(
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(0, 105),
                        onDismissRequest = { dropdownExpanded = false },
                        properties = PopupProperties(focusable = true)
                    ) {
                        Surface(
                            modifier = Modifier.width(210.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            shadowElevation = 12.dp,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Column {
                                LEDGER_FILTERS.forEachIndexed { idx, f ->
                                    val sel = f.id == activeFilter
                                    val isCustom = f.id == "custom_range"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (sel) PrimaryDarkIndigo.copy(alpha = 0.05f) else Color.White)
                                            .clickable {
                                                dropdownExpanded = false
                                                if (isCustom) showRangeBottomSheet = true else activeFilter = f.id
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (isCustom) "📅 Custom Date Range" else f.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (sel) PrimaryDarkIndigo else Color(0xFF334155),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (sel) Text("✓", color = EmeraldMint, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    }
                                    if (idx < LEDGER_FILTERS.lastIndex) HorizontalDivider(color = Color(0xFFF1F5F9))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filteredTxns.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No transactions found for $activeLabel", color = Color.Gray, fontSize = 13.sp)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                items(filteredTxns) { TxnItemCard(it) }
            }
        }
    }
}

@Composable
fun CustomCalendarRangeSheet(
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
                Text("Select Date Range", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = PrimaryDarkIndigo)
                Text("Tap start date, then tap end date", fontSize = 11.sp, color = Color.Gray)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.Gray)
            }
        }

        // From / To Boxes (Exact HTML design)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.weight(1f),
                color = Color(0xFFF8FAFC),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, if (pickingStage == "start") PrimaryDarkIndigo else Color(0xFFE2E8F0))
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text("FROM DATE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Text(fmtFull.format(startDayCal.time), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                color = Color(0xFFF8FAFC),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, if (pickingStage == "end") PrimaryDarkIndigo else Color(0xFFE2E8F0))
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text("TO DATE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Text(fmtFull.format(endDayCal.time), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                }
            }
        }

        // Month Nav Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF1F5F9))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = {
                if (viewMonth == 0) { viewMonth = 11; viewYear-- } else viewMonth--
            }, modifier = Modifier.size(30.dp).background(Color.White, RoundedCornerShape(8.dp))) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = PrimaryDarkIndigo)
            }
            Text(fmtMonthYear.format(monthHeaderCal.time), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = PrimaryDarkIndigo)
            IconButton(onClick = {
                if (viewMonth == 11) { viewMonth = 0; viewYear++ } else viewMonth++
            }, modifier = Modifier.size(30.dp).background(Color.White, RoundedCornerShape(8.dp))) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = PrimaryDarkIndigo)
            }
        }

        // Weekday Headers
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { day ->
                Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }
        }

        // Calendar Grid
        val firstDayOfWeek = monthHeaderCal.get(Calendar.DAY_OF_WEEK) - 1
        val daysInMonth = monthHeaderCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalCells = ((firstDayOfWeek + daysInMonth + 6) / 7) * 7

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in 0 until (totalCells / 7)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - firstDayOfWeek + 1
                        if (dayNum in 1..daysInMonth) {
                            val cellCal = Calendar.getInstance().apply {
                                set(viewYear, viewMonth, dayNum, 0, 0, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            val cellMs = cellCal.timeInMillis
                            val sMs = startDayCal.timeInMillis
                            val eMs = endDayCal.timeInMillis
                            val isEdge = cellMs == sMs || cellMs == eMs
                            val inRange = cellMs in (sMs + 1) until eMs

                            val bg = when {
                                isEdge -> PrimaryDarkIndigo
                                inRange -> EmeraldMint.copy(alpha = 0.2f)
                                else -> Color(0xFFF8FAFC)
                            }
                            val fg = when {
                                isEdge -> Color.White
                                inRange -> PrimaryDarkIndigo
                                else -> Color(0xFF1E293B)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .clickable {
                                        if (pickingStage == "start") {
                                            startDayCal = cellCal
                                            endDayCal = cellCal
                                            pickingStage = "end"
                                        } else {
                                            if (cellMs < startDayCal.timeInMillis) {
                                                endDayCal = startDayCal
                                                startDayCal = cellCal
                                            } else {
                                                endDayCal = cellCal
                                            }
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
            modifier = Modifier.fillMaxWidth().height(46.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryDarkIndigo),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Apply Date Range", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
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
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PrimaryDarkIndigo.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(fallbackLetter, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo, fontSize = 16.sp)
        }
    }
}

@Composable
fun SourcesScreen(prefs: android.content.SharedPreferences) {
    val context = LocalContext.current
    var installedApps by remember { mutableStateOf(PaymentSources.getInstalledSources(context)) }
    val enabledMap = remember {
        mutableStateMapOf<String, Boolean>().apply {
            installedApps.forEach { put(it.source.packageName, prefs.getBoolean("src_${it.source.packageName}", true)) }
        }
    }
    val allSelected = installedApps.isNotEmpty() && installedApps.all { enabledMap[it.source.packageName] == true }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Detected Payment Apps", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                Text("${installedApps.count { enabledMap[it.source.packageName] == true }} of ${installedApps.size} apps active", fontSize = 11.sp, color = Color.Gray)
            }
            Surface(
                modifier = Modifier.clickable {
                    installedApps = PaymentSources.getInstalledSources(context)
                    installedApps.forEach { enabledMap[it.source.packageName] = prefs.getBoolean("src_${it.source.packageName}", true) }
                },
                color = PrimaryDarkIndigo,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rescan", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PrimaryDarkIndigo.copy(alpha = 0.06f)),
                    border = BorderStroke(1.dp, PrimaryDarkIndigo.copy(alpha = 0.15f))
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Select All Payment Apps", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = PrimaryDarkIndigo)
                            Text("Enable or disable voice alerts for all detected apps", fontSize = 11.sp, color = Color.Gray)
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
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint)
                        )
                    }
                }
            }

            items(installedApps) { item ->
                val pkg = item.source.packageName
                val isChecked = enabledMap[pkg] ?: true
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIconBadge(drawable = item.appIcon, fallbackLetter = item.resolvedName.take(1))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.resolvedName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDarkIndigo)
                            Text("${item.source.category} • $pkg", fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(
                            checked = isChecked,
                            onCheckedChange = {
                                enabledMap[pkg] = it
                                prefs.edit().putBoolean("src_$pkg", it).apply()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: android.content.SharedPreferences,
    masterOn: Boolean,
    isPermissionOk: Boolean,
    isBatteryOk: Boolean,
    onMasterToggle: (Boolean) -> Unit,
    onOpenPermission: () -> Unit,
    onOpenBattery: () -> Unit,
    onPlayChimeOnly: (String) -> Unit,
    onTestVoice: () -> Unit
) {
    val context = LocalContext.current
    var forceMaxVol by remember { mutableStateOf(prefs.getBoolean("force_max_vol", true)) }
    var chimeType by remember { mutableStateOf(prefs.getString("chime_type", "dingdong") ?: "dingdong") }
    var langMode by remember { mutableStateOf(prefs.getString("lang_mode", "te-IN") ?: "te-IN") }
    var langDropdownExpanded by remember { mutableStateOf(false) }
    var templateMode by remember { mutableStateOf(prefs.getString("template_mode", "app") ?: "app") }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("voice_speed", 1.0f)) }
    var pitch by remember { mutableFloatStateOf(prefs.getFloat("voice_pitch", 1.0f)) }
    var minAmount by remember { mutableIntStateOf(prefs.getInt("min_alert_amount", 0)) }
    var repeatCount by remember { mutableIntStateOf(prefs.getInt("repeat_count", 1)) }
    var verifiedSmsOnly by remember { mutableStateOf(prefs.getBoolean("verified_sms_only", true)) }
    var autoResetEnabled by remember { mutableStateOf(prefs.getBoolean("auto_reset_enabled", true)) }
    var autoResetMode by remember { mutableStateOf(prefs.getString("auto_reset_mode", "default") ?: "default") }
    var customHour12 by remember { mutableIntStateOf(prefs.getInt("custom_reset_hour12", 6)) }
    var customMinute by remember { mutableIntStateOf(prefs.getInt("custom_reset_minute", 0)) }
    var customAmpm by remember { mutableStateOf(prefs.getString("custom_reset_ampm", "AM") ?: "AM") }
    var showTimeBottomSheet by remember { mutableStateOf(false) }
    var activeInfoSheet by remember { mutableStateOf<String?>(null) }

    val activeLangObj = PaymentSources.SUPPORTED_LANGUAGES.find { it.code == langMode } ?: PaymentSources.SUPPORTED_LANGUAGES[0]
    val previewSentence = remember(langMode, templateMode) {
        PaymentSources.buildSpeechPhrase(langMode, templateMode, "500", "PhonePe", "ఫోన్ పే లో")
    }
    val formattedCustomTime = String.format(Locale.US, "%02d:%02d %s", customHour12, customMinute, customAmpm)

    // Exact HTML Custom Time Picker Bottom Sheet (Presets + 1-12 Hour Grid + 00/15/30/45 + AM/PM)
    if (showTimeBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTimeBottomSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            CustomShiftTimeSheet(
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

    // Exact HTML Support / Refer / Privacy Bottom Sheet
    if (activeInfoSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeInfoSheet = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (activeInfoSheet) {
                                "support" -> "Contact Support"
                                "refer" -> "Refer a Merchant Friend"
                                else -> "Privacy & Data Security"
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = PrimaryDarkIndigo
                        )
                        Text(
                            when (activeInfoSheet) {
                                "support" -> "Need help with voice alerts or permissions?"
                                "refer" -> "Share Smart Alert with fellow shopkeepers & riders"
                                else -> "100% On-Device Processing"
                            },
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                    IconButton(onClick = { activeInfoSheet = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.Gray)
                    }
                }

                when (activeInfoSheet) {
                    "support" -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                try {
                                    val wa = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/919000000000"))
                                    context.startActivity(wa)
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Opening WhatsApp Support...", Toast.LENGTH_SHORT).show()
                                }
                            },
                            color = Color(0xFFECFDF5),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFA7F3D0))
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(EmeraldMint), contentAlignment = Alignment.Center) {
                                    Text("WA", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("WhatsApp Live Support", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Color(0xFF064E3B))
                                    Text("Replies within 15 mins (9 AM – 9 PM)", fontSize = 10.sp, color = Color(0xFF047857))
                                }
                                Text("→", fontWeight = FontWeight.ExtraBold, color = Color(0xFF047857))
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@smartalert.in"))
                                context.startActivity(Intent.createChooser(mail, "Contact Support"))
                            },
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(PrimaryDarkIndigo), contentAlignment = Alignment.Center) {
                                    Text("✉", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Email Support", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = PrimaryDarkIndigo)
                                    Text("support@smartalert.in", fontSize = 10.sp, color = Color.Gray)
                                }
                                Text("→", fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                            }
                        }
                    }

                    "refer" -> {
                        Surface(
                            color = PrimaryDarkIndigo.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, PrimaryDarkIndigo.copy(alpha = 0.15f))
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("YOUR INVITE CODE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                    Text("SMARTALERT25", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo, letterSpacing = 1.5.sp)
                                }
                                Button(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Invite", "SMARTALERT25"))
                                        Toast.makeText(context, "Code SMARTALERT25 copied!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryDarkIndigo),
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text("Copy Code", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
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
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) { Text("Share Invite Link on WhatsApp", color = Color(0xFF064E3B), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                    }

                    else -> {
                        Surface(color = Color(0xFFF8FAFC), shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("• Zero Server Upload: Your payment notifications and SMS alerts are read locally on your phone to speak amounts aloud.", fontSize = 12.sp, color = Color(0xFF475569))
                                Text("• No Bank Passwords / PINs: Smart Alert never asks for UPI PIN, OTP, or bank login credentials.", fontSize = 12.sp, color = Color(0xFF475569))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Soundbox Settings", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                    Text("Voice engine, audio boost & alert rules", fontSize = 11.sp, color = Color.Gray)
                }
                Surface(color = PrimaryDarkIndigo.copy(alpha = 0.08f), shape = RoundedCornerShape(8.dp)) {
                    Text("PRO v6.1", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }

        // Section 1: Power & Audio Override
        item {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = DarkCardBg)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Master Soundbox Speaker", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                            Text(if (masterOn) "Active • Speaking incoming payments" else "Muted • Silent logging only", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                        }
                        Switch(checked = masterOn, onCheckedChange = onMasterToggle, colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint))
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Force 100% Max Volume", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                            Text("Override phone silent/vibrate mode on payment", fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
                        }
                        Switch(
                            checked = forceMaxVol,
                            onCheckedChange = { forceMaxVol = it; prefs.edit().putBoolean("force_max_vol", it).apply() },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint)
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    Text("Alert Chime Tone", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.75f))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("dingdong" to "Ding-Dong", "coin" to "Coin Drop", "soft" to "Soft Bell", "none" to "No Chime").forEach { (id, label) ->
                            val selected = chimeType == id
                            Surface(
                                modifier = Modifier.weight(1f).clickable {
                                    chimeType = id
                                    prefs.edit().putString("chime_type", id).apply()
                                    onPlayChimeOnly(id)
                                },
                                color = if (selected) EmeraldMint else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = if (selected) Color(0xFF064E3B) else Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Voice & Language Studio (Exact Floating Overlay Dropdown)
        item {
            Text("VOICE & LANGUAGE STUDIO", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            Card(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box {
                        Column {
                            Text("Announcement Language", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { langDropdownExpanded = !langDropdownExpanded },
                                color = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (langDropdownExpanded) PrimaryDarkIndigo else Color(0xFFE2E8F0))
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(PrimaryDarkIndigo.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("अ", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = PrimaryDarkIndigo)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(activeLangObj.nativeName, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                                        Text("${activeLangObj.englishName} • Indian Voice", fontSize = 10.sp, color = Color.Gray)
                                    }
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = PrimaryDarkIndigo)
                                }
                            }
                        }

                        if (langDropdownExpanded) {
                            Popup(
                                alignment = Alignment.TopCenter,
                                offset = IntOffset(0, 175),
                                onDismissRequest = { langDropdownExpanded = false },
                                properties = PopupProperties(focusable = true)
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(0.86f).heightIn(max = 260.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White,
                                    shadowElevation = 14.dp,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                ) {
                                    LazyColumn {
                                        items(PaymentSources.SUPPORTED_LANGUAGES) { lang ->
                                            val sel = lang.code == langMode
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(if (sel) PrimaryDarkIndigo.copy(alpha = 0.05f) else Color.White)
                                                    .clickable {
                                                        langMode = lang.code
                                                        prefs.edit().putString("lang_mode", lang.code).apply()
                                                        langDropdownExpanded = false
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(lang.nativeName, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) PrimaryDarkIndigo else Color(0xFF1E293B))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("(${lang.englishName})", fontSize = 11.sp, color = Color.Gray)
                                                }
                                                if (sel) Text("✓", color = EmeraldMint, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                            }
                                            HorizontalDivider(color = Color(0xFFF1F5F9))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column {
                        Text("Speech Phrase Format", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("short" to "Amount Only", "app" to "With App").forEach { (id, label) ->
                                val active = templateMode == id
                                Surface(
                                    modifier = Modifier.weight(1f).clickable {
                                        templateMode = id
                                        prefs.edit().putString("template_mode", id).apply()
                                    },
                                    color = if (active) PrimaryDarkIndigo.copy(alpha = 0.08f) else Color.White,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (active) PrimaryDarkIndigo else Color(0xFFE2E8F0))
                                ) {
                                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) PrimaryDarkIndigo else Color.Gray)
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("LIVE SPEECH PREVIEW (${activeLangObj.englishName.uppercase()})", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(Modifier.height(4.dp))
                            Text("\"$previewSentence\"", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Speed", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                Text("${String.format(Locale.US, "%.1fx", speed)}", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                            }
                            Slider(
                                value = speed,
                                onValueChange = { speed = it; prefs.edit().putFloat("voice_speed", it).apply() },
                                valueRange = 0.7f..1.4f,
                                colors = SliderDefaults.colors(thumbColor = PrimaryDarkIndigo, activeTrackColor = PrimaryDarkIndigo)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Voice Pitch", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                Text("${String.format(Locale.US, "%.1f", pitch)}", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                            }
                            Slider(
                                value = pitch,
                                onValueChange = { pitch = it; prefs.edit().putFloat("voice_pitch", it).apply() },
                                valueRange = 0.8f..1.3f,
                                colors = SliderDefaults.colors(thumbColor = PrimaryDarkIndigo, activeTrackColor = PrimaryDarkIndigo)
                            )
                        }
                    }

                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryDarkIndigo),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Current Voice Configuration", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Section 3: Smart Filtering & Rules
        item {
            Text("SMART FILTERING & RULES", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Minimum Amount to Announce", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo, modifier = Modifier.weight(1f))
                        Text(if (minAmount == 0) "All Payments" else "₹$minAmount+ Only", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = EmeraldMint)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0, 10, 50, 100).forEach { amt ->
                            val sel = minAmount == amt
                            Surface(
                                modifier = Modifier.weight(1f).clickable {
                                    minAmount = amt
                                    prefs.edit().putInt("min_alert_amount", amt).apply()
                                },
                                color = if (sel) PrimaryDarkIndigo else Color(0xFFF1F5F9),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(if (amt == 0) "All" else "₹$amt+", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else Color(0xFF475569))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Repeat Announcement", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Speak payment twice in noisy shops", fontSize = 10.sp, color = Color.Gray)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2).forEach { count ->
                                val sel = repeatCount == count
                                Surface(
                                    modifier = Modifier.clickable {
                                        repeatCount = count
                                        prefs.edit().putInt("repeat_count", count).apply()
                                    },
                                    color = if (sel) PrimaryDarkIndigo else Color(0xFFF1F5F9),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("${count}x", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) Color.White else Color.Gray, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Verified Bank SMS Filter", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Ignore personal/spam SMS; only 6-char bank IDs", fontSize = 10.sp, color = Color.Gray)
                        }
                        Switch(
                            checked = verifiedSmsOnly,
                            onCheckedChange = { verifiedSmsOnly = it; prefs.edit().putBoolean("verified_sms_only", it).apply() },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint)
                        )
                    }
                }
            }
        }

        // Section 4: Background Protection
        item {
            Text("BACKGROUND PROTECTION", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(if (isPermissionOk) EmeraldMint else Color.Red))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Notification Listener Service", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Real-time UPI payment capture", fontSize = 10.sp, color = Color.Gray)
                        }
                        Surface(
                            modifier = Modifier.clickable { onOpenPermission() },
                            color = if (isPermissionOk) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                if (isPermissionOk) "Connected" else "Fix Now",
                                color = if (isPermissionOk) Color(0xFF059669) else Color(0xFFDC2626),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(if (isBatteryOk) EmeraldMint else Color(0xFFF59E0B)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Battery Optimization Bypass", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Prevents Android from sleeping app", fontSize = 10.sp, color = Color.Gray)
                        }
                        Surface(
                            modifier = Modifier.clickable { onOpenBattery() },
                            color = if (isBatteryOk) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                if (isBatteryOk) "Unrestricted" else "Optimize",
                                color = if (isBatteryOk) Color(0xFF059669) else Color(0xFFD97706),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Section 5: Daily Counter Reset (Exact HTML Default + Custom Time Sheet)
        item {
            Text("DAILY COUNTER RESET", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Auto-Reset Daily Total", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text(
                                text = "Schedule: " + if (!autoResetEnabled) "Off" else if (autoResetMode == "default") "Default (12:00 AM)" else "Custom ($formattedCustomTime)",
                                fontSize = 10.sp,
                                color = EmeraldMint,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Switch(
                            checked = autoResetEnabled,
                            onCheckedChange = { autoResetEnabled = it; prefs.edit().putBoolean("auto_reset_enabled", it).apply() },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint)
                        )
                    }

                    if (autoResetEnabled) {
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(8.dp).fillMaxWidth()) {
                                Surface(
                                    modifier = Modifier.weight(1f).clickable {
                                        autoResetMode = "default"
                                        prefs.edit().putString("auto_reset_mode", "default").apply()
                                    },
                                    color = if (autoResetMode == "default") PrimaryDarkIndigo else Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (autoResetMode == "default") PrimaryDarkIndigo else Color(0xFFE2E8F0))
                                ) {
                                    Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                        Text("Default (12:00 AM)", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (autoResetMode == "default") Color.White else Color(0xFF475569))
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f).clickable { showTimeBottomSheet = true },
                                    color = if (autoResetMode == "custom") PrimaryDarkIndigo else Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (autoResetMode == "custom") PrimaryDarkIndigo else Color(0xFFE2E8F0))
                                ) {
                                    Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            if (autoResetMode == "custom") "Custom ($formattedCustomTime)" else "Custom Time",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (autoResetMode == "custom") Color.White else Color(0xFF475569)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 6: Help, Support & Community
        item {
            Text("HELP, SUPPORT & COMMUNITY", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column {
                    SettingsLinkRow(Icons.Rounded.SupportAgent, "Contact Support", "WhatsApp chat, email & setup troubleshooting") { activeInfoSheet = "support" }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    SettingsLinkRow(Icons.Rounded.Share, "Refer a Friend", "Share Smart Alert with shopkeepers") { activeInfoSheet = "refer" }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    SettingsLinkRow(Icons.Rounded.Star, "Rate Us on Play Store", "Support our app with a quick review") {
                        Toast.makeText(context, "Thank you for rating Smart Alert 5 Stars!", Toast.LENGTH_SHORT).show()
                    }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    SettingsLinkRow(Icons.Rounded.Shield, "Privacy Policy & Terms", "100% local on-device alert processing") { activeInfoSheet = "privacy" }
                }
            }
        }
    }
}

@Composable
fun CustomShiftTimeSheet(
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
                Text("Set Daily Reset Time", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = PrimaryDarkIndigo)
                Text("Choose when today's counter resets to ₹0.00", fontSize = 11.sp, color = Color.Gray)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.Gray)
            }
        }

        // Digital Dark Box (Exact HTML Design)
        Surface(
            color = Color(0xFF0F172A),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(String.format(Locale.US, "%02d", tempHour), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = EmeraldMint)
                Text(" : ", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                Text(String.format(Locale.US, "%02d", tempMin), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Spacer(Modifier.width(10.dp))
                Surface(color = EmeraldMint.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                    Text(tempAmpm, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = EmeraldMint, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }

        // Quick Shift Presets
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("QUICK SHIFT PRESETS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    Triple(12, 0, "AM") to "12:00 AM",
                    Triple(6, 0, "AM") to "06:00 AM",
                    Triple(9, 0, "AM") to "09:00 AM",
                    Triple(10, 0, "PM") to "10:00 PM"
                ).forEach { (preset, label) ->
                    Surface(
                        modifier = Modifier.weight(1f).clickable {
                            tempHour = preset.first
                            tempMin = preset.second
                            tempAmpm = preset.third
                        },
                        color = Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                        }
                    }
                }
            }
        }

        // Select Hour (2 rows of 6)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("SELECT HOUR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            listOf(listOf(1, 2, 3, 4, 5, 6), listOf(7, 8, 9, 10, 11, 12)).forEach { rowHours ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    rowHours.forEach { h ->
                        val active = tempHour == h
                        Surface(
                            modifier = Modifier.weight(1f).clickable { tempHour = h },
                            color = if (active) PrimaryDarkIndigo else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(String.format(Locale.US, "%02d", h), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (active) Color.White else Color(0xFF1E293B))
                            }
                        }
                    }
                }
            }
        }

        // Minute + Period Row
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("MINUTE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        val active = tempMin == m
                        Surface(
                            modifier = Modifier.weight(1f).clickable { tempMin = m },
                            color = if (active) PrimaryDarkIndigo else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(String.format(Locale.US, "%02d", m), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (active) Color.White else Color(0xFF1E293B))
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(0.7f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PERIOD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("AM", "PM").forEach { ap ->
                        val active = tempAmpm == ap
                        Surface(
                            modifier = Modifier.weight(1f).clickable { tempAmpm = ap },
                            color = if (active) EmeraldMint else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(ap, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (active) Color(0xFF064E3B) else Color(0xFF1E293B))
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onConfirm(tempHour, tempMin, tempAmpm) },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryDarkIndigo),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Confirm Reset Time", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun SettingsLinkRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(PrimaryDarkIndigo.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = PrimaryDarkIndigo, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
            Text(subtitle, fontSize = 10.sp, color = Color.Gray)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.Gray)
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
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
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
            if (startMs != null && endMs != null) {
                records.filter { it.timestampMs in startMs..(endMs + dayMs - 1) }
            } else records
        }
        else -> records
    }
}
