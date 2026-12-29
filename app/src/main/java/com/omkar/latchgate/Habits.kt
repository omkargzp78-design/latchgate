package com.omkar.latchgate

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Today(
    repo: Repository,
    habits: List<Habit>,
    completions: List<HabitCompletion>,
    ledger: List<Entry>,
    today: LocalDate,
    now: Long,
    p: Preferences,
    onOpenDeepFocus: () -> Unit,
    replay: () -> Unit,
    groups: List<RewardGroup> = emptyList(),
    onOpenSettings: () -> Unit = {},
    scoreResult: FocusScoreResult? = null,
    scoreDeltaWeek: Int? = null,
    focusMinutesToday: Int = 0,
    activeSpace: SpaceScheduleInput? = null,
    briefing: MorningBriefingData? = null,
    onOpenScore: () -> Unit = {},
    onOpenSpaces: () -> Unit = {},
    onOpenBriefing: () -> Unit = {},
    onOpenReflection: () -> Unit = {},
    onOpenTimeline: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenGarden: () -> Unit = {},
    onOpenStudy: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenHabitTab: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val view = LocalView.current
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current
    val hourNow = remember(now) { Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour }
    val greeting = remember(hourNow, p.extra) { greetingForHour(hourNow, p.option("userName")) }

    val scheduledHabits = remember(habits, today) { habits.filter { scheduledOn(it.daysMask, today) } }
    val offTodayHabits = remember(habits, today) { habits.filter { !scheduledOn(it.daysMask, today) } }
    val done = scheduledHabits.count { it.isCompletedToday }
    val targetCount = scheduledHabits.size
    val datesByHabit = remember(completions) {
        completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { c.habitId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.toSet() }
    }
    val activeDays = remember(ledger, completions) {
        val rewardDays = ledger.filter { it.deltaPasses > 0 }.map {
            Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        }
        val habitDays = completions.mapNotNull { parseDateKey(it.dateKey) }
        (rewardDays + habitDays).toSet()
    }
    val streak = remember(activeDays, today) { computeGlobalStreak(activeDays, today) }

    val quickSeconds = ((p.number("end") - now + 999) / 1000).coerceAtLeast(0)
    val pomo = remember(p.extra) { p.pomodoro() }
    val anyFocusActive = quickSeconds > 0 || pomo.isActive

    // Hero greeting with subtle ambient accent wash
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(90.dp)) {
            drawCircle(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.5f, 0f),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.5f, 0f)
            )
        }
        Column(Modifier.padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(greeting, style = displayHeadingStyle(26f), fontWeight = FontWeight.Bold, color = Primary)
            Text(
                if (activeSpace != null) "${activeSpace.name} active · Stay intentional"
                else "Ready for another productive day?",
                color = SecondaryText, fontSize = 14.sp
            )
        }
    }

    val order = remember(p.extra) { p.todayOrder() }
    val showScore = p.option("scoreEnabled") != "false" && p.sectionVisible("showScore")
    val showStats = p.sectionVisible("showStats")
    val showSpace = p.sectionVisible("showSpace")
    val showFocus = p.sectionVisible("showFocus")
    val showBriefing = p.sectionVisible("showBriefing")
    val showHabits = p.sectionVisible("showHabits")
    val showGarden = p.sectionVisible("showGarden")
    val showAch = p.option("achievementsEnabled") != "false"
    var briefingExpanded by rememberSaveable { mutableStateOf(false) }
    var focusExpanded by rememberSaveable { mutableStateOf(false) }

    order.forEach { sec ->
        when (sec) {
            "score" -> if (showScore) {
                val targetArc = ((scoreResult?.score ?: 0) / 100f).coerceIn(0f, 1f)
                val arc by animateFloatAsState(targetArc, if (reduced) snap() else motion, label = "heroScore")
                Panel(modifier = Modifier.clickable { view.pulse(Feedback.Tick); onOpenScore() }) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val s = 11.dp.toPx()
                                drawCircle(Brush.radialGradient(listOf(Color.Transparent, accent.copy(0.08f), Color.Transparent), radius = size.width / 2))
                                val rect = Size(size.width - 2.6f * s, size.height - 2.6f * s)
                                val offset = Offset(1.3f * s, 1.3f * s)
                                drawArc(accent.copy(alpha = 0.13f), -90f, 360f, false, offset, rect, style = Stroke(s))
                                if (scoreResult != null) {
                                    drawArc(accent, -90f, 360f * arc, false, offset, rect, style = Stroke(s, cap = StrokeCap.Round))
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(scoreResult?.score?.toString() ?: "—", style = Counter, fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Primary)
                                Text("Focus Score", color = SecondaryText, fontSize = 11.sp)
                            }
                        }
                        Text(
                            when {
                                scoreDeltaWeek != null && scoreDeltaWeek > 0 -> "↑ $scoreDeltaWeek points vs last week"
                                scoreDeltaWeek != null && scoreDeltaWeek < 0 -> "↓ ${-scoreDeltaWeek} points vs last week"
                                streak > 0 -> "${streak}d streak · Tap for breakdown"
                                else -> "Tap for score breakdown"
                            },
                            color = if ((scoreDeltaWeek ?: 0) > 0 || streak > 0) accent else Muted,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            "stats" -> if (showStats) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Panel(Modifier.weight(1f).clickable { view.pulse(Feedback.Tick); onOpenTimeline() }) {
                        Text(formatMinutesCompact(focusMinutesToday), style = Counter, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = accent)
                        Text("Deep Focus", color = SecondaryText, fontSize = 12.sp)
                    }
                    Panel(Modifier.weight(1f).clickable { view.pulse(Feedback.Tick); onOpenHabitTab() }) {
                        Text(if (targetCount == 0) "Rest" else "$done / $targetCount", style = Counter, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Primary)
                        Text("Habits", color = SecondaryText, fontSize = 12.sp)
                    }
                }
            }
            "space" -> if (showSpace) {
                Text("ACTIVE SPACE", Modifier.padding(top = 10.dp, bottom = 2.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Muted)
                val spCol = activeSpace?.let { habitColor(it.colorIndex) } ?: accent
                Panel(
                    modifier = Modifier.clickable { view.pulse(Feedback.Tick); onOpenSpaces() },
                    border = if (activeSpace != null) BorderStroke(1.dp, spCol.copy(alpha = 0.45f)) else Hairline
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HabitIconBadge(habitIcon(activeSpace?.iconKey ?: "timer"), spCol, activeSpace != null, size = 38.dp, showCheckWhenCompleted = false)
                        Column(Modifier.weight(1f)) {
                            Text(activeSpace?.name ?: "No active space", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                activeSpace?.let {
                                    val sc = shieldedCount(it.appPolicies)
                                    "$sc ${if (sc == 1) "app" else "apps"} shielded" + if (it.focusMinutes > 0) " · ${it.focusMinutes}m timer" else ""
                                } ?: "Tap to configure Study, Sleep & Personal",
                                color = Muted, fontSize = 12.sp
                            )
                        }
                        Text("›", color = Muted, fontSize = 22.sp)
                    }
                }
            }
            "focus" -> if (showFocus) {
                if (anyFocusActive || focusExpanded) {
                    FocusCard(repo, habits, p, now, onOpenDeepFocus)
                } else {
                    val ctaMins = activeSpace?.focusMinutes?.takeIf { it > 0 } ?: 25
                    Button(
                        onClick = { view.pulse(Feedback.Tick); focusExpanded = true },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).heightIn(min = 54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                    ) {
                        Text("▶   Start Focus Session (${ctaMins}m)", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            "briefing" -> if (showBriefing && briefing != null) {
                val isEvening = hourNow >= 18
                Panel(modifier = Modifier.clickable { briefingExpanded = !briefingExpanded }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (isEvening) "Evening Reflection" else "Morning Briefing", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(briefing.headline, color = SecondaryText, fontSize = 12.sp)
                        }
                        Text(if (briefingExpanded) "▴" else "▾", color = Muted)
                    }
                    AnimatedVisibility(visible = briefingExpanded) {
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onOpenBriefing, Modifier.weight(1f), border = HairlineStrong) { Text("Briefing", color = accent, fontSize = 12.sp) }
                            OutlinedButton(onOpenReflection, Modifier.weight(1f), border = HairlineStrong) { Text("Reflect", color = Primary, fontSize = 12.sp) }
                            OutlinedButton(onOpenJournal, Modifier.weight(1f), border = HairlineStrong) { Text("Journal", color = SecondaryText, fontSize = 12.sp) }
                        }
                    }
                }
            }
            "garden" -> if (showGarden || showAch) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showGarden) OutlinedButton(onOpenGarden, Modifier.weight(1f), border = HairlineStrong) { Text("Garden", color = accent, fontSize = 12.sp) }
                    OutlinedButton(onOpenStudy, Modifier.weight(1f), border = HairlineStrong) { Text("Study", color = Primary, fontSize = 12.sp) }
                    if (showAch) OutlinedButton(onOpenAchievements, Modifier.weight(1f), border = HairlineStrong) { Text("Badges", color = SecondaryText, fontSize = 12.sp) }
                }
            }
            "habits" -> if (showHabits) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("TODAY’S ROUTINE", Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Muted)
                    Text("Swipe → to complete", color = Muted.copy(alpha = 0.7f), fontSize = 10.sp)
                }
                if (habits.isEmpty()) {
                    Panel { Text("Add your first daily goal in Habits.", color = SecondaryText) }
                } else if (scheduledHabits.isEmpty()) {
                    Panel { Text("Rest day — all your habits are scheduled for other days.", color = SecondaryText) }
                }
                scheduledHabits.forEach { h ->
                    key(h.id) {
                        val hStreak = remember(datesByHabit, h.id, h.daysMask, today) {
                            computeHabitStreak(datesByHabit[h.id].orEmpty(), h.daysMask, today)
                        }
                        val groupLabel = remember(groups, h.ruleGroupId) {
                            h.ruleGroupId?.let { gid -> groups.find { it.id == gid }?.name ?: "Group" }
                        }
                        var swipeOffset by remember { mutableFloatStateOf(0f) }
                        fun completeHabit() {
                            scope.launch {
                                when (h.category) {
                                    Category.FOCUS_TIMER -> if (!anyFocusActive) {
                                        repo.focus(ctx, h)
                                        view.pulse(Feedback.Confirm)
                                    }
                                    Category.GOOD_APP -> ctx.packageManager.getLaunchIntentForPackage(h.targetPackageName.orEmpty())?.let { ctx.startActivity(it) }
                                    else -> {
                                        val completed = repo.dao.advance(h.id, null, dayStart(today))
                                        view.pulse(if (completed) Feedback.Confirm else Feedback.Tick)
                                        repo.syncWidgets()
                                        repo.syncReminders()
                                    }
                                }
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .graphicsLayer { translationX = swipeOffset }
                                .pointerInput(h.id, h.isCompletedToday) {
                                    if (!h.isCompletedToday) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (swipeOffset > 120f) completeHabit()
                                                swipeOffset = 0f
                                            },
                                            onDragCancel = { swipeOffset = 0f },
                                            onHorizontalDrag = { _, delta ->
                                                swipeOffset = (swipeOffset + delta).coerceIn(0f, 180f)
                                            }
                                        )
                                    }
                                }
                                .combinedClickable(
                                    onClick = { if (!h.isCompletedToday) completeHabit() },
                                    onLongClick = { view.pulse(Feedback.Tick); onOpenHabitTab() }
                                )
                        ) {
                            TodayHabitCard(h, hStreak.current, groupLabel, anyFocusActive, accent, reduced) { completeHabit() }
                        }
                    }
                }
            }
        }
    }

    var showOff by rememberSaveable { mutableStateOf(false) }
    if (offTodayHabits.isNotEmpty()) {
        TextButton({ showOff = !showOff }, Modifier.padding(top = 4.dp)) {
            Text(
                "${if (showOff) "▾" else "▸"} OFF TODAY · ${offTodayHabits.size}",
                color = Muted,
                fontSize = 12.sp
            )
        }
        AnimatedVisibility(
            visible = showOff,
            enter = if (reduced) fadeIn() else expandVertically() + fadeIn(),
            exit = if (reduced) fadeOut() else shrinkVertically() + fadeOut()
        ) {
            Column {
                offTodayHabits.forEach { h ->
                    key(h.id) {
                        val hStreak = remember(datesByHabit, h.id, h.daysMask, today) {
                            computeHabitStreak(datesByHabit[h.id].orEmpty(), h.daysMask, today)
                        }
                        val groupLabel = remember(groups, h.ruleGroupId) {
                            h.ruleGroupId?.let { gid -> groups.find { it.id == gid }?.name ?: "Group" }
                        }
                        TodayHabitCard(h, hStreak.current, groupLabel, anyFocusActive, accent, reduced) {
                            scope.launch {
                                when (h.category) {
                                    Category.FOCUS_TIMER -> if (!anyFocusActive) repo.focus(ctx, h)
                                    Category.GOOD_APP -> ctx.packageManager.getLaunchIntentForPackage(h.targetPackageName.orEmpty())?.let { ctx.startActivity(it) }
                                    else -> if (repo.dao.advance(h.id, null, dayStart(today))) {
                                        view.pulse(Feedback.Confirm)
                                        repo.syncWidgets()
                                        repo.syncReminders()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(replay) { Text("Replay intro & permissions", color = SecondaryText) }
        TextButton(onOpenSettings) { Text("Settings", color = accent) }
    }
}

@Composable
private fun TodayHabitCard(
    h: Habit,
    streakDays: Int,
    groupLabel: String?,
    focusBusy: Boolean,
    accent: Color,
    reduced: Boolean,
    onClick: () -> Unit
) {
    val color = habitColor(h.colorIndex)
    val checkScale by animateFloatAsState(if (h.isCompletedToday && !reduced) 1.03f else 1f, motion, label = "doneScale")
    val borderColor by animateColorAsState(
        if (h.isCompletedToday) color.copy(alpha = 0.35f) else Color(0xFF1C1C21),
        if (reduced) snap() else tween(220),
        label = "doneBorder"
    )
    Panel(border = BorderStroke(1.dp, borderColor)) {
        Row(
            Modifier
                .fillMaxWidth()
                .scale(checkScale)
                .clickable(enabled = !h.isCompletedToday && !(h.category == Category.FOCUS_TIMER && focusBusy)) { onClick() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HabitIconBadge(habitIcon(h.iconKey), color, h.isCompletedToday)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(h.title, fontSize = 17.sp, color = if (h.isCompletedToday) SecondaryText else Primary)
                if (streakDays > 0 || h.daysMask != ALL_DAYS_MASK) {
                    Text(
                        buildString {
                            if (streakDays > 0) append("${streakDays}d streak")
                            if (streakDays > 0 && h.daysMask != ALL_DAYS_MASK) append(" · ")
                            if (h.daysMask != ALL_DAYS_MASK) append(formatDays(h.daysMask))
                        },
                        color = if (streakDays > 0) color else Muted,
                        fontSize = 12.sp
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    when {
                        h.isCompletedToday -> "Completed  ✓"
                        h.category == Category.FOCUS_TIMER -> "${h.targetValue}m  ▶"
                        else -> "${h.currentValue} / ${h.targetValue}" + if (h.category == Category.GOOD_APP) "m" else "  ◯"
                    },
                    style = Counter,
                    color = if (h.isCompletedToday) color else Primary
                )
                Badge(
                    groupLabel ?: "+${h.rewardMinutes}m",
                    if (h.isCompletedToday) Muted else accent
                )
            }
        }
        if (h.category == Category.GOOD_APP || (h.targetValue > 1 && h.category != Category.FOCUS_TIMER)) {
            LinearProgressIndicator(
                progress = { (h.currentValue.toFloat() / h.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                color = color,
                trackColor = Color(0xFF202025)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Habits(
    repo: Repository,
    habits: List<Habit>,
    completions: List<HabitCompletion>,
    targets: List<Target>,
    prefs: Preferences,
    today: LocalDate,
    groups: List<RewardGroup> = emptyList(),
    reminders: List<HabitReminder> = emptyList(),
    nfcState: NfcAvailability = NfcAvailability.NOT_SUPPORTED,
    scanningTagActive: Boolean = false,
    onRequestNfcScan: ((String) -> Unit) -> Unit = {},
    onCancelNfcScan: () -> Unit = {},
    onOpenChains: () -> Unit = {}
) {
    val accent = LocalAccent.current
    val view = LocalView.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Habit?>(null) }
    var inspecting by remember { mutableStateOf<Habit?>(null) }
    var remove by remember { mutableStateOf<Habit?>(null) }
    var reordering by rememberSaveable { mutableStateOf(false) }

    val datesByHabit = remember(completions) {
        completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { c.habitId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.toSet() }
    }

    Choices(listOf("All") + sources, filter, accent) {
        filter = it
        if (it != 0) reordering = false
    }

    if (!reordering) {
        GroupsSection(repo = repo, groups = groups, habits = habits, today = today)
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
        if (!reordering) {
            OutlinedButton(onOpenChains, border = HairlineStrong) { Text("Chains", color = SecondaryText) }
        }
        if (filter == 0 && habits.size >= 2) {
            OutlinedButton(
                onClick = { view.pulse(Feedback.Tick); reordering = !reordering },
                border = if (reordering) BorderStroke(1.dp, accent) else HairlineStrong
            ) {
                Text(if (reordering) "Done" else "Reorder", color = if (reordering) accent else Primary)
            }
        }
        if (!reordering) {
            Button(
                { editing = null; sheet = true },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) { Text("＋ Habit") }
        }
    }

    if (reordering) {
        val draft = remember { mutableStateListOf<Habit>() }
        var draggingId by remember { mutableStateOf<Long?>(null) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        val rowHeightPx = with(LocalDensity.current) { 78.dp.toPx() }
        LaunchedEffect(habits, draggingId) {
            if (draggingId == null) {
                draft.clear()
                draft.addAll(habits)
            }
        }

        fun persistOrder() {
            val ids = draft.map { it.id }
            scope.launch {
                repo.dao.reorder(ids)
                repo.syncWidgets()
            }
        }
        fun swap(from: Int, to: Int) {
            if (from !in draft.indices || to !in draft.indices || from == to) return
            val item = draft.removeAt(from)
            draft.add(to, item)
            view.pulse(Feedback.Tick)
        }

        Text("Drag a handle or use the arrows to set your daily order.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        draft.forEachIndexed { index, h ->
            key(h.id) {
                val color = habitColor(h.colorIndex)
                val isDragging = draggingId == h.id
                Panel(
                    modifier = Modifier.graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        shadowElevation = if (isDragging) 12f else 0f
                    },
                    border = if (isDragging) BorderStroke(1.dp, color) else Hairline,
                    color = if (isDragging) CardElevated else CardBlack
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .semantics { contentDescription = "Drag ${h.title}" }
                                .pointerInput(h.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingId = h.id
                                            dragOffsetY = 0f
                                            view.pulse(Feedback.Tick)
                                        },
                                        onDragEnd = {
                                            draggingId = null
                                            dragOffsetY = 0f
                                            persistOrder()
                                        },
                                        onDragCancel = {
                                            draggingId = null
                                            dragOffsetY = 0f
                                            draft.clear()
                                            draft.addAll(habits)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val currentIdx = draft.indexOfFirst { it.id == h.id }
                                            if (dragOffsetY > rowHeightPx && currentIdx < draft.lastIndex) {
                                                swap(currentIdx, currentIdx + 1)
                                                dragOffsetY -= rowHeightPx
                                            } else if (dragOffsetY < -rowHeightPx && currentIdx > 0) {
                                                swap(currentIdx, currentIdx - 1)
                                                dragOffsetY += rowHeightPx
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Glyphs.Drag, null, Modifier.size(20.dp), tint = if (isDragging) color else Muted)
                        }
                        HabitIconBadge(habitIcon(h.iconKey), color, h.isCompletedToday, size = 34.dp)
                        Column(Modifier.weight(1f)) {
                            Text(h.title, fontSize = 16.sp, maxLines = 1)
                            Text(formatDays(h.daysMask), fontSize = 12.sp, color = Muted)
                        }
                        IconButton(
                            onClick = { swap(index, index - 1); persistOrder() },
                            enabled = index > 0,
                            modifier = Modifier.size(36.dp).semantics { contentDescription = "Move ${h.title} up" }
                        ) { Icon(Glyphs.ArrowUp, null, Modifier.size(18.dp), tint = if (index > 0) Primary else Untyped) }
                        IconButton(
                            onClick = { swap(index, index + 1); persistOrder() },
                            enabled = index < draft.lastIndex,
                            modifier = Modifier.size(36.dp).semantics { contentDescription = "Move ${h.title} down" }
                        ) { Icon(Glyphs.ArrowDown, null, Modifier.size(18.dp), tint = if (index < draft.lastIndex) Primary else Untyped) }
                    }
                }
            }
        }
    } else {
        habits.filter { filter == 0 || it.category.ordinal == filter - 1 }.forEach { h ->
            key(h.id) {
                val color = habitColor(h.colorIndex)
                val streak = remember(datesByHabit, h.id, h.daysMask, today) {
                    computeHabitStreak(datesByHabit[h.id].orEmpty(), h.daysMask, today)
                }
                Panel {
                    Row(
                        Modifier.fillMaxWidth().clickable { inspecting = h },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HabitIconBadge(habitIcon(h.iconKey), color, h.isCompletedToday)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(h.title, fontSize = 18.sp)
                            Text("${sources[h.category.ordinal]}  ·  Target ${h.targetValue}", color = SecondaryText, fontSize = 13.sp)
                        }
                        if (streak.current > 0) {
                            Badge("${streak.current}d", color)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val grp = remember(groups, h.ruleGroupId) { h.ruleGroupId?.let { id -> groups.find { it.id == id } } }
                        Badge(
                            if (grp != null) grp.name else "+${h.rewardMinutes}m Pass",
                            if (grp != null) habitColor(grp.colorIndex) else accent
                        )
                        if (h.nfcTagId.isNotEmpty()) {
                            Badge("NFC", SecondaryText)
                        }
                        if (h.daysMask != ALL_DAYS_MASK) {
                            Badge(formatDays(h.daysMask), SecondaryText)
                        }
                        Spacer(Modifier.weight(1f))
                        if (prefs.number("focus") == h.id && prefs.number("end") > 0) {
                            Badge("In focus", Amber)
                        } else {
                            TextButton({ editing = h; sheet = true }) { Text("Edit", color = accent) }
                            TextButton({ remove = h }) { Text("Remove", color = Coral) }
                        }
                    }
                }
            }
        }
    }

    inspecting?.let { h ->
        HabitDetailSheet(
            habit = h,
            completions = completions,
            today = today,
            onEdit = {
                inspecting = null
                editing = h
                sheet = true
            },
            onClose = { inspecting = null }
        )
    }

    remove?.let { h ->
        AlertDialog(
            onDismissRequest = { remove = null },
            containerColor = CardBlack,
            title = { Text("Remove ${h.title}?") },
            text = { Text("Past completion marks remain in your calendar.") },
            confirmButton = {
                TextButton({
                    scope.launch {
                        reminders.filter { it.habitId == h.id }.forEach { ReminderScheduler.cancelReminder(ctx, it.id) }
                        repo.dao.deleteHabitAndReminders(h.id)
                        repo.syncWidgets()
                        repo.syncReminders()
                    }
                    remove = null
                }) { Text("Remove", color = Coral) }
            },
            dismissButton = { TextButton({ remove = null }) { Text("Cancel", color = Primary) } }
        )
    }

    if (sheet) ModalBottomSheet(
        { onCancelNfcScan(); sheet = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CardBlack
    ) {
        val original = editing
        var source by remember { mutableIntStateOf(original?.category?.ordinal ?: -1) }
        var title by remember { mutableStateOf(original?.title.orEmpty()) }
        var target by remember { mutableIntStateOf(original?.targetValue ?: 1) }
        var reward by remember { mutableIntStateOf(listOf(10, 15, 30).indexOf(original?.rewardMinutes ?: 15).coerceAtLeast(0)) }
        var pkg by remember { mutableStateOf(targets.find { it.pkg == original?.targetPackageName }) }
        var selectedGroupId by remember { mutableStateOf(original?.ruleGroupId) }
        var nfcTagId by remember { mutableStateOf(original?.nfcTagId.orEmpty()) }
        var iconKey by remember { mutableStateOf(original?.iconKey ?: "check") }
        var colorIndex by remember { mutableIntStateOf(original?.colorIndex ?: 0) }
        var daysMask by remember { mutableIntStateOf(original?.daysMask ?: ALL_DAYS_MASK) }
        val chosenColor = habitColor(colorIndex)

        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (source < 0) "Choose a source" else sources[source], fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (source < 0) sources.indices.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { i ->
                        OutlinedButton(
                            {
                                source = i
                                target = if (i == 0) 25 else if (i == 1) 20 else 1
                                iconKey = when (i) { 0 -> "timer"; 1 -> "book"; 2 -> "heart"; 3 -> "code"; else -> "check" }
                            },
                            Modifier.weight(1f).height(68.dp),
                            border = HairlineStrong
                        ) { Text(sources[i], color = Primary) }
                    }
                }
            } else {
                if (source == 1 && original == null) {
                    var query by remember { mutableStateOf("") }
                    val search = remember(targets) { AppSearch(targets) }
                    val matches = remember(search, query) { search.matches(query) }
                    val focus = LocalFocusManager.current
                    OutlinedTextField(
                        query, { query = it.take(100); pkg = null },
                        label = { Text(pkg?.label ?: "Find an app") }, singleLine = true,
                        trailingIcon = { if (query.isNotEmpty()) TextButton({ query = "" }) { Text("Clear") } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (query.isNotBlank() && matches.isEmpty()) Text("No close matches. Try fewer letters.", color = SecondaryText)
                    if (pkg == null) matches.take(5).forEach { t ->
                        TextButton({ pkg = t; title = t.label; query = ""; focus.clearFocus() }) { Text(t.label, color = Primary) }
                    }
                }
                if (source >= 2) Text("Manual check-in", color = Muted)
                OutlinedTextField(title, { title = it.take(45) }, label = { Text("Habit name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                // Icon picker
                Text("Icon", color = Muted, fontSize = 12.sp)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    habitIconOptions.forEach { opt ->
                        val selected = opt.key == iconKey
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) chosenColor.copy(alpha = 0.18f) else CardElevated)
                                .border(1.dp, if (selected) chosenColor else Color(0xFF23232B), RoundedCornerShape(12.dp))
                                .semantics { contentDescription = opt.label }
                                .clickable { view.pulse(Feedback.Tick); iconKey = opt.key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(opt.icon, null, Modifier.size(20.dp), tint = if (selected) chosenColor else SecondaryText)
                        }
                    }
                }

                // Color picker
                Text("Color", color = Muted, fontSize = 12.sp)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    habitColorOptions.forEachIndexed { idx, opt ->
                        val selected = idx == colorIndex
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(opt.color.copy(alpha = if (selected) 1f else 0.72f))
                                .border(if (selected) 2.5.dp else 0.dp, Primary, CircleShape)
                                .semantics { contentDescription = opt.name }
                                .clickable { view.pulse(Feedback.Tick); colorIndex = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Glyphs.Check, null, Modifier.size(16.dp), tint = Color.Black)
                        }
                    }
                }

                // Weekday schedule
                Text("Schedule", color = Muted, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dayInitials.forEachIndexed { i, ch ->
                        val bit = 1 shl i
                        val on = (daysMask and bit) != 0
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (on) chosenColor.copy(alpha = 0.18f) else CardElevated)
                                .border(1.dp, if (on) chosenColor else Color(0xFF23232B), CircleShape)
                                .semantics { contentDescription = dayNames[i] }
                                .clickable {
                                    view.pulse(Feedback.Tick)
                                    val next = daysMask xor bit
                                    if (next != 0) daysMask = next
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ch, color = if (on) chosenColor else Muted, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Every day" to ALL_DAYS_MASK, "Weekdays" to WEEKDAYS_MASK, "Weekends" to WEEKENDS_MASK).forEach { (label, mask) ->
                        Badge(label, if (daysMask == mask) chosenColor else SecondaryText) { daysMask = mask }
                    }
                }

                val minimum = (original?.currentValue ?: 0) + 1
                if (original?.isCompletedToday == true) {
                    Text("Today’s reward is settled. Target and reward unlock tomorrow.", color = Muted, fontSize = 12.sp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton({ target = (target - 1).coerceAtLeast(minimum) }, border = HairlineStrong) { Text("−") }
                        Text("  $target " + (if (source < 2) "min" else if (target == 1) "time" else "times") + "  ", style = Counter)
                        OutlinedButton({ target = (target + 1).coerceAtMost(240) }, border = HairlineStrong) { Text("+") }
                    }
                    Text("Reward group", color = Muted, fontSize = 12.sp)
                    if (groups.isEmpty()) {
                        Text("Standalone habit (create groups via ＋ Group on the Habits tab).", color = Muted, fontSize = 12.sp)
                    } else {
                        val groupLabels = listOf("Standalone") + groups.map { it.name }
                        val selIdx = selectedGroupId?.let { gid -> groups.indexOfFirst { it.id == gid } + 1 }?.takeIf { it > 0 } ?: 0
                        Choices(groupLabels, selIdx, chosenColor) { idx ->
                            selectedGroupId = if (idx == 0) null else groups[idx - 1].id
                        }
                    }
                    if (selectedGroupId == null) Choices(listOf("10m pass", "15m pass", "30m pass"), reward, chosenColor) { reward = it }
                }

                // Optional NFC tag linking for manual / health / dev check-ins
                if (source >= 2) {
                    Panel(color = CardElevated) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("NFC tag check-in", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Badge(
                                when (nfcState) {
                                    NfcAvailability.ENABLED -> "Ready"
                                    NfcAvailability.DISABLED -> "NFC off"
                                    NfcAvailability.NOT_SUPPORTED -> "No hardware"
                                },
                                when (nfcState) {
                                    NfcAvailability.ENABLED -> chosenColor
                                    NfcAvailability.DISABLED -> Amber
                                    NfcAvailability.NOT_SUPPORTED -> Muted
                                }
                            )
                        }
                        if (nfcTagId.isNotEmpty()) {
                            Text("Linked tag: ${shortTagLabel(nfcTagId)} (hashed UID only)", color = SecondaryText, fontSize = 12.sp)
                        } else {
                            Text(
                                if (nfcState == NfcAvailability.NOT_SUPPORTED) "This device has no NFC hardware. Manual check-in works normally."
                                else "Optional: link a blank NFC tag to check in on tap. Manual check-in always stays available.",
                                color = Muted, fontSize = 12.sp
                            )
                        }
                        if (scanningTagActive) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Badge("Tap an NFC tag now…", chosenColor)
                                TextButton(onCancelNfcScan) { Text("Cancel", color = SecondaryText) }
                            }
                        } else if (nfcState == NfcAvailability.ENABLED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton({
                                    onRequestNfcScan { hashed ->
                                        nfcTagId = hashed
                                        view.pulse(Feedback.Confirm)
                                    }
                                }, border = HairlineStrong) {
                                    Text(if (nfcTagId.isEmpty()) "Register tag" else "Replace tag", color = chosenColor)
                                }
                                if (nfcTagId.isNotEmpty()) {
                                    TextButton({ nfcTagId = "" }) { Text("Remove tag", color = Coral) }
                                }
                            }
                        }
                    }
                }

                // Local habit reminders (WorkManager — zero exact-alarm permissions)
                if (original != null) {
                    val habitReminders = remember(reminders, original.id) { reminders.filter { it.habitId == original.id } }
                    Panel(color = CardElevated) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Reminders", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            TextButton({
                                TimePickerDialog(ctx, { _, hour, minute ->
                                    val minOfDay = hour * 60 + minute
                                    scope.launch {
                                        repo.dao.saveReminder(
                                            HabitReminder(habitId = original.id, minuteOfDay = minOfDay, daysMask = daysMask, enabled = 1)
                                        )
                                        repo.syncReminders()
                                    }
                                }, 9, 0, true).show()
                            }) { Text("＋ Time", color = chosenColor, fontSize = 13.sp) }
                        }
                        if (habitReminders.isEmpty()) {
                            Text("No reminders set. Battery-friendly local notifications respect quiet hours and skip completed habits.", color = Muted, fontSize = 12.sp)
                        } else {
                            habitReminders.forEach { rem ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        Text(formatMinuteClock(rem.minuteOfDay), style = Counter, fontSize = 15.sp, color = if (rem.enabled == 1) Primary else Muted)
                                        Text(
                                            formatDays(rem.daysMask) + if (rem.skippedDateKey == today.toString()) " · Skipped today" else "",
                                            color = Muted, fontSize = 11.sp
                                        )
                                    }
                                    TextButton({
                                        scope.launch {
                                            repo.dao.skipReminder(rem.id, today.toString())
                                            repo.syncReminders()
                                        }
                                    }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Skip", color = SecondaryText, fontSize = 11.sp) }
                                    Switch(rem.enabled == 1, { on ->
                                        scope.launch {
                                            repo.dao.saveReminder(rem.copy(enabled = if (on) 1 else 0))
                                            repo.syncReminders()
                                        }
                                    })
                                    TextButton({
                                        scope.launch {
                                            ReminderScheduler.cancelReminder(ctx, rem.id)
                                            repo.dao.removeReminder(rem.id)
                                            repo.syncReminders()
                                        }
                                    }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("✕", color = Coral, fontSize = 13.sp) }
                                }
                            }
                        }
                    }
                } else {
                    Text("Save this habit first to add optional daily reminders.", color = Muted, fontSize = 11.sp)
                }

                Button(
                    {
                        onCancelNfcScan()
                        val grpReward = selectedGroupId?.let { gid -> groups.find { it.id == gid }?.rewardMinutes } ?: 15
                        val h = Habit(
                            title = title.trim(),
                            category = Category.entries[source],
                            targetValue = target,
                            targetPackageName = if (source == 1) pkg?.pkg else null,
                            rewardMinutes = if (selectedGroupId != null) grpReward else listOf(10, 15, 30)[reward],
                            ruleGroupId = selectedGroupId,
                            iconKey = iconKey,
                            colorIndex = colorIndex,
                            daysMask = daysMask,
                            nfcTagId = nfcTagId
                        )
                        scope.launch {
                            if (original == null) repo.dao.create(h)
                            else repo.dao.edit(original.id, h)
                            repo.syncWidgets()
                            repo.syncReminders()
                        }
                        sheet = false
                    },
                    Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    enabled = title.isNotBlank() && daysMask != 0 && (source != 1 || pkg != null || original != null),
                    colors = ButtonDefaults.buttonColors(containerColor = chosenColor, contentColor = Color.Black)
                ) { Text("Save habit", fontWeight = FontWeight.Bold) }
                TextButton({
                    onCancelNfcScan()
                    if (original != null) sheet = false else { source = -1; pkg = null; title = "" }
                }) {
                    Text(if (original == null) "Back" else "Cancel", color = SecondaryText)
                }
            }
        }
    }
}
