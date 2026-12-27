package com.omkar.latchgate

import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val Mint = Color(0xFF22C55E)
val Amber = Color(0xFFF59E0B)
val Coral = Color(0xFFEF4444)
val Muted = Color(0xFF9999A4)
val Primary = Color(0xFFF5F5F7)
val Untyped = Color(0xFF878791)
val CardBlack = Color(0xFF0A0A0D)
val Hairline = BorderStroke(1.dp, Color(0xFF1C1C21))
val Counter = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum", fontSize = 14.sp)
val motion = spring<Float>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)

enum class Feedback(val code: Int) {
    Tick(HapticFeedbackConstants.CLOCK_TICK),
    Confirm(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY),
    Reject(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
}
internal var feedbackMode=0
fun View.pulse(feedback: Feedback) {
    if(feedbackMode!=2) performHapticFeedback(if(feedbackMode==1) Feedback.Tick.code else feedback.code)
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
            try { repository.await().update(change) }
            catch (_: Exception) { mutable.value = HomeState(failed = true) }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Color.Black, surface = CardBlack, onSurface = Primary,
                onBackground = Primary, primary = Mint, onPrimary = Color.Black, error = Coral
            )) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
                        Root()
                    }
                }
            }
        }
    }
}

@Composable
private fun Root(model: GateModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val prefs=state.prefs
    SideEffect { feedbackMode=prefs?.number("haptics")?.toInt() ?: 0 }
    MaterialTheme(colorScheme=MaterialTheme.colorScheme.copy(primary=accentsUI.getOrElse(
        prefs?.number("accent")?.toInt() ?: 0) {Mint})) {
    var replay by rememberSaveable { mutableStateOf(false) }
    when {
        state.failed -> Text("Encrypted storage unavailable. Unlock your phone and reopen LatchGate.", Modifier.padding(28.dp))
        state.prefs == null -> CircularProgressIndicator(strokeWidth = 2.dp)
        replay || state.prefs?.hasCompletedIntro == false -> Intro {
            if (!replay) model.update { it.copy(hasCompletedIntro = true) }
            replay = false
        }
        else -> Shell(state, model, { model.update { it.copy(paused = !it.paused) } }, { replay = true })
    }
}

}

private val tabs = listOf(
    "Today" to Glyphs.CalendarMonth, "Habits" to Glyphs.Checklist,
    "Shields" to Glyphs.Shield, "Insights" to Glyphs.BarChart
)

@Composable
private fun Shell(state: HomeState, model: GateModel, pause: () -> Unit, replay: () -> Unit) {
    val nav = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = produceState<Repository?>(null) { value=model.repository.await() }.value ?: return
    var targets by remember { mutableStateOf(emptyList<Target>()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val habits by remember(repo) { repo.dao.habits() }.collectAsStateWithLifecycle(emptyList())
    val rules by remember(repo) { repo.dao.rules() }.collectAsStateWithLifecycle(emptyList())
    val ledger by remember(repo) { repo.dao.ledger() }.collectAsStateWithLifecycle(emptyList())
    val day=java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val events by remember(day) { repo.dao.events(dayStart(day.minusDays(6))) }.collectAsStateWithLifecycle(emptyList())
    val owner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(repo) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { targets=withContext(Dispatchers.IO) { context.blockable() } }
            launch {
                while(isActive) {
                    withContext(Dispatchers.IO) { repo.refresh(context) }
                    delay(30000)
                }
            }
            while(isActive) {
                now=System.currentTimeMillis()
                if(repo.preferences.first().number("end") in 1..now) repo.finishFocus()
                delay(1000)
            }
        }
    }
    val prefs=state.prefs ?: return
    var wallet by rememberSaveable { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Challenge?>(null) }
    if (wallet) PassWallet(ledger, habits, rules, now) { wallet=false }
    preview?.let { challenge ->
        androidx.activity.compose.BackHandler { preview=null }
        Gate(challenge, { preview=null }, { _,_ -> preview=null })
        return
    }
    val current by nav.currentBackStackEntryAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        NavHost(nav, "Today", Modifier.weight(1f)) {
            tabs.forEach { (name, _) ->
                composable(name) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 14.dp)) {
                        if(name!="Insights") Row(verticalAlignment = Alignment.CenterVertically) {
                            val today = name == "Today"
                            Text(if (today) LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d")).uppercase() else name,
                                Modifier.weight(1f), fontSize = if (today) 15.sp else 23.sp, fontWeight = FontWeight.SemiBold)
                            if (today || name == "Shields") {
                                val paused = state.prefs?.paused == true
                                OutlinedButton(onClick = pause, border = Hairline, contentPadding = PaddingValues(horizontal = 10.dp)) {
                                    Text(if (paused) "Resume" else "Ⅱ  Pause", color = if (paused) Amber else Primary, fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(6.dp))
                                Surface(onClick = { wallet=true }, shape = CircleShape, border = BorderStroke(1.dp, Mint), color = Mint.copy(.1f)) {
                                    Text("${state.passes} ${if(state.passes==1) "Pass" else "Passes"} • ${state.minutes}m", Modifier.padding(9.dp), style = Counter, color = Mint, fontSize = 12.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        when(name) {
                            "Today" -> Today(repo,habits,ledger,now,prefs,replay)
                            "Habits" -> Habits(repo,habits,targets,prefs)
                            "Shields" -> Shields(repo,prefs,targets,rules,events) { preview=it }
                            else -> Insights(prefs,events,rules) { nav.navigate("Shields") }
                        }
                    }
                }
            }
        }
        Surface(Modifier.fillMaxWidth().padding(bottom = 16.dp), color = Color(0xFF0D0D10),
            shape = CircleShape, border = BorderStroke(1.dp, Color(0xFF24242A))) {
            Row(Modifier.padding(6.dp)) {
                tabs.forEach { (name, icon) ->
                    val selected = current?.destination?.route == name
                    val scale by animateFloatAsState(if (selected && !prefs.on("reduced")) 1.08f else 1f, motion, label = "tab")
                    val color = if (selected) MaterialTheme.colorScheme.primary else Muted
                    Column(Modifier.weight(1f).clickable {
                        nav.navigate(name) { popUpTo("Today"); launchSingleTop = true }
                    }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, null, Modifier.scale(scale), tint = color)
                        Text(name, color = color, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
