package com.omkar.latchgate

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusCard(
    repo: Repository,
    habits: List<Habit>,
    prefs: Preferences,
    now: Long,
    onOpenDeepFocus: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val view = LocalView.current
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current

    val quickSeconds = ((prefs.number("end") - now + 999) / 1000).coerceAtLeast(0)
    val pomo = remember(prefs.extra) { prefs.pomodoro() }
    val pomoSeconds = (pomo.remainingMillis(now) + 999) / 1000
    val anyActive = quickSeconds > 0 || pomo.isActive

    var expanded by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var minutes by rememberSaveable { mutableIntStateOf(prefs.number("quickMinutes").toInt().takeIf { it in 1..180 } ?: 25) }
    var quickLabel by rememberSaveable { mutableStateOf("") }

    var pFocus by rememberSaveable { mutableIntStateOf(prefs.number("pomoFocus").toInt().takeIf { it in 1..180 } ?: 25) }
    var pShort by rememberSaveable { mutableIntStateOf(prefs.number("pomoShort").toInt().takeIf { it in 1..60 } ?: 5) }
    var pLong by rememberSaveable { mutableIntStateOf(prefs.number("pomoLong").toInt().takeIf { it in 1..90 } ?: 15) }
    var pCycles by rememberSaveable { mutableIntStateOf(prefs.number("pomoCycles").toInt().takeIf { it in 1..12 } ?: 4) }
    var pLabel by rememberSaveable { mutableStateOf("Deep Focus") }
    val autoShield = prefs.on("autoShieldFocus")

    val activeHabit = habits.find { it.id == prefs.number("focus") && quickSeconds > 0 }
    val headerLabel = when {
        pomo.isActive -> {
            val tag = when (pomo.phase) {
                FocusPhase.FOCUS -> "Focus"
                FocusPhase.SHORT_BREAK -> "Break"
                else -> "Long break"
            }
            "◷  $tag · %02d:%02d".format(pomoSeconds / 60, pomoSeconds % 60)
        }
        quickSeconds > 0 -> "◷  %02d:%02d".format(quickSeconds / 60, quickSeconds % 60)
        tab == 1 && expanded -> "◷  Pomodoro · $pFocus/${pShort}m"
        else -> "◷   Start ${minutes}m Focus"
    }
    val badgeText = when {
        pomo.isActive -> "C${pomo.currentCycle}/${pomo.totalCycles}"
        activeHabit?.ruleGroupId != null -> "Group"
        activeHabit != null -> "+${activeHabit.rewardMinutes}m Pass"
        tab == 1 && expanded -> "+${pomodoroRewardMinutes(pFocus)}m/cycle"
        else -> "+${pomodoroRewardMinutes(minutes)}m Pass"
    }
    val badgeColor = when {
        pomo.isPaused -> Amber
        pomo.phase == FocusPhase.SHORT_BREAK || pomo.phase == FocusPhase.LONG_BREAK -> Sky
        anyActive -> Amber
        else -> accent
    }

    Panel(border = if (anyActive) BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)) else Hairline) {
        Row(
            Modifier.fillMaxWidth().clickable {
                view.pulse(Feedback.Tick)
                expanded = !expanded
            }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                headerLabel,
                Modifier.weight(1f),
                fontSize = 17.sp,
                color = if (anyActive) badgeColor else Primary,
                style = if (anyActive) Counter.copy(fontSize = 17.sp) else androidx.compose.ui.text.TextStyle.Default.copy(fontSize = 17.sp)
            )
            Badge(badgeText, badgeColor)
            Text(if (expanded) "  ▴" else "  ▶", color = if (anyActive) badgeColor else accent)
        }

        AnimatedVisibility(
            visible = expanded || pomo.isActive,
            enter = if (reduced) fadeIn() else expandVertically() + fadeIn(),
            exit = if (reduced) fadeOut() else shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (anyActive) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { view.pulse(Feedback.Tick); onOpenDeepFocus() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                        ) {
                            Icon(Glyphs.Expand, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Deep Focus")
                        }
                        if (pomo.isActive) {
                            OutlinedButton(
                                onClick = { scope.launch { view.pulse(Feedback.Tick); repo.togglePomodoroPause(ctx) } },
                                border = HairlineStrong
                            ) {
                                Text(if (pomo.isPaused) "Resume" else "Pause", color = Primary)
                            }
                        }
                    }
                    if (expanded) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    if (pomo.isActive) repo.endPomodoro(ctx)
                                    else repo.cancelFocus(ctx)
                                    expanded = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            border = HairlineStrong
                        ) {
                            Text(if (pomo.isActive) "End Pomodoro" else "Cancel timer", color = Coral)
                        }
                    }
                } else {
                    Choices(listOf("Quick", "Pomodoro"), tab, accent) { tab = it }
                    if (tab == 0) {
                        val presets = listOf(5, 15, 25, 45, 60, 90, 120)
                        Choices(presets.map { "${it}m" }, presets.indexOf(minutes), accent) { minutes = presets[it] }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedButton({ minutes-- }, enabled = minutes > 1, border = HairlineStrong) { Text("−") }
                            Text("$minutes min", style = Counter)
                            OutlinedButton({ minutes++ }, enabled = minutes < 180, border = HairlineStrong) { Text("+") }
                        }
                        OutlinedTextField(
                            quickLabel,
                            { quickLabel = it.take(48) },
                            label = { Text("Intention (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-activate shields during focus", Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                            Switch(autoShield, { on -> scope.launch { repo.update { it.set("autoShieldFocus", on) } } })
                        }
                        Button(
                            {
                                scope.launch {
                                    repo.focus(ctx, null, minutes, quickLabel)
                                    view.pulse(Feedback.Confirm)
                                    expanded = false
                                }
                            },
                            Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                        ) { Text("Begin focus") }
                    } else {
                        val selectedPreset = pomodoroPresets.indexOfFirst {
                            it.focusMinutes == pFocus && it.shortBreakMinutes == pShort && it.totalCycles == pCycles
                        }
                        Choices(pomodoroPresets.map { it.label }, selectedPreset, accent) { idx ->
                            val preset = pomodoroPresets[idx]
                            pFocus = preset.focusMinutes
                            pShort = preset.shortBreakMinutes
                            pLong = preset.longBreakMinutes
                            pCycles = preset.totalCycles
                        }
                        OutlinedTextField(
                            pLabel,
                            { pLabel = it.take(48) },
                            label = { Text("Focus label (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStepper("Focus", "${pFocus}m", { pFocus = (pFocus - 5).coerceAtLeast(1) }, { pFocus = (pFocus + 5).coerceAtMost(180) }, Modifier.weight(1f))
                            MiniStepper("Break", "${pShort}m", { pShort = (pShort - 1).coerceAtLeast(1) }, { pShort = (pShort + 1).coerceAtMost(60) }, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStepper("Long", "${pLong}m", { pLong = (pLong - 5).coerceAtLeast(5) }, { pLong = (pLong + 5).coerceAtMost(90) }, Modifier.weight(1f))
                            MiniStepper("Cycles", "$pCycles", { pCycles = (pCycles - 1).coerceAtLeast(1) }, { pCycles = (pCycles + 1).coerceAtMost(12) }, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-activate shields during focus", Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                            Switch(autoShield, { on -> scope.launch { repo.update { it.set("autoShieldFocus", on) } } })
                        }
                        Text(
                            "Earns +${pomodoroRewardMinutes(pFocus)}m pass per completed focus cycle (1–180m work). Shields ${if (prefs.paused) if (autoShield) "will unpause for this session" else "are currently paused" else "stay active"}.",
                            color = Muted,
                            fontSize = 12.sp
                        )
                        Button(
                            {
                                scope.launch {
                                    repo.beginPomodoro(ctx, pFocus, pShort, pLong, pCycles, pLabel)
                                    view.pulse(Feedback.Confirm)
                                    expanded = false
                                    onOpenDeepFocus()
                                }
                            },
                            Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                        ) { Text("Start Deep Focus") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStepper(
    label: String,
    value: String,
    minus: () -> Unit,
    plus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CardElevated)
            .border(Hairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = Muted, fontSize = 11.sp)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(minus, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) {
                Text("−", fontSize = 18.sp, color = Primary)
            }
            Text(value, style = Counter, fontSize = 13.sp, color = Primary)
            TextButton(plus, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) {
                Text("+", fontSize = 18.sp, color = Primary)
            }
        }
    }
}

@Composable
fun DeepFocusOverlay(
    repo: Repository,
    habits: List<Habit>,
    prefs: Preferences,
    now: Long,
    onOpenJournal: () -> Unit = {},
    onMinimize: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val view = LocalView.current
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current

    val pomo = remember(prefs.extra) { prefs.pomodoro() }
    val quickEnd = prefs.number("end")
    val quickLength = prefs.number("focusLength").coerceAtLeast(1L)
    val isPomo = pomo.isActive || pomo.phase == FocusPhase.COMPLETE
    val isQuick = !isPomo && quickEnd > now

    val seconds = when {
        pomo.isActive -> (pomo.remainingMillis(now) + 999) / 1000
        isQuick -> (quickEnd - now + 999) / 1000
        else -> 0L
    }
    val rawProgress = when {
        pomo.isActive -> pomo.progress(now)
        pomo.phase == FocusPhase.COMPLETE -> 1f
        isQuick -> (1f - (quickEnd - now).toFloat() / (quickLength * 60_000f)).coerceIn(0f, 1f)
        else -> 1f
    }
    val progress by animateFloatAsState(rawProgress, if (reduced) snap() else motion, label = "deepProgress")

    val phaseColor = when {
        pomo.phase == FocusPhase.SHORT_BREAK || pomo.phase == FocusPhase.LONG_BREAK -> Sky
        pomo.isPaused -> Amber
        else -> accent
    }
    val phaseTitle = when {
        pomo.phase == FocusPhase.FOCUS -> "FOCUS"
        pomo.phase == FocusPhase.SHORT_BREAK -> "SHORT BREAK"
        pomo.phase == FocusPhase.LONG_BREAK -> "LONG BREAK"
        pomo.phase == FocusPhase.COMPLETE -> "SESSION COMPLETE"
        isQuick -> "FOCUS"
        else -> "READY"
    }
    val focusHabit = habits.find { it.id == prefs.number("focus") }
    val title = when {
        isPomo -> pomo.label
        focusHabit != null -> focusHabit.title
        isQuick -> prefs.option("focusLabel").ifBlank { "Deep Focus" }
        else -> "Deep Focus"
    }

    val breathe = if (!reduced && (pomo.isActive && !pomo.isPaused || isQuick)) {
        val transition = rememberInfiniteTransition(label = "breathe")
        transition.animateFloat(
            initialValue = 0.04f,
            targetValue = 0.14f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
            label = "glow"
        ).value
    } else 0.07f

    var confirmEnd by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Badge(
                    when {
                        isPomo -> "Cycle ${pomo.currentCycle} of ${pomo.totalCycles}"
                        isQuick -> "${quickLength}m session"
                        else -> "No active timer"
                    },
                    phaseColor
                )
                Spacer(Modifier.weight(1f))
                TextButton(onMinimize) { Text(if (isPomo || isQuick) "Minimize" else "Close", color = SecondaryText) }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(phaseTitle, color = phaseColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Primary)

                Box(Modifier.size(276.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val s = 12.dp.toPx()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerTickR = size.minDimension / 2f - 2.dp.toPx()
                        drawCircle(Brush.radialGradient(listOf(Color.Transparent, phaseColor.copy(alpha = breathe), Color.Transparent), radius = size.width / 2))
                        // Subtle minimalist radial tick marks for 120Hz OLED dial precision.
                        for (t in 0 until 60) {
                            val angle = Math.toRadians((t * 6 - 90).toDouble())
                            val major = t % 5 == 0
                            val inner = outerTickR - (if (major) 7.dp.toPx() else 3.dp.toPx())
                            drawLine(
                                color = if (t / 60f <= progress) phaseColor.copy(alpha = if (major) 0.65f else 0.35f)
                                else Color(0xFF23232A),
                                start = Offset(cx + (cos(angle) * inner).toFloat(), cy + (sin(angle) * inner).toFloat()),
                                end = Offset(cx + (cos(angle) * outerTickR).toFloat(), cy + (sin(angle) * outerTickR).toFloat()),
                                strokeWidth = if (major) 1.6.dp.toPx() else 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        val rect = Size(size.width - 4.2f * s, size.height - 4.2f * s)
                        val offset = Offset(2.1f * s, 2.1f * s)
                        drawArc(phaseColor.copy(alpha = 0.12f), -90f, 360f, false, offset, rect, style = Stroke(s))
                        for (halo in 1..3) {
                            drawArc(
                                phaseColor.copy(alpha = 0.045f), -90f, 360f * progress, false, offset, rect,
                                style = Stroke(s + halo * 6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        drawArc(phaseColor, -90f, 360f * progress, false, offset, rect, style = Stroke(s, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val clock = if (pomo.phase == FocusPhase.COMPLETE || (!isPomo && !isQuick)) "00:00"
                        else if (seconds >= 3600L) "%d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60)
                        else "%02d:%02d".format(seconds / 60, seconds % 60)
                        AnimatedContent(
                            targetState = clock,
                            transitionSpec = {
                                if (reduced) fadeIn(snap()) togetherWith fadeOut(snap())
                                else fadeIn(tween(140)) togetherWith fadeOut(tween(100))
                            },
                            label = "clock"
                        ) { displayed ->
                            Text(
                                displayed,
                                style = Counter,
                                fontSize = if (displayed.length > 5) 36.sp else 48.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Primary
                            )
                        }
                        Text(
                            when {
                                pomo.isPaused -> "Paused"
                                pomo.phase == FocusPhase.FOCUS -> "Stay with the work"
                                pomo.phase == FocusPhase.SHORT_BREAK -> "Step away & breathe"
                                pomo.phase == FocusPhase.LONG_BREAK -> "Well earned rest"
                                pomo.phase == FocusPhase.COMPLETE -> "${pomo.completedFocusCycles} cycles finished"
                                isQuick -> "Keep going"
                                else -> "Start a session in Today"
                            },
                            color = Muted,
                            fontSize = 13.sp
                        )
                    }
                }

                if (isPomo) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (i in 1..pomo.totalCycles) {
                            val done = i <= pomo.completedFocusCycles
                            val active = i == pomo.currentCycle && pomo.isActive
                            Box(
                                Modifier
                                    .size(if (active) 12.dp else 9.dp)
                                    .clip(CircleShape)
                                    .background(when { done -> accent; active -> phaseColor.copy(alpha = 0.55f); else -> CellEmpty })
                                    .border(1.dp, if (active) phaseColor else Color.Transparent, CircleShape)
                                    .semantics { contentDescription = "Cycle $i" }
                            )
                        }
                    }
                    Text(
                        "+${pomodoroRewardMinutes(pomo.focusMinutes)}m pass per completed focus cycle",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(if (prefs.paused) "Shields paused" else "Shields active", if (prefs.paused) Amber else Muted)
                    Badge("＋ Journal thought", SecondaryText, onOpenJournal)
                }
            }

            Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pomo.isActive) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { scope.launch { view.pulse(Feedback.Tick); repo.togglePomodoroPause(ctx) } },
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = phaseColor, contentColor = Color.Black)
                        ) {
                            Icon(if (pomo.isPaused) Glyphs.Play else Glyphs.Pause, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (pomo.isPaused) "Resume" else "Pause", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { scope.launch { view.pulse(Feedback.Tick); repo.skipPomodoro(ctx) } },
                            modifier = Modifier.heightIn(min = 52.dp),
                            border = HairlineStrong
                        ) {
                            Icon(Glyphs.Skip, null, Modifier.size(18.dp), tint = Primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Skip", color = Primary)
                        }
                    }
                    OutlinedButton(
                        onClick = { confirmEnd = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        border = Hairline
                    ) { Text("End session", color = Coral) }
                } else if (isQuick) {
                    OutlinedButton(
                        onClick = { confirmEnd = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        border = HairlineStrong
                    ) { Text("Cancel timer", color = Coral) }
                } else {
                    Button(
                        onClick = {
                            scope.launch {
                                if (pomo.phase == FocusPhase.COMPLETE) repo.endPomodoro(ctx)
                                onMinimize()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                    ) { Text(if (pomo.phase == FocusPhase.COMPLETE) "Done" else "Back to Today", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            containerColor = CardBlack,
            title = { Text("End focus session?") },
            text = { Text("Completed cycles keep their earned passes. Elapsed minutes are logged in your focus history without awarding an unfinished cycle pass.") },
            confirmButton = {
                TextButton({
                    confirmEnd = false
                    scope.launch {
                        if (pomo.isActive) repo.endPomodoro(ctx) else repo.cancelFocus(ctx)
                        onMinimize()
                    }
                }) { Text("End", color = Coral) }
            },
            dismissButton = {
                TextButton({ confirmEnd = false }) { Text("Keep going", color = Primary) }
            }
        )
    }
}
