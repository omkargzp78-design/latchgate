package com.omkar.latchgate

import android.app.AppOpsManager
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*

private val sky = Color(0xFF38BDF8)
private val violet = Color(0xFFA855F7)
private val palette = listOf(Mint, sky, violet, Amber)
private val pages = listOf(
    Triple(Glyphs.TaskAlt, "Earn Your Scroll", "Finish daily habits to bank timed passes for the apps you choose."),
    Triple(Glyphs.Keyboard, "Type Before You Drift", "Type a sentence or take a three-second pause. You can always turn shields off."),
    Triple(Glyphs.Lock, "Private by Design", "Your data stays on this phone with AES-256 encryption. No internet permission. Short-form auto-exit is optional.")
)

@Composable
fun Intro(done: () -> Unit) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { pages.size }
    when (stage) {
        0 -> {
            val pulse = remember { Animatable(.72f) }
            LaunchedEffect(Unit) {
                launch { pulse.animateTo(1f, motion) }
                delay(450)
                view.pulse(Feedback.Confirm)
                delay(750)
                stage = 1
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(92.dp).scale(pulse.value)) {
                    val brush = Brush.linearGradient(palette)
                    val w = size.width
                    val stroke = Stroke(w * .062f, cap = StrokeCap.Round)
                    drawArc(brush, 180f, 180f, false, Offset(w*.28f, w*.08f), Size(w*.44f, w*.56f), style = stroke)
                    drawRoundRect(brush, Offset(w*.16f, w*.36f), Size(w*.68f, w*.54f), CornerRadius(w*.11f), style = stroke)
                    drawLine(brush, Offset(w*.5f,w*.57f), Offset(w*.5f,w*.69f), stroke.width, StrokeCap.Round)
                }
                Spacer(Modifier.height(20.dp))
                Text("LatchGate", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
        1 -> Column(Modifier.fillMaxSize().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton({ stage = 2 }, Modifier.align(Alignment.End).padding(end = 16.dp)) { Text("Skip", color = Primary) }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val (icon, title, copy) = pages[i]
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            palette.forEachIndexed { index, color ->
                                val center = Offset(size.width * (if (index % 2 == 0) .38f else .62f),
                                    size.height * (if (index < 2) .38f else .62f))
                                drawCircle(Brush.radialGradient(listOf(color.copy(.16f), Color.Transparent), center, size.width*.38f),
                                    size.width*.38f, center)
                            }
                        }
                        Icon(icon, null, Modifier.size(90.dp), tint = palette[i])
                    }
                    Text(title, fontSize = 29.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(copy, Modifier.padding(16.dp), color = Color.LightGray, textAlign = TextAlign.Center, lineHeight = 24.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pages.indices.forEach {
                    val selected = it == pager.currentPage
                    Spacer(Modifier.size(if (selected) 22.dp else 7.dp, 7.dp).background(if (selected) Mint else Muted, CircleShape))
                }
            }
            val last = pager.currentPage == pages.lastIndex
            Action(if (last) "Get Started" else "Next") {
                if (last) stage = 2 else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
        }
        else -> Permissions(done)
    }
}

@Composable
private fun Action(label: String, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().padding(20.dp).heightIn(min = 56.dp)) {
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Permissions(done: () -> Unit) {
    val context = LocalContext.current
    var usage by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        @Suppress("DEPRECATION")
        usage = context.getSystemService(AppOpsManager::class.java).checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
        overlay = Settings.canDrawOverlays(context)
        onPauseOrDispose { }
    }
    fun settings(action: String) {
        val uri = Uri.parse("package:" + context.packageName)
        error = runCatching { context.startActivity(Intent(action, uri)) }
            .recoverCatching { context.startActivity(Intent(action)) }.isFailure
    }
    Column(Modifier.fillMaxSize().padding(vertical = 12.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.Bottom)) {
            Text("Your permissions", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("All are optional. You can change these in Android settings at any time.", color = Color.LightGray)
            Access("Usage access", "Measure time spent in selected apps.", usage) { settings(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
            Access("Display over apps", "Show a gate when you open a shielded app.", overlay) { settings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) }
            AccessGuard()
            if (error) Text("Open Special app access in Android settings.", color = Amber)
        }
        Action("Continue to Today", done)
    }
}

@Composable
fun Access(title: String, copy: String, enabled: Boolean, click: (() -> Unit)?) {
    Surface(shape = RoundedCornerShape(18.dp), border = Hairline) {
        Row(Modifier.fillMaxWidth().clickable(enabled = click != null) { click?.invoke() }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(copy, color = Color.LightGray, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Switch(enabled, null, enabled = click != null)
        }
    }
}
