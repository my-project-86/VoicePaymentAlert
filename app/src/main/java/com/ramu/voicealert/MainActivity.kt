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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val strokeWidth = 2.2.dp.toPx()

                // Left Emerald Mint Soundwaves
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
                // Right Emerald Mint Soundwaves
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
                                listOf(Color(0xFF141138), PrimaryDarkIndigo, AccentNavy)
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
                            // Amount Card Dropdown Filter Pill
                            Box {
                                Surface(
                                    modifier = Modifier.clickable { filterMenuExpanded = true },
                                    color = PrimaryDarkIndigo.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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

                                DropdownMenu(
                                    expanded = filterMenuExpanded,
                                    onDismissRequest = { filterMenuExpanded = false },
                                    modifier = Modifier.background(Color.White)
                                ) {
                                    DASHBOARD_FILTERS.forEach { filter ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    filter.label,
                                                    fontWeight = if (filter.id == amountFilterId) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (filter.id == amountFilterId) PrimaryDarkIndigo else Color(0xFF334155)
                                                )
                                            },
                                            trailingIcon = {
                                                if (filter.id == amountFilterId) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = EmeraldMint, modifier = Modifier.size(16.dp))
                                                }
                                            },
                                            onClick = {
                                                amountFilterId = filter.id
                                                filterMenuExpanded = false
                                            }
                                        )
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
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var startRangeMs by remember { mutableStateOf<Long?>(null) }
    var endRangeMs by remember { mutableStateOf<Long?>(null) }

    val filteredTxns = remember(allTxns, activeFilter, startRangeMs, endRangeMs) {
        filterRecordsByPeriod(allTxns, activeFilter, startRangeMs, endRangeMs)
    }
    val filteredSum = filteredTxns.sumOf { it.amount }

    val activeLabel = if (activeFilter == "custom_range" && startRangeMs != null && endRangeMs != null) {
        val fmt = SimpleDateFormat("dd MMM", Locale.US)
        "${fmt.format(Date(startRangeMs!!))} - ${fmt.format(Date(endRangeMs!!))}"
    } else {
        LEDGER_FILTERS.find { it.id == activeFilter }?.label ?: "Today"
    }

    if (showDateRangeDialog) {
        val dateRangePickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = dateRangePickerState.selectedStartDateMillis
                    val e = dateRangePickerState.selectedEndDateMillis ?: s
                    if (s != null) {
                        startRangeMs = s
                        endRangeMs = e
                        activeFilter = "custom_range"
                    }
                    showDateRangeDialog = false
                }) { Text("Apply Range", fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo) }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = dateRangePickerState, modifier = Modifier.height(420.dp))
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
                    modifier = Modifier.clickable { dropdownExpanded = true },
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = PrimaryDarkIndigo, modifier = Modifier.size(16.dp))
                    }
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    modifier = Modifier.background(Color.White)
                ) {
                    LEDGER_FILTERS.forEach { f ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (f.id == "custom_range") "Custom Date Range" else f.label,
                                    fontWeight = if (f.id == activeFilter) FontWeight.Bold else FontWeight.Medium,
                                    color = if (f.id == activeFilter) PrimaryDarkIndigo else Color(0xFF334155)
                                )
                            },
                            trailingIcon = {
                                if (f.id == activeFilter) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = EmeraldMint, modifier = Modifier.size(16.dp))
                                }
                            },
                            onClick = {
                                dropdownExpanded = false
                                if (f.id == "custom_range") {
                                    showDateRangeDialog = true
                                } else {
                                    activeFilter = f.id
                                }
                            }
                        )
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
            IconButton(onClick = {
                installedApps = PaymentSources.getInstalledSources(context)
                installedApps.forEach { enabledMap[it.source.packageName] = prefs.getBoolean("src_${it.source.packageName}", true) }
            }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = PrimaryDarkIndigo)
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
                            Text("Enable or disable voice alerts for all apps", fontSize = 11.sp, color = Color.Gray)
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
                            Text(item.source.category, fontSize = 11.sp, color = Color.Gray)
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
    var customHour by remember { mutableIntStateOf(prefs.getInt("custom_reset_hour", 6)) }
    var customMinute by remember { mutableIntStateOf(prefs.getInt("custom_reset_minute", 0)) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var activeInfoDialog by remember { mutableStateOf<String?>(null) }

    val activeLangObj = PaymentSources.SUPPORTED_LANGUAGES.find { it.code == langMode } ?: PaymentSources.SUPPORTED_LANGUAGES[0]
    val previewSentence = remember(langMode, templateMode) {
        PaymentSources.buildSpeechPhrase(langMode, templateMode, "500", "PhonePe", "ఫోన్ పే లో")
    }

    if (showTimePickerDialog) {
        val tpState = rememberTimePickerState(initialHour = customHour, initialMinute = customMinute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    customHour = tpState.hour
                    customMinute = tpState.minute
                    autoResetMode = "custom"
                    prefs.edit()
                        .putString("auto_reset_mode", "custom")
                        .putInt("custom_reset_hour", customHour)
                        .putInt("custom_reset_minute", customMinute)
                        .apply()
                    showTimePickerDialog = false
                }) { Text("Confirm Time", fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) { Text("Cancel") }
            },
            title = { Text("Set Daily Reset Time", fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo) },
            text = { TimePicker(state = tpState) }
        )
    }

    if (activeInfoDialog != null) {
        AlertDialog(
            onDismissRequest = { activeInfoDialog = null },
            confirmButton = {
                TextButton(onClick = { activeInfoDialog = null }) {
                    Text("Close", fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                }
            },
            title = {
                Text(
                    when (activeInfoDialog) {
                        "support" -> "Contact Support"
                        "refer" -> "Refer a Friend"
                        else -> "Privacy Policy & Terms"
                    },
                    fontWeight = FontWeight.Bold,
                    color = PrimaryDarkIndigo
                )
            },
            text = {
                when (activeInfoDialog) {
                    "support" -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Need help with voice alerts, permissions, or background setup?", fontSize = 13.sp)
                        Button(
                            onClick = {
                                val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@smartalert.in"))
                                context.startActivity(Intent.createChooser(mail, "Contact Support"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryDarkIndigo),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Email: support@smartalert.in") }
                    }
                    "refer" -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Share Smart Alert with fellow shopkeepers & delivery riders.", fontSize = 13.sp)
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Invite", "SMARTALERT25"))
                                Toast.makeText(context, "Invite code SMARTALERT25 copied!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Copy Code: SMARTALERT25") }
                        Button(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Try Smart Alert UPI Soundbox App! Use invite code SMARTALERT25.")
                                }
                                context.startActivity(Intent.createChooser(share, "Share Smart Alert"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Share App Link", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                    else -> Text(
                        "100% On-Device Processing: Payment notifications and SMS alerts are read locally on your device to announce amounts aloud. Smart Alert never collects UPI PINs, OTPs, or bank passwords.",
                        fontSize = 13.sp
                    )
                }
            }
        )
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
                    Text("Smart Alert Settings", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                    Text("Voice engine, audio boost & alert rules", fontSize = 11.sp, color = Color.Gray)
                }
                Surface(color = PrimaryDarkIndigo.copy(alpha = 0.08f), shape = RoundedCornerShape(8.dp)) {
                    Text("PRO v6.0", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }

        // Section 1: Power & Audio Override
        item {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PrimaryDarkIndigo)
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
                            Text("Override silent/low media volume on payment", fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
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

        // Section 2: Voice & Multi-Language Studio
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
                                modifier = Modifier.fillMaxWidth().clickable { langDropdownExpanded = true },
                                color = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(activeLangObj.nativeName, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryDarkIndigo)
                                        Text("${activeLangObj.englishName} • Indian Voice", fontSize = 10.sp, color = Color.Gray)
                                    }
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = PrimaryDarkIndigo)
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = langDropdownExpanded,
                            onDismissRequest = { langDropdownExpanded = false },
                            modifier = Modifier.background(Color.White).heightIn(max = 280.dp)
                        ) {
                            PaymentSources.SUPPORTED_LANGUAGES.forEach { lang ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "${lang.nativeName} (${lang.englishName})",
                                            fontWeight = if (lang.code == langMode) FontWeight.Bold else FontWeight.Normal,
                                            color = if (lang.code == langMode) PrimaryDarkIndigo else Color(0xFF1E293B)
                                        )
                                    },
                                    trailingIcon = {
                                        if (lang.code == langMode) Icon(Icons.Rounded.Check, contentDescription = null, tint = EmeraldMint)
                                    },
                                    onClick = {
                                        langMode = lang.code
                                        prefs.edit().putString("lang_mode", lang.code).apply()
                                        langDropdownExpanded = false
                                    }
                                )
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
                            Text("LIVE SPEECH PREVIEW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(Modifier.height(4.dp))
                            Text("\"$previewSentence\"", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                        }
                    }

                    Column {
                        Text("Speech Speed: ${String.format(Locale.US, "%.1fx", speed)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                        Slider(
                            value = speed,
                            onValueChange = { speed = it; prefs.edit().putFloat("voice_speed", it).apply() },
                            valueRange = 0.7f..1.4f,
                            colors = SliderDefaults.colors(thumbColor = PrimaryDarkIndigo, activeTrackColor = PrimaryDarkIndigo)
                        )
                        Text("Voice Pitch: ${String.format(Locale.US, "%.1f", pitch)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                        Slider(
                            value = pitch,
                            onValueChange = { pitch = it; prefs.edit().putFloat("voice_pitch", it).apply() },
                            valueRange = 0.8f..1.3f,
                            colors = SliderDefaults.colors(thumbColor = PrimaryDarkIndigo, activeTrackColor = PrimaryDarkIndigo)
                        )
                    }

                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryDarkIndigo),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Test Current Voice Configuration", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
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
                        Text("Minimum Amount to Announce", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo, modifier = Modifier.weight(1f))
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
                            Text("Repeat Announcement", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Speak payment twice in noisy shops", fontSize = 11.sp, color = Color.Gray)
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
                            Text("Verified Bank SMS Filter", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Only 6-character sender IDs (e.g. VM-HDFCBK)", fontSize = 11.sp, color = Color.Gray)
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

        // Section 4: Background Protection & Daily Reset
        item {
            Text("SYSTEM & DAILY RESET", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Notification Listener", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Real-time UPI alert capture", fontSize = 11.sp, color = Color.Gray)
                        }
                        TextButton(onClick = onOpenPermission) {
                            Text(if (isPermissionOk) "Connected" else "Fix Now", color = if (isPermissionOk) EmeraldMint else Color.Red, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Battery Optimization", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text("Prevents Android from sleeping app", fontSize = 11.sp, color = Color.Gray)
                        }
                        TextButton(onClick = onOpenBattery) {
                            Text(if (isBatteryOk) "Unrestricted" else "Optimize", color = if (isBatteryOk) EmeraldMint else Color(0xFFD97706), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val formattedCustom = String.format(Locale.US, "%02d:%02d %s", if (customHour % 12 == 0) 12 else customHour % 12, customMinute, if (customHour >= 12) "PM" else "AM")
                        Column(Modifier.weight(1f)) {
                            Text("Auto-Reset Daily Total", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                            Text(if (!autoResetEnabled) "Off" else if (autoResetMode == "default") "Default (12:00 AM)" else "Custom ($formattedCustom)", fontSize = 11.sp, color = EmeraldMint, fontWeight = FontWeight.Bold)
                        }
                        Switch(
                            checked = autoResetEnabled,
                            onCheckedChange = { autoResetEnabled = it; prefs.edit().putBoolean("auto_reset_enabled", it).apply() },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint)
                        )
                    }

                    if (autoResetEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier.weight(1f).clickable {
                                    autoResetMode = "default"
                                    prefs.edit().putString("auto_reset_mode", "default").apply()
                                },
                                color = if (autoResetMode == "default") PrimaryDarkIndigo else Color(0xFFF1F5F9),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("Default (12:00 AM)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (autoResetMode == "default") Color.White else Color(0xFF475569))
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f).clickable { showTimePickerDialog = true },
                                color = if (autoResetMode == "custom") PrimaryDarkIndigo else Color(0xFFF1F5F9),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("Custom Time", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (autoResetMode == "custom") Color.White else Color(0xFF475569))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 5: Support, Refer, Rate & Privacy
        item {
            Text("HELP & COMMUNITY", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column {
                    SettingsLinkRow(Icons.Rounded.SupportAgent, "Contact Support", "Email & setup troubleshooting") { activeInfoDialog = "support" }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    SettingsLinkRow(Icons.Rounded.Share, "Refer a Friend", "Share Smart Alert with shopkeepers") { activeInfoDialog = "refer" }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    SettingsLinkRow(Icons.Rounded.Star, "Rate Us on Play Store", "Support our app with a 5-star review") {
                        Toast.makeText(context, "Thank you for rating Smart Alert 5 Stars!", Toast.LENGTH_SHORT).show()
                    }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    SettingsLinkRow(Icons.Rounded.Shield, "Privacy Policy & Terms", "100% local on-device alert processing") { activeInfoDialog = "privacy" }
                }
            }
        }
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
            Text(subtitle, fontSize = 11.sp, color = Color.Gray)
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
