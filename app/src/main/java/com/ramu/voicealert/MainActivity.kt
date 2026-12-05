package com.ramu.voicealert

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Locale

val PrimaryDarkIndigo = Color(0xFF1E1B4B)
val LightSurfaceBg = Color(0xFFF4F5FA)
val EmeraldMint = Color(0xFF10B981)
val AccentNavy = Color(0xFF4338CA)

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
                MetropolisUI(onPlayTest = { playTestAudio() })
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
fun MetropolisUI(onPlayTest: () -> Unit) {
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
        containerColor = LightSurfaceBg,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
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
                0 -> HomeMetropolis(
                    isPermissionOk = isPermissionOk,
                    masterOn = masterOn,
                    onMasterToggle = {
                        masterOn = it
                        prefs.edit().putBoolean("master_enabled", it).apply()
                    },
                    totalAmount = totalAmount,
                    txnCount = txnCount,
                    recentTxns = historyList.take(6),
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
fun HomeMetropolis(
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
    val infiniteTransition = rememberInfiniteTransition(label = "badgePulse")
    val badgeScale by infiniteTransition.animateFloat(
        initialValue = 0.95f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulseScale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(
                            Brush.verticalGradient(listOf(PrimaryDarkIndigo, AccentNavy)),
                            shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Smart Soundbox", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .scale(if (isPermissionOk && masterOn) badgeScale else 1f)
                                        .clip(CircleShape)
                                        .background(if (isPermissionOk && masterOn) EmeraldMint else Color(0xFFFF4D4D))
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (!isPermissionOk) "SETUP REQUIRED" else if (masterOn) "ACTIVE" else "MUTED",
                                    color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Switch(
                            checked = masterOn,
                            onCheckedChange = onMasterToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = EmeraldMint,
                                uncheckedThumbColor = Color.LightGray,
                                uncheckedTrackColor = Color.DarkGray
                            )
                        )
                    }
                }

                Card(
                    modifier = Modifier
                        .padding(top = 90.dp, start = 18.dp, end = 18.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(8.dp)
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = (-16).dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(PrimaryDarkIndigo),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 40.dp, start = 20.dp, end = 20.dp, bottom = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "TODAY'S RECEIVED",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                String.format(Locale.US, "₹ %,.2f", totalAmount),
                                color = PrimaryDarkIndigo,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = EmeraldMint.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    "$txnCount Payments Today",
                                    color = EmeraldMint,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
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
                            Text("Enable Notifications logic for Soundbox", color = Color(0xFFC62828), fontSize = 11.sp)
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
                Text("See All", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentNavy, modifier = Modifier.clickable { onViewAll() })
            }
        }

        if (recentTxns.isEmpty()) {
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
            items(recentTxns) { txn ->
                MetropolisTxnCard(txn)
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
fun MetropolisTxnCard(txn: Triple<String, String, String>) {
    val accentColor = when {
        txn.first.contains("PhonePe", true) -> Color(0xFF5F259F)
        txn.first.contains("Google", true) -> Color(0xFF1A73E8)
        txn.first.contains("Paytm", true) -> Color(0xFF00BAF2)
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
                Text(txn.first.take(1).uppercase(), color = accentColor, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(txn.first, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDarkIndigo)
                Text(txn.second, fontSize = 11.sp, color = Color.Gray)
            }
            Text("+ ₹${txn.third}", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = EmeraldMint)
        }
    }
}

@Composable
fun LedgerScreen(historyList: List<Triple<String, String, String>>, onReset: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ledger History (${historyList.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = PrimaryDarkIndigo)
            TextButton(onClick = onReset) { Text("Reset", color = Color.Red, fontWeight = FontWeight.Bold) }
        }
        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
            items(historyList) { MetropolisTxnCard(it) }
        }
    }
}

@Composable
fun SourcesScreen(prefs: android.content.SharedPreferences) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(Color.White).padding(18.dp)) {
            Text("Linked Gateways", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleBlock(prefs, "allow_phonepe", "PhonePe Alerts", "Process real-time PhonePe transactions", true)
            ToggleBlock(prefs, "allow_gpay", "Google Pay Alerts", "Receive and announce GPay alerts", true)
            ToggleBlock(prefs, "allow_paytm", "Paytm System Alerts", "Speak Paytm credit activities", true)
            ToggleBlock(prefs, "allow_sms", "Bank SMS Access", "Catch official bank SMS notifications", true)
            ToggleBlock(prefs, "official_sms_only", "Force Verified SMS Only", "Accept 6-digit sender alphanumeric ID blocks", false)
        }
    }
}

@Composable
fun VoiceStudioScreen(prefs: android.content.SharedPreferences, onTest: () -> Unit) {
    var speed by remember { mutableFloatStateOf(prefs.getFloat("voice_speed", 1.0f)) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(Color.White).padding(18.dp)) {
            Text("Voice Configuration Studio", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleBlock(prefs, "telugu_mode", "Telugu Audio Voice (తెలుగు)", "Sound notifications in regional Telugu", true)
            ToggleBlock(prefs, "chime_enabled", "Melody Bell Sound", "Play sweet notification bell tone chime", true)
            ToggleBlock(prefs, "announce_source", "State Source Info", "Mention gateway (PhonePe lo, Paytm lo etc)", true)
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Speech Pace / Velocity: ${String.format(Locale.US, "%.1fx", speed)}", fontWeight = FontWeight.Bold, color = PrimaryDarkIndigo)
                    Slider(
                        value = speed,
                        onValueChange = { speed = it; prefs.edit().putFloat("voice_speed", it).apply() },
                        valueRange = 0.6f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = PrimaryDarkIndigo, activeTrackColor = PrimaryDarkIndigo)
                    )
                    Button(
                        onClick = onTest,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryDarkIndigo),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Play Soundbox Preview Voice", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun ToggleBlock(prefs: android.content.SharedPreferences, key: String, title: String, desc: String, def: Boolean) {
    var checked by remember { mutableStateOf(prefs.getBoolean(key, def)) }
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDarkIndigo)
                Text(desc, fontSize = 11.sp, color = Color.Gray)
            }
            Switch(
                checked = checked,
                onCheckedChange = { checked = it; prefs.edit().putBoolean(key, it).apply() },
                colors = SwitchDefaults.colors(checkedTrackColor = EmeraldMint)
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
