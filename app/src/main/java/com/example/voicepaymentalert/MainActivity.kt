package com.example.voicepaymentalert

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Locale

val PhonePePurple = Color(0xFF5F259F)
val PhonePeDark = Color(0xFF3B1368)
val AccentGreen = Color(0xFF00B96B)
val BgSurface = Color(0xFFF3F4F8)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = PhonePePurple,
                    secondary = AccentGreen,
                    background = BgSurface,
                    surface = Color.White
                )
            ) {
                SoundboxProApp(onPlayTest = { playTestAudio() })
            }
        }
    }

    private fun playTestAudio() {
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

@Composable
fun SoundboxProApp(onPlayTest: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("soundbox_prefs", Context.MODE_PRIVATE) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var isPermissionOk by remember { mutableStateOf(checkListenerPermission(context)) }
    var totalAmount by remember { mutableFloatStateOf(prefs.getFloat("today_total", 0f)) }
    var txnCount by remember { mutableIntStateOf(prefs.getInt("today_count", 0)) }
    var historyList by remember { mutableStateOf(loadHistory(prefs)) }
    var masterOn by remember { mutableStateOf(prefs.getBoolean("master_enabled", true)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isPermissionOk = checkListenerPermission(context)
                totalAmount = prefs.getFloat("today_total", 0f)
                txnCount = prefs.getInt("today_count", 0)
                historyList = loadHistory(prefs)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Scaffold(
        containerColor = BgSurface,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 12.dp) {
                val items = listOf(
                    Triple("Home", Icons.Rounded.Home, 0),
                    Triple("Ledger", Icons.Rounded.ReceiptLong, 1),
                    Triple("Sources", Icons.Rounded.Apps, 2),
                    Triple("Voice", Icons.Rounded.GraphicEq, 3)
                )
                items.forEach { (label, icon, idx) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PhonePePurple,
                            selectedTextColor = PhonePePurple,
                            indicatorColor = PhonePePurple.copy(alpha = 0.12f)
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
                    onMasterToggle = {
                        masterOn = it
                        prefs.edit().putBoolean("master_enabled", it).apply()
                    },
                    totalAmount = totalAmount,
                    txnCount = txnCount,
                    recentTxns = historyList.take(5),
                    onTestClick = onPlayTest,
                    onOpenPermission = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    onViewAll = { selectedTab = 1 }
                )
                1 -> LedgerScreen(
                    historyList = historyList,
                    onReset = {
                        prefs.edit().putFloat("today_total", 0f).putInt("today_count", 0).putString("history_log", "").apply()
                        totalAmount = 0f
                        txnCount = 0
                        historyList = emptyList()
                    }
                )
                2 -> SourcesScreen(prefs)
                3 -> VoiceStudioScreen(prefs, onPlayTest)
            }
        }
    }
}

@Composable
fun HomeScreen(
    isPermissionOk: Boolean,
    masterOn: Boolean,
    onMasterToggle: (Boolean) -> Unit,
    totalAmount: Float,
    txnCount: Int,
    recentTxns: List<Triple<String, String, String>>,
    onTestClick: () -> Unit,
    onOpenPermission: () -> Unit,
    onViewAll: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.9f, targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "scale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(PhonePeDark, PhonePePurple)),
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Smart Soundbox", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .scale(if (isPermissionOk && masterOn) pulseScale else 1f)
                                        .clip(CircleShape)
                                        .background(if (isPermissionOk && masterOn) AccentGreen else Color(0xFFFF5252))
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (!isPermissionOk) "Permission Required" else if (masterOn) "Live & Listening" else "Speaker Muted",
                                    color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp
                                )
                            }
                        }
                        Switch(
                            checked = masterOn,
                            onCheckedChange = onMasterToggle,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AccentGreen)
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("TODAY'S RECEIVED", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                String.format(Locale.US, "₹ %,.2f", totalAmount),
                                color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = AccentGreen.copy(alpha = 0.22f), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "  $txnCount Payments Today  ",
                                        color = Color(0xFF69F0AE), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isPermissionOk) {
            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFFD32F2F))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Notification Access Off", fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C), fontSize = 14.sp)
                            Text("Tap Enable to detect UPI alerts", color = Color(0xFFC62828), fontSize = 12.sp)
                        }
                        Button(
                            onClick = onOpenPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Enable") }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionTile(
                    title = "Test Audio",
                    subtitle = "Play ₹500 alert",
                    icon = Icons.Rounded.Campaign,
                    tint = PhonePePurple,
                    modifier = Modifier.weight(1f),
                    onClick = onTestClick
                )
                ActionTile(
                    title = "Permissions",
                    subtitle = if (isPermissionOk) "Active" else "Setup now",
                    icon = Icons.Rounded.VerifiedUser,
                    tint = AccentGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPermission
                )
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Payments", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B), modifier = Modifier.weight(1f))
                Text("See All", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PhonePePurple, modifier = Modifier.clickable { onViewAll() })
            }
        }

        if (recentTxns.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Waiting for incoming UPI alerts", color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else {
            items(recentTxns) { txn ->
                TransactionRowCard(txn)
            }
        }
    }
}

@Composable
fun ActionTile(title: String, subtitle: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                Text(subtitle, fontSize = 11.sp, color = Color.Gray)
            }
        }
    }
}

@Composable
fun TransactionRowCard(txn: Triple<String, String, String>) {
    val badgeColor = when {
        txn.first.contains("PhonePe", true) -> Color(0xFF5F259F)
        txn.first.contains("Google", true) -> Color(0xFF1A73E8)
        txn.first.contains("Paytm", true) -> Color(0xFF00BAF2)
        else -> Color(0xFF0F766E)
    }
    Card(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(txn.first.take(1).uppercase(), color = badgeColor, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(txn.first, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF0F172A))
                Text(txn.second, fontSize = 12.sp, color = Color.Gray)
            }
            Text("+ ₹${txn.third}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = AccentGreen)
        }
    }
}

@Composable
fun LedgerScreen(historyList: List<Triple<String, String, String>>, onReset: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Payment Ledger (${historyList.size})", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onReset) { Text("Clear All", color = Color.Red, fontWeight = FontWeight.Bold) }
        }
        LazyColumn(contentPadding = PaddingValues(vertical = 10.dp)) {
            items(historyList) { TransactionRowCard(it) }
        }
    }
}

@Composable
fun SourcesScreen(prefs: android.content.SharedPreferences) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(Color.White).padding(20.dp)) {
            Text("Monitored Payment Sources", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingToggleCard(prefs, "allow_phonepe", "PhonePe & PhonePe Business", "Announce instant PhonePe credits", true)
            SettingToggleCard(prefs, "allow_gpay", "Google Pay (GPay)", "Announce GPay UPI receipts", true)
            SettingToggleCard(prefs, "allow_paytm", "Paytm Wallet & UPI", "Announce Paytm payment alerts", true)
            SettingToggleCard(prefs, "allow_sms", "Bank Credit SMS", "Read bank account credit messages", true)
            SettingToggleCard(prefs, "official_sms_only", "Block Personal Number SMS", "Allow only 6-letter official Bank Sender IDs", false)
        }
    }
}

@Composable
fun VoiceStudioScreen(prefs: android.content.SharedPreferences, onTest: () -> Unit) {
    var speed by remember { mutableFloatStateOf(prefs.getFloat("voice_speed", 1.0f)) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(Color.White).padding(20.dp)) {
            Text("Voice & Audio Studio", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingToggleCard(prefs, "telugu_mode", "Telugu Voice Mode (తెలుగు)", "Speak announcements in pure Telugu", true)
            SettingToggleCard(prefs, "chime_enabled", "Soundbox 'Ding' Bell", "Play pleasant chime tone before speaking", true)
            SettingToggleCard(prefs, "announce_source", "Speak App Name", "Say 'PhonePe lo' or 'Google Pay lo'", true)
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Voice Speed: ${String.format(Locale.US, "%.1fx", speed)}", fontWeight = FontWeight.Bold)
                    Slider(
                        value = speed,
                        onValueChange = { speed = it; prefs.edit().putFloat("voice_speed", it).apply() },
                        valueRange = 0.6f..1.5f
                    )
                    Button(
                        onClick = onTest,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PhonePePurple),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Preview Soundbox Voice", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun SettingToggleCard(prefs: android.content.SharedPreferences, key: String, title: String, desc: String, def: Boolean) {
    var checked by remember { mutableStateOf(prefs.getBoolean(key, def)) }
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(desc, fontSize = 12.sp, color = Color.Gray)
            }
            Switch(
                checked = checked,
                onCheckedChange = { checked = it; prefs.edit().putBoolean(key, it).apply() },
                colors = SwitchDefaults.colors(checkedTrackColor = PhonePePurple)
            )
        }
    }
}

fun checkListenerPermission(context: Context): Boolean {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
    return flat.split(":").any { ComponentName.unflattenFromString(it)?.packageName == context.packageName }
}

fun loadHistory(prefs: android.content.SharedPreferences): List<Triple<String, String, String>> {
    return (prefs.getString("history_log", "") ?: "")
        .split("\n")
        .filter { it.contains("|") }
        .mapNotNull {
            val p = it.split("|")
            if (p.size == 3) Triple(p[0], p[1], p[2]) else null
        }
}
