package com.omkar.latchgate

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun AccessGuard() {
    val ctx = LocalContext.current
    var disclosure by remember { mutableStateOf(false) }
    val active by Signals.access.collectAsState()
    Access("Accessibility", if (active) "Auto-Exit service connected" else "Optional short-form auto-exit", active) { disclosure = true }
    if (disclosure) AlertDialog(
        onDismissRequest = { disclosure = false },
        containerColor = CardBlack,
        title = { Text("Allow short-form detection?") },
        text = { Text("Android Accessibility lets LatchGate inspect the foreground app name and look for specific view IDs in YouTube, Instagram and Snapchat. When you enable a guard, LatchGate presses Back on detected short videos. It records the app and time locally. It does not read messages, typed text or passwords, or send data off your phone. You can turn it off in Accessibility settings at any time.") },
        confirmButton = {
            TextButton({
                disclosure = false
                runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }) { Text("Agree & open settings") }
        },
        dismissButton = { TextButton({ disclosure = false }) { Text("Not now", color = Primary) } }
    )
}

@Composable
fun Shields(
    repo: Repository,
    p: Preferences,
    targets: List<Target>,
    rules: List<Rule>,
    events: List<Impulse>,
    preview: (Challenge) -> Unit
) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current
    val active by Signals.access.collectAsState()
    val running by Signals.running.collectAsState()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        runCatching { ctx.startForegroundService(Intent(ctx, Monitor::class.java)) }
    }
    var permissions by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        permissions = ctx.usageAllowed() && Settings.canDrawOverlays(ctx)
        onPauseOrDispose {}
    }
    fun set(key: String, value: Any) { scope.launch { repo.update { it.set(key, value) } } }
    var studio by rememberSaveable { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun closeSearch() {
        focus.clearFocus()
        searching = false
        query = ""
    }
    BackHandler(enabled = searching) { closeSearch() }
    var edit by remember { mutableStateOf<Rule?>(null) }
    var limit by remember { mutableIntStateOf(12) }
    Column(Modifier.imePadding()) {
        if (!searching) {
            Panel {
                Text("Short-Form Doomscroll Guard", fontSize = 18.sp)
                Text(
                    when {
                        p.paused -> "Paused"
                        active && shorts.keys.any { p.on(it) } -> "Auto-Exit Active"
                        else -> "Auto-Exit Off"
                    },
                    color = if (active && !p.paused) accent else Muted
                )
                shorts.forEach { (pkg, label) ->
                    HorizontalDivider(color = Untyped.copy(alpha = 0.35f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppIcon(pkg)
                        Text(label, Modifier.weight(1f))
                        Switch(p.on(pkg), { set(pkg, it) })
                    }
                }
                AccessGuard()
            }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { studio = !studio }) {
                        Text("Sentence Gate Studio  ${if (studio) "▴" else "▾"}", fontSize = 18.sp)
                        Text(
                            tones.getOrElse(p.number("tone").toInt()) { tones.first() } +
                                if (p.on("smart")) " · Escalation on" else "",
                            fontSize = 13.sp,
                            color = SecondaryText
                        )
                    }
                    OutlinedButton({
                        preview(Challenge(Rule("com.instagram.android", "Instagram"), p, events.filter { it.timestamp >= dayStart() }, null, 8, test = true))
                    }, border = HairlineStrong) { Text("Test", color = accent) }
                }
                AnimatedVisibility(
                    visible = studio,
                    enter = if (reduced) fadeIn() else expandVertically() + fadeIn(),
                    exit = if (reduced) fadeOut() else shrinkVertically() + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choices(tones, p.number("tone").toInt(), accent) { set("tone", it) }
                        if (p.number("tone") == 3L) {
                            var copy by remember(studio) { mutableStateOf(p.option("custom")) }
                            OutlinedTextField(copy, { copy = it.take(240) }, label = { Text("Custom sentence") }, modifier = Modifier.fillMaxWidth())
                            TextButton({ set("custom", copy) }, enabled = copy.isNotBlank()) {
                                Text(if (copy == p.option("custom")) "Saved" else "Save sentence", color = accent)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Smart escalation", Modifier.weight(1f))
                            Switch(p.on("smart"), { set("smart", it) })
                        }
                        Text("Sentence apps · 1–2 pause, 3–5 one sentence, 6+ two sentences", fontSize = 13.sp, color = SecondaryText)
                    }
                }
            }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("App monitoring", Modifier.weight(1f))
                    Switch(running, {
                        if (!it) ctx.stopService(Intent(ctx, Monitor::class.java))
                        else if (android.os.Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                            ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        else runCatching { ctx.startForegroundService(Intent(ctx, Monitor::class.java)) }
                    }, enabled = permissions || running)
                }
                if (!permissions) Text("Enable Usage access and Display over apps in Today → Replay intro & permissions.", color = Amber)
                if (p.paused) Text("Master Pause is on.", color = Amber)
            }
            Controls(repo, p, targets)
            Text("APPS", color = Muted, modifier = Modifier.padding(vertical = 8.dp), fontSize = 13.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                query, { query = it.take(100); limit = 12 },
                Modifier.weight(1f).onFocusChanged { if (it.isFocused) searching = true },
                placeholder = { Text("Search apps") }, singleLine = true,
                trailingIcon = { if (query.isNotEmpty()) TextButton({ query = ""; limit = 12 }) { Text("Clear") } }
            )
            if (searching) TextButton({ closeSearch() }) { Text("Done", color = accent) }
        }
        val search = remember(targets) { AppSearch(targets) }
        val filtered = remember(search, query, rules) {
            val saved = rules.associateBy { it.packageName }
            val results = search.matches(query).map { t ->
                saved[t.pkg]?.copy(appName = t.label) ?: Rule(t.pkg, t.label)
            }
            if (query.isBlank()) results.sortedBy { it.frictionTier.ordinal } else results
        }
        if (query.isNotBlank() && filtered.isEmpty()) Text("No close matches. Try fewer letters.", Modifier.padding(12.dp), color = SecondaryText)
        filtered.take(limit).forEach { r ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppIcon(r.packageName)
                    Column(Modifier.weight(1f)) {
                        Text(r.appName, Modifier.fillMaxWidth().clickable { focus.clearFocus(); edit = r }, fontSize = 17.sp)
                        Badge(if (r.isSocialTracked) "Social" else "Excluded", if (r.isSocialTracked) Coral else Muted) {
                            scope.launch { repo.dao.save(r.copy(isSocialTracked = !r.isSocialTracked)) }
                        }
                    }
                    Badge(
                        tiers[r.frictionTier.ordinal],
                        when (r.frictionTier) {
                            Tier.HABIT_AND_GATE -> accent
                            Tier.SENTENCE_ONLY -> Amber
                            else -> SecondaryText
                        }
                    ) { edit = r }
                }
            }
        }
        if (filtered.size > limit) TextButton({ limit += 15 }) { Text("More apps", color = accent) }
    }
    edit?.let { r ->
        AlertDialog(
            onDismissRequest = { edit = null },
            containerColor = CardBlack,
            title = { Text(r.appName) },
            text = {
                Column {
                    tiers.forEachIndexed { i, label ->
                        TextButton({
                            scope.launch { repo.dao.save(r.copy(frictionTier = Tier.entries[i], activePassExpiresAt = 0, wallExpiry = 0)) }
                            edit = null
                        }) { Text(label, color = if (i == r.frictionTier.ordinal) accent else Primary) }
                    }
                }
            },
            confirmButton = { TextButton({ edit = null }) { Text("Cancel", color = Primary) } }
        )
    }
}

@Composable
fun Insights(
    p: Preferences,
    events: List<Impulse>,
    rules: List<Rule>,
    habits: List<Habit>,
    completions: List<HabitCompletion>,
    today: LocalDate,
    edit: () -> Unit
) {
    val accent = LocalAccent.current
    var avg by rememberSaveable { mutableStateOf(false) }
    val todayStart = remember(today) { dayStart(today) }
    val list = events.filter { avg || it.timestamp >= todayStart }
    fun count(t: EventType) = list.count { it.type == t }
    fun value(n: Int) = if (avg) "%.1f".format(n / 7.0) else n.toString()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Insights", Modifier.weight(1f), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Choices(listOf("Today", "7-Day Avg"), if (avg) 1 else 0, accent) { avg = it == 1 }
    }
    Spacer(Modifier.height(15.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf("Phone Unlocks", "Short-Form", "Social Taps").forEachIndexed { i, label ->
            val n = count(EventType.entries[i])
            Column(
                Modifier.weight(1f).heightIn(min = 148.dp).background(CardBlack, RoundedCornerShape(16.dp))
                    .border(Hairline, RoundedCornerShape(16.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(listOf(Glyphs.Lock, Glyphs.Shield, Glyphs.BarChart)[i], null, Modifier.align(Alignment.End), tint = Muted)
                Text(value(n), style = Counter, fontSize = 26.sp, color = if (i == 1) Coral else Primary)
                Text(label, fontSize = 13.sp, lineHeight = 16.sp)
                Text(
                    when (i) {
                        0 -> if (n == 0) "No unlocks" else "Recorded"
                        1 -> "Bounced"
                        else -> if (rules.any { it.packageName.startsWith("com.whatsapp") && it.isSocialTracked }) "Tracked" else "Excl. WhatsApp"
                    },
                    fontSize = 11.sp, color = Muted, lineHeight = 14.sp
                )
            }
        }
    }
    val won = count(EventType.SOCIAL_BAILED)
    val lost = count(EventType.SOCIAL_OPENED)
    val ratio = won.toFloat() / (won + lost).coerceAtLeast(1)
    Panel {
        Text(
            if (won + lost == 0) "No gate decisions yet" else "${(ratio * 100).roundToInt()}% Impulse Win Rate",
            color = accent, fontSize = 18.sp
        )
        LinearProgressIndicator(
            { ratio },
            Modifier.fillMaxWidth().height(11.dp).clip(CircleShape),
            color = accent,
            trackColor = if (lost > 0) Amber else Untyped
        )
        Row {
            Text("${value(won)} Bailed", Modifier.weight(1f), color = accent)
            Text("${value(lost)} Opened", color = Amber)
        }
    }
    ContributionCalendarCard(completions = completions, habits = habits, today = today, weeks = 16)
    ScreenTime(p, avg, today)
    val hours = IntArray(24)
    list.filter { it.type == EventType.SOCIAL_INTERCEPTED || it.type == EventType.SHORT_FORM_BLOCKED }.forEach {
        hours[Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).hour]++
    }
    var selected by remember { mutableIntStateOf(-1) }
    val view = LocalView.current
    val peak = hours.maxOrNull() ?: 0
    fun hour(h: Int) = "${if (h % 12 == 0) 12 else h % 12}" + if (h < 12) "A" else "P"
    Panel {
        Text("24-Hour Danger Heatmap", fontSize = 18.sp)
        Text(
            when {
                selected >= 0 -> "${hour(selected)} · ${value(hours[selected])} impulses"
                peak > 0 -> "Peak · ${hour(hours.indexOf(peak))}"
                else -> "No impulses recorded"
            },
            color = SecondaryText
        )
        fun pick(x: Float, w: Int) {
            val h = (x * 24 / w).toInt().coerceIn(0, 23)
            if (selected != h) view.pulse(Feedback.Tick)
            selected = h
        }
        Canvas(
            Modifier.fillMaxWidth().height(155.dp).pointerInput(Unit) {
                detectTapGestures { pick(it.x, size.width) }
            }.pointerInput(Unit) {
                detectDragGestures { change, _ -> pick(change.position.x, size.width) }
            }
        ) {
            val step = size.width / 24
            hours.forEachIndexed { i, n ->
                val f = n.toFloat() / peak.coerceAtLeast(1)
                val height = 8.dp.toPx() + f * (size.height - 8.dp.toPx())
                val color = when {
                    selected == i -> Primary
                    n == 0 -> CellEmpty
                    f > 0.8f -> Coral
                    else -> Amber.copy(0.35f + 0.6f * f)
                }
                drawRoundRect(color, Offset(step * (i + 0.17f), size.height - height), Size(step * 0.66f, height), CornerRadius(3.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(0, 6, 12, 18, 23).forEach { Text(hour(it), color = Muted, fontSize = 12.sp) }
        }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        Badge(
            if (rules.any { it.packageName.startsWith("com.whatsapp") && it.isSocialTracked }) "Excluded · Phone   ✎ Edit"
            else "Excluded · WhatsApp, Phone   ✎ Edit",
            SecondaryText,
            edit
        )
    }
}
