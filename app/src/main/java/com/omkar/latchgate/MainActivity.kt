package com.omkar.latchgate

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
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
}

class MainActivity : ComponentActivity() {
    private val deepFocusSignal = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startTab = intent?.getStringExtra(EXTRA_START_TAB)
        val openDeep = intent?.getBooleanExtra(EXTRA_OPEN_DEEP_FOCUS, false) == true
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color.Black, surface = CardBlack, onSurface = Primary,
                    onBackground = Primary, primary = Mint, onPrimary = Color.Black, error = Coral
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
                        Root(initialTab = startTab, openDeepFocusInitially = openDeep, deepFocusSignal = deepFocusSignal)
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
    }

    companion object {
        const val EXTRA_START_TAB = "start_tab"
        const val EXTRA_OPEN_DEEP_FOCUS = "open_deep_focus"
    }
}

@Composable
private fun Root(
    initialTab: String? = null,
    openDeepFocusInitially: Boolean = false,
    deepFocusSignal: MutableStateFlow<Int>? = null,
    model: GateModel = viewModel()
) {
    val state by model.state.collectAsStateWithLifecycle()
    val prefs = state.prefs
    val accent = accentFor(prefs)
    val reduced = prefs?.on("reduced") == true
    SideEffect { feedbackMode = prefs?.number("haptics")?.toInt() ?: 0 }
    CompositionLocalProvider(LocalAccent provides accent, LocalReducedMotion provides reduced) {
        MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = accent)) {
            var replay by rememberSaveable { mutableStateOf(false) }
            when {
                state.failed -> Text("Encrypted storage unavailable. Unlock your phone and reopen LatchGate.", Modifier.padding(28.dp))
                state.prefs == null -> CircularProgressIndicator(strokeWidth = 2.dp, color = accent)
                replay || state.prefs?.hasCompletedIntro == false -> Intro {
                    if (!replay) model.update { it.copy(hasCompletedIntro = true) }
                    replay = false
                }
                else -> Shell(
                    state = state,
                    model = model,
                    initialTab = initialTab,
                    openDeepFocusInitially = openDeepFocusInitially,
                    deepFocusSignal = deepFocusSignal,
                    pause = { model.update { it.copy(paused = !it.paused) } },
                    replay = { replay = true }
                )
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
    val rules by remember(repo) { repo.dao.rules() }.collectAsStateWithLifecycle(emptyList())
    val ledger by remember(repo) { repo.dao.ledger() }.collectAsStateWithLifecycle(emptyList())
    val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val events by remember(day) { repo.dao.events(dayStart(day.minusDays(6))) }.collectAsStateWithLifecycle(emptyList())
    val completionsSince = remember(day) { day.minusWeeks(20).toString() }
    val completions by remember(repo, completionsSince) { repo.dao.completionsSince(completionsSince) }
        .collectAsStateWithLifecycle(emptyList())
    val focusSince = remember(day) { day.minusDays(29).toString() }
    val focusSessions by remember(repo, focusSince) { repo.dao.focusSessionsSince(focusSince) }
        .collectAsStateWithLifecycle(emptyList())
    val owner = LocalLifecycleOwner.current

    LaunchedEffect(initialTab) {
        if (initialTab != null && tabs.any { it.first == initialTab }) {
            nav.navigate(initialTab) { popUpTo("Today"); launchSingleTop = true }
        }
    }

    LaunchedEffect(repo) {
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
            while (isActive) {
                now = System.currentTimeMillis()
                val cur = repo.preferences.first()
                val end = cur.number("end")
                val pomo = cur.pomodoro()
                if (end in 1..now || (pomo.isActive && !pomo.isPaused && pomo.phaseEndMillis in 1..now)) {
                    repo.finishFocus(context)
                }
                delay(1000)
            }
        }
    }

    val prefs = state.prefs ?: return
    var wallet by rememberSaveable { mutableStateOf(false) }
    var deepFocus by rememberSaveable { mutableStateOf(openDeepFocusInitially) }
    val signalTick = deepFocusSignal?.collectAsStateWithLifecycle()?.value ?: 0
    LaunchedEffect(signalTick) {
        if (signalTick > 0) deepFocus = true
    }
    var preview by remember { mutableStateOf<Challenge?>(null) }

    if (wallet) PassWallet(ledger, habits, rules, now) { wallet = false }
    preview?.let { challenge ->
        BackHandler { preview = null }
        Gate(challenge, { preview = null }, { _, _ -> preview = null })
        return
    }
    if (deepFocus) {
        BackHandler { deepFocus = false }
        DeepFocusOverlay(repo, habits, prefs, now) { deepFocus = false }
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
                            "Today" -> Today(repo, habits, completions, ledger, day, now, prefs, { deepFocus = true }, replay)
                            "Habits" -> Habits(repo, habits, completions, targets, prefs, day)
                            "Shields" -> Shields(repo, prefs, targets, rules, events, now) { preview = it }
                            else -> Insights(prefs, events, rules, habits, completions, focusSessions, day) { nav.navigate("Shields") }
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
