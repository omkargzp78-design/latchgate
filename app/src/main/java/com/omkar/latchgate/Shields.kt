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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
        title = { Text("Allow optional Accessibility guard?") },
        text = { Text("Android Accessibility lets LatchGate inspect the foreground app name and targeted view IDs:\n\n• Short-form guard: checks player view IDs in YouTube, Instagram and Snapchat and presses Back on detected short videos.\n• Child Protection (OFF by default; requires separate opt-in): checks ONLY supported browser address-bar view IDs locally in memory against SHA-256 hashed adult domains.\n\nIt never reads messages, passwords, or arbitrary screen content, never logs visited URLs, and never sends data off your phone. Turn it off anytime in Accessibility settings.") },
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
    now: Long,
    onOpenSettings: () -> Unit = {},
    onOpenLimits: () -> Unit = {},
    onOpenBedtime: () -> Unit = {},
    onOpenIntentions: () -> Unit = {},
    onOpenSpaces: () -> Unit = {},
    onOpenChildProtect: () -> Unit = {},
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
    var showCategories by rememberSaveable { mutableStateOf(false) }
    var showAdaptive by rememberSaveable { mutableStateOf(false) }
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
    val customCats = remember(p.extra) { p.customCategories() }
    val cats = remember(customCats) { allCategories(customCats) }
    val pomo = remember(p.extra) { p.pomodoro() }
    val quickEnd = p.number("end")
    val focusLeft = when {
        pomo.isActive && !pomo.isPaused -> ((pomo.remainingMillis(now) + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        quickEnd > now -> ((quickEnd - now + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        else -> null
    }

    if (showCategories) {
        CategoriesSheet(repo, p, rules, targets) { showCategories = false }
    }
    if (showAdaptive) {
        AdaptiveStudioSheet(
            repo = repo,
            prefs = p,
            events = events,
            focusMinutesLeft = focusLeft,
            onTestRealityCheck = { stats ->
                showAdaptive = false
                preview(
                    Challenge(
                        rule = Rule("com.instagram.android", stats.appName, Tier.ADAPTIVE),
                        prefs = p,
                        events = events.filter { it.timestamp >= dayStart() },
                        pass = null,
                        attempt = stats.opensToday,
                        test = true,
                        forcedAction = FrictionAction.REALITY_CHECK,
                        realityStats = stats
                    )
                )
            },
            onClose = { showAdaptive = false }
        )
    }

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
                val cpOn = p.on("childProtectOn")
                val cpToday = events.count { it.timestamp >= dayStart() && it.type == EventType.ADULT_SITE_BLOCKED }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Child Protection", fontSize = 18.sp)
                        Text(
                            when {
                                !cpOn -> "Offline adult website blocker · Off"
                                p.paused -> "Paused by Master Pause"
                                active -> "Active · $cpToday closed today"
                                else -> "Needs Accessibility enabled"
                            },
                            color = if (cpOn && active && !p.paused) accent else Muted,
                            fontSize = 13.sp
                        )
                    }
                    OutlinedButton(onOpenChildProtect, border = HairlineStrong) {
                        Text("Manage", color = accent)
                    }
                }
            }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { studio = !studio }) {
                        Text("Sentence Gate Studio  ${if (studio) "▴" else "▾"}", fontSize = 18.sp)
                        Text(
                            tones.getOrElse(p.number("tone").toInt()) { tones.first() } +
                                if (p.on("smart")) " · Adaptive on" else "",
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
                            Text("Smart adaptive escalation", Modifier.weight(1f))
                            Switch(p.on("smart"), { set("smart", it) })
                        }
                        Text("Uses your configurable Adaptive & Reality Check thresholds below.", fontSize = 13.sp, color = SecondaryText)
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
            Controls(repo, p, targets, onOpenSettings)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ showCategories = true }, Modifier.weight(1f), border = HairlineStrong) { Text("Categories", color = accent) }
                OutlinedButton({ showAdaptive = true }, Modifier.weight(1f), border = HairlineStrong) { Text("Adaptive", color = accent) }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onOpenSpaces, Modifier.weight(1f), border = HairlineStrong, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Spaces", color = accent, fontSize = 11.sp) }
                OutlinedButton(onOpenLimits, Modifier.weight(1f), border = HairlineStrong, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Limits", color = Primary, fontSize = 11.sp) }
                OutlinedButton(onOpenBedtime, Modifier.weight(1f), border = HairlineStrong, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Bedtime", color = if (p.bedtimeConfig().enabled) Amber else Primary, fontSize = 11.sp) }
                OutlinedButton(onOpenIntentions, Modifier.weight(1f), border = HairlineStrong, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Intent", color = SecondaryText, fontSize = 11.sp) }
            }
            Text("APPS", color = Muted, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp), fontSize = 13.sp)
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
            val catId = effectiveCategoryId(r.packageName, r.category, r.isSocialTracked)
            val cat = categoryById(catId, customCats)
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppIcon(r.packageName)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(r.appName, Modifier.fillMaxWidth().clickable { focus.clearFocus(); edit = r }, fontSize = 17.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Badge(if (r.isSocialTracked) "Social" else "Excluded", if (r.isSocialTracked) Coral else Muted) {
                                scope.launch { repo.dao.save(r.copy(isSocialTracked = !r.isSocialTracked)) }
                            }
                            if (cat.id != "NONE") Badge(cat.name, habitColor(cat.colorIndex)) { edit = r }
                        }
                    }
                    Badge(
                        tiers.getOrElse(r.frictionTier.ordinal) { "Free" },
                        when (r.frictionTier) {
                            Tier.HABIT_AND_GATE, Tier.ADAPTIVE -> accent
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
        var selectedCat by remember(r) { mutableStateOf(effectiveCategoryId(r.packageName, r.category, r.isSocialTracked)) }
        var customAdaptiveOn by remember(r) { mutableStateOf(r.customAdaptive.isNotBlank()) }
        val baseTh = remember(r, p.extra) { AdaptiveThresholds.parse(r.customAdaptive) ?: p.adaptiveThresholds() }
        var waitMax by remember(baseTh) { mutableIntStateOf(baseTh.waitMax) }
        var s1Max by remember(baseTh) { mutableIntStateOf(baseTh.oneSentenceMax) }
        var s2Max by remember(baseTh) { mutableIntStateOf(baseTh.twoSentenceMax) }

        AlertDialog(
            onDismissRequest = { edit = null },
            containerColor = CardBlack,
            title = { Text(r.appName) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Friction rule (marks individual override)", color = Muted, fontSize = 12.sp)
                    tiers.forEachIndexed { i, label ->
                        TextButton({
                            val customRaw = if (customAdaptiveOn) AdaptiveThresholds(waitMax, s1Max, s2Max, baseTh.cooldownMinutes, baseTh.cooldownStep, baseTh.cooldownEnabled).serialize() else ""
                            scope.launch {
                                repo.dao.save(
                                    r.copy(
                                        frictionTier = Tier.entries[i],
                                        category = selectedCat,
                                        hasTierOverride = true,
                                        customAdaptive = customRaw,
                                        activePassExpiresAt = 0,
                                        wallExpiry = 0
                                    )
                                )
                            }
                            edit = null
                        }) { Text(label, color = if (i == r.frictionTier.ordinal) accent else Primary) }
                    }
                    HorizontalDivider(color = Muted.copy(alpha = 0.2f))
                    Text("Category", color = Muted, fontSize = 12.sp)
                    Choices(cats.map { it.name }, cats.indexOfFirst { it.id == selectedCat }.coerceAtLeast(0), accent) { idx ->
                        selectedCat = cats[idx].id
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(customAdaptiveOn, { customAdaptiveOn = it })
                        Text("Custom adaptive thresholds", fontSize = 13.sp)
                    }
                    if (customAdaptiveOn) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("3s bump max: $waitMax", fontSize = 12.sp, color = SecondaryText)
                            Row {
                                TextButton({ waitMax = (waitMax - 1).coerceAtLeast(0) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("−") }
                                TextButton({ waitMax = (waitMax + 1).coerceAtMost(20); s1Max = maxOf(s1Max, waitMax); s2Max = maxOf(s2Max, s1Max) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+") }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("1-sentence max: $s1Max", fontSize = 12.sp, color = SecondaryText)
                            Row {
                                TextButton({ s1Max = (s1Max - 1).coerceAtLeast(waitMax) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("−") }
                                TextButton({ s1Max = (s1Max + 1).coerceAtMost(40); s2Max = maxOf(s2Max, s1Max) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+") }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("2-sentence max: $s2Max", fontSize = 12.sp, color = SecondaryText)
                            Row {
                                TextButton({ s2Max = (s2Max - 1).coerceAtLeast(s1Max) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("−") }
                                TextButton({ s2Max = (s2Max + 1).coerceAtMost(60) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({
                    val customRaw = if (customAdaptiveOn) AdaptiveThresholds(waitMax, s1Max, s2Max, baseTh.cooldownMinutes, baseTh.cooldownStep, baseTh.cooldownEnabled).serialize() else ""
                    scope.launch { repo.dao.save(r.copy(category = selectedCat, customAdaptive = customRaw)) }
                    edit = null
                }) { Text("Save", color = accent) }
            },
            dismissButton = { TextButton({ edit = null }) { Text("Cancel", color = Primary) } }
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
    focusSessions: List<FocusSession>,
    today: LocalDate,
    onOpenReport: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    smartInsights: SmartInsightsResult? = null,
    appHeatmap: Array<IntArray>? = null,
    edit: () -> Unit
) {
    val accent = LocalAccent.current
    var avg by rememberSaveable { mutableStateOf(false) }
    val todayStart = remember(today) { dayStart(today) }
    val list = events.filter { avg || it.timestamp >= todayStart }
    fun count(t: EventType) = list.count { it.type == t }
    fun value(n: Int) = if (avg) "%.1f".format(n / 7.0) else n.toString()

    val hours = IntArray(24)
    list.filter { it.type == EventType.SOCIAL_INTERCEPTED || it.type == EventType.SHORT_FORM_BLOCKED }.forEach {
        hours[Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).hour]++
    }
    val peak = hours.maxOrNull() ?: 0
    fun hour(h: Int) = "${if (h % 12 == 0) 12 else h % 12}" + if (h < 12) "A" else "P"
    val peakLabel = if (peak > 0) hour(hours.indexOf(peak)) else null

    val won = count(EventType.SOCIAL_BAILED)
    val lost = count(EventType.SOCIAL_OPENED)
    val winRatePct = if (won + lost == 0) null else ((won * 100f) / (won + lost)).roundToInt()

    val focusRecords = remember(focusSessions) { focusSessions.map { FocusRecord(it.dateKey, it.completedMinutes, it.completed) } }
    val focusSummary = remember(focusRecords, today) { summarizeFocus(focusRecords, today) }
    val datesByHabit = remember(completions) {
        completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { c.habitId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, items) -> items.toSet() }
    }
    val habitConsistency7d = remember(habits, datesByHabit, today) {
        computeOverallConsistencyPercent(habits.map { HabitConsistencyInput(it.daysMask, datesByHabit[it.id].orEmpty()) }, today, 7)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Insights", Modifier.weight(1f), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Choices(listOf("Today", "7-Day Avg"), if (avg) 1 else 0, accent) { avg = it == 1 }
    }
    Spacer(Modifier.height(12.dp))
    WeeklySummaryCard(focusSummary, habitConsistency7d, winRatePct, peakLabel, onOpenReport)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onOpenReport, Modifier.weight(1f), border = HairlineStrong) { Text("Weekly Report", color = accent, fontSize = 12.sp) }
        OutlinedButton(onOpenWrapped, Modifier.weight(1f), border = HairlineStrong) { Text("Monthly Wrapped", color = Primary, fontSize = 12.sp) }
    }
    appHeatmap?.let { AppLaunchHeatmapCard(it, today) }
    smartInsights?.let { si ->
        val ctx = LocalContext.current
        val rulesByPkg = remember(rules) { rules.associateBy { it.packageName } }
        SmartInsightsCard(si) { pkg ->
            rulesByPkg[pkg]?.appName ?: runCatching {
                ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
    }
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
    FocusInsightsCard(focusSessions, today)
    HabitConsistencyCard(habits, completions, today)
    ContributionCalendarCard(completions = completions, habits = habits, today = today, weeks = 16)
    ScreenTime(p, avg, today, rules)
    var selected by remember { mutableIntStateOf(-1) }
    val view = LocalView.current
    Panel {
        Text("24-Hour Danger Heatmap", fontSize = 18.sp)
        Text(
            when {
                selected >= 0 -> "${hour(selected)} · ${value(hours[selected])} impulses"
                peak > 0 -> "Peak · ${hour(hours.indexOf(peak))}"
                else -> "No impulses recorded"
            },
            color = if (selected >= 0) accent else SecondaryText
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
                detectHorizontalDragGestures { change, _ -> pick(change.position.x, size.width) }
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
