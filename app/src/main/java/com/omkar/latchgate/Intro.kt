package com.omkar.latchgate

import android.app.AppOpsManager
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class OnboardingResult(
    val userName: String = "",
    val goals: Set<String> = emptySet(),
    val accentIndex: Int = 0,
    val firstHabitTitle: String = "",
    val createStarterSpaces: Boolean = false
)

private val goalOptions = listOf("Deep study", "Less doomscrolling", "Better sleep", "Daily habits")
private val habitPresets = listOf("Read for 20 minutes", "Morning workout", "Physics revision")

@Composable
fun Intro(
    onAccentPreview: (Int) -> Unit = {},
    done: () -> Unit = {},
    onCompleteWithData: ((OnboardingResult) -> Unit)? = null
) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var userName by rememberSaveable { mutableStateOf("") }
    var selectedGoals by remember { mutableStateOf(setOf("Deep study")) }
    var accentIdx by rememberSaveable { mutableIntStateOf(0) }
    var firstHabit by rememberSaveable { mutableStateOf("") }
    var starterSpaces by rememberSaveable { mutableStateOf(true) }
    var demoTyped by remember { mutableStateOf("") }
    val demoSentence = "I choose with intent"

    val view = LocalView.current
    val accent = accentsUI.getOrElse(accentIdx) { Mint }

    fun finish() {
        if (onCompleteWithData != null) {
            onCompleteWithData(OnboardingResult(userName.trim(), selectedGoals, accentIdx, firstHabit.trim(), starterSpaces))
        } else {
            done()
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (stage > 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (s in 1..3) {
                        Spacer(
                            Modifier.size(if (s == stage) 22.dp else 7.dp, 6.dp)
                                .clip(CircleShape)
                                .background(if (s <= stage) accent else CellEmpty)
                        )
                    }
                }
                TextButton({ stage = 3 }) { Text("Skip", color = SecondaryText) }
            }
        }

        when (stage) {
            0 -> {
                val scale = remember { Animatable(0.70f) }
                val sweep = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    launch { scale.animateTo(1f, motion) }
                    launch { sweep.animateTo(1f, tween(700)) }
                    delay(480)
                    view.pulse(Feedback.Confirm)
                    delay(750)
                    stage = 1
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            Brush.radialGradient(
                                listOf(Color(0xFF0EA5E9).copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width / 2f, size.height * 0.45f),
                                radius = size.width * 0.55f
                            )
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.size(112.dp).scale(scale.value)) {
                            val w = size.width
                            val strokeWidth = w * 0.135f
                            val stroke = Stroke(strokeWidth, cap = StrokeCap.Butt)
                            val inset = w * 0.14f
                            val arcSize = Size(w - inset * 2f, w - inset * 2f)
                            val topLeft = Offset(inset, inset)
                            val ocean = Color(0xFF0EA5E9)
                            val ice = Color(0xFF7DD3FC)
                            // Two interlocking chamfered Aperture Latch arcs
                            drawArc(ocean, 144f, 162f * sweep.value, false, topLeft, arcSize, style = stroke)
                            drawArc(ocean, 324f, 162f * sweep.value, false, topLeft, arcSize, style = stroke)
                            val innerInset = inset + strokeWidth * 0.40f
                            val innerSize = Size(w - innerInset * 2f, w - innerInset * 2f)
                            val innerStroke = Stroke(w * 0.028f, cap = StrokeCap.Butt)
                            drawArc(ice, 144f, 146f * sweep.value, false, Offset(innerInset, innerInset), innerSize, style = innerStroke)
                            drawArc(ice, 324f, 146f * sweep.value, false, Offset(innerInset, innerInset), innerSize, style = innerStroke)
                            drawCircle(ice, radius = w * 0.068f * sweep.value, center = Offset(w / 2f, w / 2f))
                        }
                        Spacer(Modifier.height(20.dp))
                        Text("LatchGate", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Primary)
                        Text("Earn your time. Own your attention.", color = SecondaryText, fontSize = 13.sp)
                    }
                }
            }
            1 -> Column(Modifier.fillMaxSize().imePadding()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Make it yours", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Takes under a minute. Everything stays encrypted on this phone — zero internet permissions.", color = SecondaryText, fontSize = 13.sp)
                    OutlinedTextField(userName, { userName = it.take(28) }, label = { Text("First name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("What are you focusing on?", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    goalOptions.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { g ->
                                val on = g in selectedGoals
                                OutlinedButton(
                                    { selectedGoals = if (on) selectedGoals - g else selectedGoals + g },
                                    Modifier.weight(1f).heightIn(min = 48.dp),
                                    border = if (on) androidx.compose.foundation.BorderStroke(1.dp, accent) else HairlineStrong
                                ) { Text(g, color = if (on) accent else Primary, fontSize = 12.sp) }
                            }
                        }
                    }
                    Text("Accent color", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Choices(listOf("Emerald", "Ocean", "Purple", "Amber", "Mono"), accentIdx, accent) { idx ->
                        accentIdx = idx
                        onAccentPreview(idx)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Add starter Focus Spaces", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text("Study, Sleep, Personal & School", color = Muted, fontSize = 11.sp)
                        }
                        Switch(starterSpaces, { starterSpaces = it })
                    }
                }
                Button(
                    { stage = 2 },
                    Modifier.fillMaxWidth().padding(20.dp).heightIn(min = 54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) { Text("Next", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
            2 -> Column(Modifier.fillMaxSize().imePadding()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("First habit & gate demo", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Pick one starter habit (optional):", color = SecondaryText, fontSize = 13.sp)
                    habitPresets.forEach { preset ->
                        val on = firstHabit == preset
                        OutlinedButton(
                            { firstHabit = if (on) "" else preset },
                            Modifier.fillMaxWidth(),
                            border = if (on) androidx.compose.foundation.BorderStroke(1.dp, accent) else HairlineStrong
                        ) { Text(preset, color = if (on) accent else Primary) }
                    }
                    Panel(color = CardElevated) {
                        Text("Try the sentence gate", fontWeight = FontWeight.Bold)
                        Text(
                            buildAnnotatedString {
                                demoSentence.forEachIndexed { idx, ch ->
                                    val c = when {
                                        demoTyped == demoSentence -> accent
                                        idx >= demoTyped.length -> Untyped
                                        demoTyped[idx] == ch -> Primary
                                        else -> Coral
                                    }
                                    withStyle(SpanStyle(color = c)) { append(ch) }
                                }
                            },
                            style = Counter.copy(fontSize = 18.sp)
                        )
                        OutlinedTextField(
                            demoTyped, { demoTyped = it.take(demoSentence.length) },
                            label = { Text(if (demoTyped == demoSentence) "Unlocked!" else "Type above (optional)") },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Button(
                    { stage = 3 },
                    Modifier.fillMaxWidth().padding(20.dp).heightIn(min = 54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) { Text("Next", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
            else -> Permissions(::finish)
        }
    }
}

@Composable
private fun Permissions(done: () -> Unit) {
    val context = LocalContext.current
    val accent = LocalAccent.current
    var usage by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        @Suppress("DEPRECATION")
        usage = context.getSystemService(AppOpsManager::class.java).checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
        ) == AppOpsManager.MODE_ALLOWED
        overlay = Settings.canDrawOverlays(context)
        onPauseOrDispose { }
    }
    fun settings(action: String) {
        val uri = Uri.parse("package:" + context.packageName)
        error = runCatching { context.startActivity(Intent(action, uri)) }
            .recoverCatching { context.startActivity(Intent(action)) }.isFailure
    }
    Column(Modifier.fillMaxSize().padding(vertical = 12.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.Bottom)
        ) {
            Text("Your permissions", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("All are optional and can be changed anytime in Android settings. Master Pause always works.", color = SecondaryText, fontSize = 13.sp)
            Access("Usage access", "Measure screen time and check active foreground app rules locally.", usage) { settings(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
            Access("Display over apps", "Show the pause gate when opening a shielded app.", overlay) { settings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) }
            AccessGuard()
            if (error) Text("Open Special app access in Android settings.", color = Amber)
        }
        Button(
            done,
            Modifier.fillMaxWidth().padding(20.dp).heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
        ) { Text("Continue to Today", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun Access(title: String, copy: String, enabled: Boolean, click: (() -> Unit)?) {
    Surface(shape = RoundedCornerShape(18.dp), border = Hairline, color = CardBlack) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = click != null) { click?.invoke() }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(copy, color = SecondaryText, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Switch(enabled, null, enabled = click != null)
        }
    }
}
