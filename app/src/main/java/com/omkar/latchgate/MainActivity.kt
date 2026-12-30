package com.omkar.latchgate

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class Feedback(val code: Int) {
    Tick(HapticFeedbackConstants.CLOCK_TICK),
    Confirm(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY),
    Reject(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
}

internal var feedbackMode = 0
fun View.pulse(feedback: Feedback) {
    if (feedbackMode != 2) performHapticFeedback(if (feedbackMode == 1) Feedback.Tick.code else feedback.code)
}

data class HomeState(val prefs: Preferences? = null, val passes: Int = 0, val minutes: Int = 0, val failed: Boolean = false)

class GateModel(app: android.app.Application) : AndroidViewModel(app) {
    val repository = (app as LatchApp).repository
    private val mutable = MutableStateFlow(HomeState())
    val state = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            val repo = try { repository.await() } catch (_: Exception) {
                mutable.value = HomeState(failed = true)
                return@launch
            }
            combine(repo.preferences, repo.dao.passes(), repo.dao.minutes()) { p, n, m -> HomeState(p, n, m) }
                .catch { emit(HomeState(failed = true)) }.collect { mutable.value = it }
        }
    }

    fun update(change: (Preferences) -> Preferences) {
        viewModelScope.launch {
            try {
                val repo = repository.await()
                repo.update(change)
                repo.syncWidgets()
            } catch (_: Exception) {
                mutable.value = HomeState(failed = true)
            }
        }
    }

    fun setPref(key: String, value: Any) {
        viewModelScope.launch {
            try {
                val repo = repository.await()
                repo.update { it.set(key, value) }
                if (key == "accent" || key == "widgetPrivacy") repo.syncWidgets()
                if (key == "remindersEnabled" || key == "quietHours") repo.syncReminders()
            } catch (_: Exception) {
                mutable.value = HomeState(failed = true)
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    private val deepFocusSignal = MutableStateFlow(0)
    private val openSheetSignal = MutableStateFlow<String?>(null)
    private val nfcAvailState = MutableStateFlow(NfcAvailability.NOT_SUPPORTED)
    private val nfcScanningState = MutableStateFlow(false)
    private var nfcCapture: ((String) -> Unit)? = null

    private fun handleNfcTag(tagHash: String) {
        val cb = nfcCapture
        if (cb != null) {
            nfcCapture = null
            nfcScanningState.value = false
            cb(tagHash)
            return
        }
        lifecycleScope.launch {
            runCatching {
                val repo = (application as LatchApp).repository.await()
                val habit = repo.dao.habitByNfcTag(tagHash)
                if (habit == null) {
                    Toast.makeText(this@MainActivity, "No habit linked to this NFC tag.", Toast.LENGTH_SHORT).show()
                } else if (habit.isCompletedToday && habit.lastSyncedAt >= dayStart()) {
                    Toast.makeText(this@MainActivity, "Already completed today: ${habit.title}", Toast.LENGTH_SHORT).show()
                } else {
                    val done = repo.dao.advance(habit.id, null, dayStart())
                    repo.syncWidgets()
                    repo.syncReminders()
                    window.decorView.pulse(if (done) Feedback.Confirm else Feedback.Tick)
                    Toast.makeText(
                        this@MainActivity,
                        if (done) "Checked in: ${habit.title}" else "Progress logged: ${habit.title}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val avail = nfcAvailability(this)
        nfcAvailState.value = avail
        if (avail == NfcAvailability.ENABLED) {
            NfcReaderController.enable(this, ::handleNfcTag)
        }
    }

    override fun onPause() {
        NfcReaderController.disable(this)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startTab = intent?.getStringExtra(EXTRA_START_TAB)
        val openDeep = intent?.getBooleanExtra(EXTRA_OPEN_DEEP_FOCUS, false) == true
        openSheetSignal.value = intent?.getStringExtra(EXTRA_OPEN_SHEET)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color.Black, surface = CardBlack, onSurface = Primary,
                    onBackground = Primary, primary = Mint, onPrimary = Color.Black, error = Coral
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
                        Root(
                            initialTab = startTab,
                            openDeepFocusInitially = openDeep,
                            deepFocusSignal = deepFocusSignal,
                            openSheetSignal = openSheetSignal,
                            nfcAvailState = nfcAvailState,
                            nfcScanningState = nfcScanningState,
                            onRequestNfcScan = { cb ->
                                nfcCapture = cb
                                nfcScanningState.value = true
                            },
                            onCancelNfcScan = {
                                nfcCapture = null
                                nfcScanningState.value = false
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_DEEP_FOCUS, false)) {
            deepFocusSignal.value += 1
        }
        intent.getStringExtra(EXTRA_OPEN_SHEET)?.let { openSheetSignal.value = it }
    }

    companion object {
        const val EXTRA_START_TAB = "start_tab"
        const val EXTRA_OPEN_DEEP_FOCUS = "open_deep_focus"
        const val EXTRA_OPEN_SHEET = "open_sheet"
    }
}

@Composable
private fun Root(
    initialTab: String? = null,
    openDeepFocusInitially: Boolean = false,
    deepFocusSignal: MutableStateFlow<Int>? = null,
    openSheetSignal: MutableStateFlow<String?>? = null,
    nfcAvailState: MutableStateFlow<NfcAvailability>? = null,
    nfcScanningState: MutableStateFlow<Boolean>? = null,
    onRequestNfcScan: ((String) -> Unit) -> Unit = {},
    onCancelNfcScan: () -> Unit = {},
    model: GateModel = viewModel()
) {
    val state by model.state.collectAsStateWithLifecycle()
    val prefs = state.prefs
    val accent = accentFor(prefs)
    val animIntensity = prefs?.number("animIntensity")?.toInt()?.coerceIn(0, 2) ?: 0
    val reduced = prefs?.on("reduced") == true || animIntensity == 2
    val compact = prefs?.on("compactLayout") == true
    val dotMatrix = prefs?.on("dotMatrix") == true
    val bedtime = remember(prefs?.extra) { prefs?.bedtimeConfig() ?: BedtimeConfig() }
    val dimmed = bedtime.enabled && bedtime.dimInterface && bedtime.isActiveAt(java.time.LocalDateTime.now())
    SideEffect { feedbackMode = prefs?.number("haptics")?.toInt() ?: 0 }
    CompositionLocalProvider(
        LocalAccent provides accent,
        LocalReducedMotion provides reduced,
        LocalCompact provides compact,
        LocalAnimIntensity provides animIntensity,
        LocalDotMatrix provides dotMatrix
    ) {
        MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = accent)) {
            Box(Modifier.fillMaxSize()) {
                var replay by rememberSaveable { mutableStateOf(false) }
                when {
                    state.failed -> Text("Encrypted storage unavailable. Unlock your phone and reopen LatchGate.", Modifier.padding(28.dp))
                    state.prefs == null -> CircularProgressIndicator(strokeWidth = 2.dp, color = accent)
                    replay || state.prefs?.hasCompletedIntro == false -> Intro(
                        onAccentPreview = { idx -> model.setPref("accent", idx) },
                        onCompleteWithData = { result ->
                            if (!replay) {
                                model.viewModelScope.launch {
                                    val repo = model.repository.await()
                                    repo.update { p ->
                                        p.copy(hasCompletedIntro = true)
                                            .set("accent", result.accentIndex)
                                            .set("userName", result.userName)
                                            .set("onboardingGoals", result.goals.joinToString(","))
                                    }
                                    if (result.firstHabitTitle.isNotBlank()) {
                                        repo.dao.create(Habit(title = result.firstHabitTitle, category = Category.MANUAL, targetValue = 1, rewardMinutes = 15))
                                    }
                                    if (result.createStarterSpaces && repo.dao.allFocusSpaces().isEmpty()) {
                                        starterFocusSpaces().forEachIndexed { idx, s ->
                                            repo.dao.saveSpace(
                                                FocusSpace(
                                                    name = s.name, iconKey = s.iconKey, colorIndex = s.colorIndex,
                                                    focusMinutes = s.focusMinutes,
                                                    sentenceGateEnabled = if (s.sentenceGateEnabled) 1 else 0,
                                                    scheduleEnabled = if (s.scheduleEnabled) 1 else 0,
                                                    startMinute = s.startMinute, endMinute = s.endMinute,
                                                    daysMask = s.daysMask, appPolicies = s.appPolicies, sortOrder = idx
                                                )
                                            )
                                        }
                                    }
                                    repo.syncWidgets()
                                }
                            }
                            replay = false
                        }
                    )
                    else -> Shell(
                        state = state,
                        model = model,
                        initialTab = initialTab,
                        openDeepFocusInitially = openDeepFocusInitially,
                        deepFocusSignal = deepFocusSignal,
                        openSheetSignal = openSheetSignal,
                        nfcAvailState = nfcAvailState,
                        nfcScanningState = nfcScanningState,
                        onRequestNfcScan = onRequestNfcScan,
                        onCancelNfcScan = onCancelNfcScan,
                        pause = { model.update { it.copy(paused = !it.paused) } },
                        replay = { replay = true }
                    )
                }
                if (dimmed) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                }
            }
        }
    }
}

private val tabs = listOf(
    "Today" to Glyphs.CalendarMonth, "Habits" to Glyphs.Checklist,
    "Shields" to Glyphs.Shield, "Insights" to Glyphs.BarChart
)

@Composable
private fun Shell(
    state: HomeState,
    model: GateModel,
    initialTab: String?,
    openDeepFocusInitially: Boolean,
    deepFocusSignal: MutableStateFlow<Int>?,
    openSheetSignal: MutableStateFlow<String?>?,
    nfcAvailState: MutableStateFlow<NfcAvailability>?,
    nfcScanningState: MutableStateFlow<Boolean>?,
    onRequestNfcScan: ((String) -> Unit) -> Unit,
    onCancelNfcScan: () -> Unit,
    pause: () -> Unit,
    replay: () -> Unit
) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val view = LocalView.current
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current
    val repo = produceState<Repository?>(null) { value = model.repository.await() }.value ?: return
    var targets by remember { mutableStateOf(emptyList<Target>()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val habits by remember(repo) { repo.dao.habits() }.collectAsStateWithLifecycle(emptyList())
    val groups by remember(repo) { repo.dao.rewardGroups() }.collectAsStateWithLifecycle(emptyList())
    val reminders by remember(repo) { repo.dao.reminders() }.collectAsStateWithLifecycle(emptyList())
    val rules by remember(repo) { repo.dao.rules() }.collectAsStateWithLifecycle(emptyList())
    val ledger by remember(repo) { repo.dao.ledger() }.collectAsStateWithLifecycle(emptyList())
    val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val events by remember(day) { repo.dao.events(dayStart(day.minusDays(13))) }.collectAsStateWithLifecycle(emptyList())
    val completionsSince = remember(day) { day.minusWeeks(20).toString() }
    val completions by remember(repo, completionsSince) { repo.dao.completionsSince(completionsSince) }
        .collectAsStateWithLifecycle(emptyList())
    val focusSince = remember(day) { day.minusDays(29).toString() }
    val focusSessions by remember(repo, focusSince) { repo.dao.focusSessionsSince(focusSince) }
        .collectAsStateWithLifecycle(emptyList())
    val subjects by remember(repo) { repo.dao.studySubjects() }.collectAsStateWithLifecycle(emptyList())
    val budgets by remember(repo) { repo.dao.appBudgets() }.collectAsStateWithLifecycle(emptyList())
    val intentionsLog by remember(repo) { repo.dao.intentionsLog() }.collectAsStateWithLifecycle(emptyList())
    val focusSpaces by remember(repo) { repo.dao.focusSpaces() }.collectAsStateWithLifecycle(emptyList())
    val habitChains by remember(repo) { repo.dao.habitChains() }.collectAsStateWithLifecycle(emptyList())
    val journalThoughts by remember(repo) { repo.dao.distractionJournal() }.collectAsStateWithLifecycle(emptyList())
    val reflections by remember(repo) { repo.dao.dailyReflections() }.collectAsStateWithLifecycle(emptyList())
    val nfcState = nfcAvailState?.collectAsStateWithLifecycle()?.value ?: NfcAvailability.NOT_SUPPORTED
    val scanningTag = nfcScanningState?.collectAsStateWithLifecycle()?.value ?: false
    val owner = LocalLifecycleOwner.current

    val prefs = state.prefs ?: return
    val timerRunning = remember(prefs.extra, now) {
        val pomo = prefs.pomodoro()
        (prefs.number("end") > now) || (pomo.isActive && !pomo.isPaused)
    }

    LaunchedEffect(initialTab) {
        if (initialTab != null && tabs.any { it.first == initialTab }) {
            nav.navigate(initialTab) { popUpTo("Today"); launchSingleTop = true }
        }
    }

    LaunchedEffect(repo) {
        withContext(Dispatchers.IO) {
            runCatching { repo.applyRetention() }
            runCatching { repo.syncReminders() }
        }
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { targets = withContext(Dispatchers.IO) { context.blockable() } }
            launch {
                while (isActive) {
                    withContext(Dispatchers.IO) { repo.refresh(context) }
                    delay(30000)
                }
            }
            launch {
                FocusNotification.update(context, repo.preferences.first())
            }
        }
    }

    // Adaptive clock tick: 1s during active focus/Pomodoro timers, 30s when idle for battery efficiency.
    LaunchedEffect(repo, timerRunning) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                now = System.currentTimeMillis()
                val cur = repo.preferences.first()
                val end = cur.number("end")
                val pomo = cur.pomodoro()
                if (end in 1..now || (pomo.isActive && !pomo.isPaused && pomo.phaseEndMillis in 1..now)) {
                    repo.finishFocus(context)
                }
                delay(if (timerRunning) 1000L else 30_000L)
            }
        }
    }

    var wallet by rememberSaveable { mutableStateOf(false) }
    var deepFocus by rememberSaveable { mutableStateOf(openDeepFocusInitially) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showBackup by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var showScore by rememberSaveable { mutableStateOf(false) }
    var showGarden by rememberSaveable { mutableStateOf(false) }
    var showStudy by rememberSaveable { mutableStateOf(false) }
    var showAchievements by rememberSaveable { mutableStateOf(false) }
    var showLimits by rememberSaveable { mutableStateOf(false) }
    var showBedtime by rememberSaveable { mutableStateOf(false) }
    var showIntentions by rememberSaveable { mutableStateOf(false) }
    var showSpaces by rememberSaveable { mutableStateOf(false) }
    var showBriefing by rememberSaveable { mutableStateOf(false) }
    var showReflection by rememberSaveable { mutableStateOf(false) }
    var showTimeline by rememberSaveable { mutableStateOf(false) }
    var showChains by rememberSaveable { mutableStateOf(false) }
    var showJournal by rememberSaveable { mutableStateOf(false) }
    var showWrapped by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showChildProtect by rememberSaveable { mutableStateOf(false) }
    val signalTick = deepFocusSignal?.collectAsStateWithLifecycle()?.value ?: 0
    LaunchedEffect(signalTick) {
        if (signalTick > 0) deepFocus = true
    }
    val sheetReq = openSheetSignal?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(sheetReq) {
        when (sheetReq) {
            "spaces" -> { showSpaces = true; openSheetSignal?.value = null }
            "journal" -> { showJournal = true; openSheetSignal?.value = null }
        }
    }
    var preview by remember { mutableStateOf<Challenge?>(null) }

    val spaceInputs = remember(focusSpaces) { focusSpaces.map { it.toScheduleInput() } }
    val manualSpaceOverride = prefs.number("activeSpaceOverride")
    val activeSpace = remember(spaceInputs, manualSpaceOverride, now / 60_000L) {
        resolveActiveSpace(spaceInputs, manualSpaceOverride, java.time.LocalDateTime.now())
    }

    // Phase 8 live computed score, 7d history, achievements & deterministic smart insights.
    val dailyGoalMin = prefs.number("dailyFocusGoalMin").toInt().takeIf { it in 15..360 } ?: 60
    val datesByHabit = remember(completions) {
        completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { c.habitId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.toSet() }
    }
    val focusMinsByDay = remember(focusSessions) {
        focusSessions.groupBy { parseDateKey(it.dateKey) }.mapNotNull { (d, list) ->
            d?.let { it to list.sumOf { s -> s.completedMinutes } }
        }.toMap()
    }
    fun habitPctForDay(d: LocalDate): Int? {
        val scheduled = habits.filter { scheduledOn(it.daysMask, d) }
        if (scheduled.isEmpty()) return null
        val done = scheduled.count { h -> d in datesByHabit[h.id].orEmpty() }
        return if (done == 0 && d != day) null else (done * 100) / scheduled.size
    }
    fun focusPctForDay(d: LocalDate): Int? {
        val mins = focusMinsByDay[d] ?: 0
        if (mins == 0 && d != day) return null
        return ((mins * 100) / dailyGoalMin).coerceIn(0, 100)
    }
    fun intentPctForDay(d: LocalDate): Int? {
        val start = dayStart(d)
        val end = dayStart(d.plusDays(1))
        val dayEv = events.filter { it.timestamp in start until end }
        val bailed = dayEv.count { it.type == EventType.SOCIAL_BAILED }
        val opened = dayEv.count { it.type == EventType.SOCIAL_OPENED }
        if (bailed + opened == 0) return null
        return (bailed * 100) / (bailed + opened)
    }
    val scoreToday = remember(habits, completions, focusSessions, events, dailyGoalMin, day) {
        computeDailyFocusScore(habitPctForDay(day), focusPctForDay(day), null, intentPctForDay(day))
    }
    val scoreHistory = remember(habits, completions, focusSessions, events, dailyGoalMin, day) {
        buildSevenDayScoreHistory(day, ::habitPctForDay, ::focusPctForDay, { null }, ::intentPctForDay)
    }
    val scoreDeltaWeek = remember(scoreToday, scoreHistory) {
        val prevScores = scoreHistory.dropLast(1).mapNotNull { it.score }
        if (scoreToday != null && prevScores.isNotEmpty()) scoreToday.score - (prevScores.sum() / prevScores.size) else null
    }
    val focusMinutesToday = focusMinsByDay[day] ?: 0
    val yesterday = day.minusDays(1)
    val briefing = remember(completions, focusMinsByDay, habits, day) {
        val yHabits = completions.count { it.dateKey == yesterday.toString() }
        val yFocus = focusMinsByDay[yesterday] ?: 0
        val schedToday = habits.filter { scheduledOn(it.daysMask, day) }
        buildMorningBriefing(yHabits, yFocus, schedToday.size, schedToday.count { it.isCompletedToday })
    }
    val timelineItems = remember(focusSessions, completions, habits, events, day) {
        val dayKeyStr = day.toString()
        val fItems = focusSessions.filter { it.dateKey == dayKeyStr }.map { Triple(it.endedAt, it.label, it.completedMinutes) }
        val hMap = habits.associateBy { it.id }
        val hItems = completions.filter { it.dateKey == dayKeyStr }.mapNotNull { c -> hMap[c.habitId]?.let { c.completedAt to it.title } }
        val iItems = events.filter { it.timestamp >= dayStart(day) }.map { Triple(it.timestamp, it.type, it.packageName) }
        buildDayTimeline(fItems, hItems, iItems)
    }
    val appHeatmap = remember(events, day) {
        buildAppLaunchHeatmap(events.map { it.timestamp to it.type }, day, ZoneId.systemDefault())
    }
    val wrappedData = remember(focusSessions, completions, events, day) {
        buildMonthlyWrapped(
            today = day,
            focusByDate = focusMinsByDay,
            completedFocusSessions = focusSessions.count { it.completed },
            habitsCompleted = completions.count { parseDateKey(it.dateKey)?.let { d -> !d.isBefore(day.minusDays(29)) } == true },
            gateBailouts = events.count { it.type == EventType.SOCIAL_BAILED },
            topDistractingApp = null
        )
    }
    val bestStreak = remember(habits, datesByHabit, day) {
        habits.maxOfOrNull { h -> computeHabitStreak(datesByHabit[h.id].orEmpty(), h.daysMask, day).best } ?: 0
    }
    val achievementsList = remember(focusSessions, bestStreak, subjects, day) {
        val completedSessions = focusSessions.count { it.completed }
        val totalMins = focusSessions.sumOf { it.completedMinutes }
        val weekStartKey = day.minusDays(6).toString()
        val weekFocusGoalMet = subjects.any { s ->
            focusSessions.filter { it.subjectId == s.id && it.dateKey >= weekStartKey }.sumOf { it.completedMinutes } >= s.weeklyGoalMinutes
        } || focusSessions.filter { it.dateKey >= weekStartKey }.sumOf { it.completedMinutes } >= dailyGoalMin * 5
        evaluateAchievements(completedSessions, totalMins, bestStreak, weekFocusGoalMet, false)
    }
    val smartInsights = remember(events, focusMinsByDay, habits, datesByHabit, activeSpace, journalThoughts, day) {
        val hours = IntArray(24)
        events.filter {
            it.timestamp >= dayStart(day.minusDays(6)) &&
                (it.type == EventType.SOCIAL_INTERCEPTED || it.type == EventType.SHORT_FORM_BLOCKED)
        }.forEach {
            hours[Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).hour]++
        }
        val opensMap = events.filter { it.timestamp >= dayStart(day) && it.packageName != null }
            .groupingBy { it.packageName!! }.eachCount()
        val cons7 = computeOverallConsistencyPercent(
            habits.map { HabitConsistencyInput(it.daysMask, datesByHabit[it.id].orEmpty()) }, day, 7
        ).takeIf { habits.isNotEmpty() }
        val base = computeSmartInsights(day, hours, null, opensMap, focusMinsByDay, cons7)
        val extra = generateBehavioralSuggestions(
            hasActiveSpace = activeSpace != null,
            openJournalThoughts = journalThoughts.count { it.resolved == 0 },
            focusMinutesToday = focusMinutesToday,
            habitsPending = habits.count { scheduledOn(it.daysMask, day) && !it.isCompletedToday },
            eveningOpens = events.count { it.timestamp >= dayStart(day) && it.type == EventType.SOCIAL_OPENED && Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).hour >= 18 }
        )
        base.copy(hasEnoughData = base.hasEnoughData || extra.isNotEmpty(), suggestions = (base.suggestions + extra).take(4))
    }

    if (wallet) PassWallet(ledger, habits, rules, now) { wallet = false }
    if (showSpaces) {
        FocusSpacesSheet(
            repo = repo, spaces = focusSpaces, targets = targets,
            manualOverrideId = manualSpaceOverride,
            onSetOverride = { id -> model.setPref("activeSpaceOverride", id) },
            onStartSpaceFocus = { sp ->
                showSpaces = false
                model.viewModelScope.launch {
                    repo.beginPomodoro(context, sp.focusMinutes.coerceIn(1, 180), 10, 20, 2, sp.name)
                    deepFocus = true
                }
            },
            onClose = { showSpaces = false }
        )
    }
    if (showBriefing) {
        MorningBriefingSheet(
            briefing = briefing,
            upcomingHabits = habits.filter { scheduledOn(it.daysMask, day) && !it.isCompletedToday },
            activeSpaceName = activeSpace?.name,
            onStartFocus = { showBriefing = false; deepFocus = true },
            onClose = { showBriefing = false }
        )
    }
    if (showReflection) {
        EveningReflectionSheet(
            repo = repo, today = day,
            existing = reflections.find { it.dateKey == day.toString() },
            habitsDone = habits.count { it.isCompletedToday },
            focusMinutes = focusMinutesToday,
            gateBailouts = events.count { it.timestamp >= dayStart(day) && it.type == EventType.SOCIAL_BAILED },
            onClose = { showReflection = false }
        )
    }
    if (showTimeline) FocusTimelineSheet(timelineItems) { showTimeline = false }
    if (showChains) HabitChainsSheet(repo, habitChains, habits) { showChains = false }
    if (showJournal) DistractionJournalSheet(repo, journalThoughts, activeSpace?.name ?: "Focus") { showJournal = false }
    if (showWrapped) MonthlyWrappedSheet(prefs, wrappedData) { showWrapped = false }
    if (showChildProtect) {
        ChildProtectionSheet(
            repo = repo,
            prefs = prefs,
            blockedToday = events.count { it.timestamp >= dayStart(day) && it.type == EventType.ADULT_SITE_BLOCKED },
            onClose = { showChildProtect = false }
        )
    }
    if (showDiagnostics) DiagnosticsSheet(repo, activeSpace?.name, prefs.on("childProtectOn")) { showDiagnostics = false }
    if (showScore) {
        FocusScoreSheet(
            scoreResult = scoreToday,
            history7d = scoreHistory,
            dailyGoalMin = dailyGoalMin,
            scoringEnabled = prefs.option("scoreEnabled") != "false",
            onToggleEnabled = { model.setPref("scoreEnabled", it.toString()) },
            onChangeDailyGoal = { model.setPref("dailyFocusGoalMin", it) },
            onClose = { showScore = false }
        )
    }
    if (showGarden) FocusGardenSheet(focusSessions) { showGarden = false }
    if (showStudy) {
        StudyDashboardSheet(
            repo = repo,
            subjects = subjects,
            focusSessions = focusSessions,
            today = day,
            onStartSubjectFocus = { showStudy = false; deepFocus = true },
            onClose = { showStudy = false }
        )
    }
    if (showAchievements) {
        AchievementsSheet(
            achievements = achievementsList,
            enabled = prefs.option("achievementsEnabled") != "false",
            onToggleEnabled = { model.setPref("achievementsEnabled", it.toString()) },
            onClose = { showAchievements = false }
        )
    }
    if (showLimits) AppLimitsSheet(repo, targets, budgets, day) { showLimits = false }
    if (showBedtime) BedtimeSheet(prefs, targets, onSave = { model.setPref("bedtime", it.serialize()) }) { showBedtime = false }
    if (showIntentions) IntentionLogSheet(repo, intentionsLog) { showIntentions = false }
    if (showSettings) {
        SettingsHubSheet(
            repo = repo,
            prefs = prefs,
            onSetPref = model::setPref,
            onOpenPrivacy = { showSettings = false; showPrivacy = true },
            onOpenBackup = { showSettings = false; showBackup = true },
            onOpenDiagnostics = { showSettings = false; showDiagnostics = true },
            onReplayIntro = { showSettings = false; replay() },
            onClose = { showSettings = false }
        )
    }
    if (showPrivacy) {
        PrivacyDataSheet(
            repo = repo,
            prefs = prefs,
            habits = habits,
            onOpenBackup = { showPrivacy = false; showBackup = true },
            onClose = { showPrivacy = false }
        )
    }
    if (showBackup) {
        BackupRestoreSheet(repo = repo, prefs = prefs, onClose = { showBackup = false })
    }
    if (showReport) {
        WeeklyReportSheet(
            prefs = prefs,
            habits = habits,
            completions = completions,
            focusSessions = focusSessions,
            ledger = ledger,
            impulses = events,
            rules = rules,
            today = day,
            onClose = { showReport = false }
        )
    }
    preview?.let { challenge ->
        BackHandler { preview = null }
        Gate(challenge, { preview = null }, enter = { _, _ -> preview = null })
        return
    }
    if (deepFocus) {
        BackHandler { deepFocus = false }
        DeepFocusOverlay(repo, habits, prefs, now, onOpenJournal = { showJournal = true }) { deepFocus = false }
        return
    }

    val current by nav.currentBackStackEntryAsState()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        NavHost(
            navController = nav,
            startDestination = "Today",
            modifier = Modifier.weight(1f),
            enterTransition = { if (reduced) fadeIn(snap()) else fadeIn(tween(180)) },
            exitTransition = { if (reduced) fadeOut(snap()) else fadeOut(tween(140)) }
        ) {
            tabs.forEach { (name, _) ->
                composable(name) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 14.dp)) {
                        if (name != "Insights") Row(verticalAlignment = Alignment.CenterVertically) {
                            val todayTab = name == "Today"
                            Text(
                                if (todayTab) day.format(dateFormatter).uppercase() else name,
                                Modifier.weight(1f),
                                fontSize = if (todayTab) 15.sp else 23.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (todayTab || name == "Shields") {
                                val paused = state.prefs?.paused == true
                                OutlinedButton(
                                    onClick = { view.pulse(Feedback.Tick); pause() },
                                    border = Hairline,
                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                ) {
                                    Text(if (paused) "Resume" else "Ⅱ  Pause", color = if (paused) Amber else Primary, fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    onClick = { view.pulse(Feedback.Tick); wallet = true },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, accent),
                                    color = accent.copy(alpha = 0.1f)
                                ) {
                                    Text(
                                        "${state.passes} ${if (state.passes == 1) "Pass" else "Passes"} • ${state.minutes}m",
                                        Modifier.padding(9.dp),
                                        style = Counter,
                                        color = accent,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        when (name) {
                            "Today" -> Today(
                                repo, habits, completions, ledger, day, now, prefs, { deepFocus = true }, replay, groups,
                                onOpenSettings = { showSettings = true },
                                scoreResult = scoreToday,
                                scoreDeltaWeek = scoreDeltaWeek,
                                focusMinutesToday = focusMinutesToday,
                                activeSpace = activeSpace,
                                briefing = briefing,
                                onOpenScore = { showScore = true },
                                onOpenSpaces = { showSpaces = true },
                                onOpenBriefing = { showBriefing = true },
                                onOpenReflection = { showReflection = true },
                                onOpenTimeline = { showTimeline = true },
                                onOpenJournal = { showJournal = true },
                                onOpenGarden = { showGarden = true },
                                onOpenStudy = { showStudy = true },
                                onOpenAchievements = { showAchievements = true },
                                onOpenHabitTab = { nav.navigate("Habits") { popUpTo("Today"); launchSingleTop = true } }
                            )
                            "Habits" -> Habits(
                                repo, habits, completions, targets, prefs, day,
                                groups = groups, reminders = reminders, nfcState = nfcState,
                                scanningTagActive = scanningTag,
                                onRequestNfcScan = onRequestNfcScan,
                                onCancelNfcScan = onCancelNfcScan,
                                onOpenChains = { showChains = true }
                            )
                            "Shields" -> Shields(
                                repo, prefs, targets, rules, events, now,
                                onOpenSettings = { showSettings = true },
                                onOpenLimits = { showLimits = true },
                                onOpenBedtime = { showBedtime = true },
                                onOpenIntentions = { showIntentions = true },
                                onOpenSpaces = { showSpaces = true },
                                onOpenChildProtect = { showChildProtect = true }
                            ) { preview = it }
                            else -> Insights(
                                prefs,
                                events.filter { it.timestamp >= dayStart(day.minusDays(6)) },
                                rules, habits, completions, focusSessions, day,
                                onOpenReport = { showReport = true },
                                onOpenWrapped = { showWrapped = true },
                                smartInsights = smartInsights,
                                appHeatmap = appHeatmap
                            ) { nav.navigate("Shields") }
                        }
                    }
                }
            }
        }
        Surface(
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            color = Color(0xFF0D0D10),
            shape = CircleShape,
            border = BorderStroke(1.dp, Color(0xFF24242A))
        ) {
            Row(Modifier.padding(6.dp)) {
                tabs.forEach { (name, icon) ->
                    val selected = current?.destination?.route == name
                    val scale by animateFloatAsState(
                        if (selected && !reduced) 1.08f else 1f,
                        if (reduced) snap() else motion,
                        label = "tabScale"
                    )
                    val color by animateColorAsState(
                        if (selected) accent else Muted,
                        if (reduced) snap() else tween(160),
                        label = "tabColor"
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) accent.copy(alpha = 0.11f) else Color.Transparent)
                            .clickable {
                                if (!selected) {
                                    view.pulse(Feedback.Tick)
                                    nav.navigate(name) { popUpTo("Today"); launchSingleTop = true }
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(icon, null, Modifier.scale(scale), tint = color)
                        Text(name, color = color, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
