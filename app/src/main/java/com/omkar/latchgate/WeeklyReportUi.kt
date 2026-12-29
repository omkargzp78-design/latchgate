package com.omkar.latchgate

import android.app.usage.UsageStatsManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private fun formatMsCompact(ms: Long): String {
    val min = ms / 60_000L
    return when {
        min >= 60 -> "${min / 60}h ${min % 60}m"
        min > 0 -> "${min}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReportSheet(
    prefs: Preferences,
    habits: List<Habit>,
    completions: List<HabitCompletion>,
    focusSessions: List<FocusSession>,
    ledger: List<Entry>,
    impulses: List<Impulse>,
    rules: List<Rule>,
    today: LocalDate,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val zone = remember { ZoneId.systemDefault() }
    val customCats = remember(prefs.extra) { prefs.customCategories() }
    val rulesByPkg = remember(rules) { rules.associateBy { it.packageName } }

    var screenThis by remember { mutableStateOf<Long?>(null) }
    var screenPrev by remember { mutableStateOf<Long?>(null) }
    var distracting by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var hideAppNames by remember { mutableStateOf(true) }
    var shareNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(today, rules) {
        withContext(Dispatchers.IO) {
            if (!ctx.usageAllowed()) return@withContext
            val now = System.currentTimeMillis()
            val stats = ctx.getSystemService(UsageStatsManager::class.java)
                .queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStart(today.minusDays(13)), now)
                ?: return@withContext
            val weekStart = today.minusDays(6)
            val prevStart = today.minusDays(13)
            var thisMs = 0L
            var prevMs = 0L
            val distMap = HashMap<String, Long>()
            val byDayPkg = HashMap<Pair<LocalDate, String>, Long>()
            stats.forEach { s ->
                if (s.totalTimeInForeground <= 0L) return@forEach
                val d = Instant.ofEpochMilli(s.lastTimeStamp.coerceAtLeast(s.firstTimeStamp)).atZone(zone).toLocalDate()
                if (d.isBefore(prevStart) || d.isAfter(today)) return@forEach
                val key = d to s.packageName
                byDayPkg[key] = maxOf(byDayPkg[key] ?: 0L, s.totalTimeInForeground)
            }
            byDayPkg.forEach { (key, ms) ->
                val (d, pkg) = key
                if (!d.isBefore(weekStart)) {
                    thisMs += ms
                    val r = rulesByPkg[pkg]
                    val catId = effectiveCategoryId(pkg, r?.category ?: "NONE", r?.isSocialTracked == true)
                    if (categoryById(catId, customCats).kind == CategoryKind.DISTRACTING) {
                        distMap[pkg] = (distMap[pkg] ?: 0L) + ms
                    }
                } else {
                    prevMs += ms
                }
            }
            screenThis = thisMs
            screenPrev = prevMs
            distracting = distMap
        }
    }

    val datesByHabit = remember(completions) {
        completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { c.habitId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.toSet() }
    }
    val report = remember(habits, completions, focusSessions, ledger, impulses, distracting, screenThis, screenPrev, today) {
        buildWeeklyReport(
            today = today,
            zone = zone,
            habits = habits.map { HabitConsistencyInput(it.daysMask, datesByHabit[it.id].orEmpty()) },
            completions = completions.map { ReportHabitCompletion(it.habitId, it.dateKey) },
            focusItems = focusSessions.map { ReportFocusItem(it.dateKey, it.completedMinutes, it.completed, it.mode, it.cyclesCompleted) },
            ledger = ledger.map { ReportLedgerItem(it.deltaPasses, it.durationMinutes, it.timestamp) },
            impulses = impulses.map { ReportImpulseItem(it.type, it.timestamp) },
            distractingByPkg = distracting,
            screenTimeMs = screenThis,
            prevScreenTimeMs = screenPrev
        )
    }

    val fmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    fun appLabel(pkg: String): String =
        rulesByPkg[pkg]?.appName ?: runCatching {
            ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Weekly Report", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("${report.startDate.format(fmt)} – ${report.endDate.format(fmt)}", color = Muted, fontSize = 12.sp)
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }

            shareNote?.let { Badge(it, accent) }

            Panel(color = CardElevated) {
                Text("Focus & habits", fontWeight = FontWeight.Bold)
                ReportRow("Total focus time", "${report.totalFocusMinutes}m", formatDelta(percentDelta(report.totalFocusMinutes.toLong(), report.prevFocusMinutes.toLong())), accent)
                ReportRow("Completed Pomodoro cycles", "${report.completedPomodoroCycles}", null)
                ReportRow("Longest completed focus", if (report.longestFocusMinutes > 0) "${report.longestFocusMinutes}m" else "—", null)
                ReportRow("Habit completion rate", "${report.habitCompletionPercent}%", "${report.habitsCompleted} completed this week")
                ReportRow(
                    "Most productive day",
                    report.mostProductiveDay?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.ENGLISH) ?: "—",
                    null
                )
            }

            Panel(color = CardElevated) {
                Text("Passes & gates", fontWeight = FontWeight.Bold)
                ReportRow("Passes earned", "${report.passesEarned} (${report.minutesEarned}m)", null, accent)
                ReportRow("Passes spent", "${report.passesSpent} (${report.minutesSpent}m)", null)
                ReportRow("Gate bailouts", "${report.gateBailouts}", "Chose to exit after pausing", accent)
            }

            Panel(color = CardElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Screen time", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Badge("Estimated", Muted)
                }
                val st = report.screenTimeMs
                if (st == null) {
                    Text("Enable Usage access to include Android screen-time comparisons.", color = Muted, fontSize = 12.sp)
                } else {
                    ReportRow("Past 7 days", formatMsCompact(st), report.prevScreenTimeMs?.let { formatDelta(percentDelta(st, it)) })
                    if (report.topDistractingApps.isNotEmpty()) {
                        Text("Most distracting apps", color = Muted, fontSize = 12.sp)
                        report.topDistractingApps.forEachIndexed { idx, (pkg, ms) ->
                            Row(Modifier.fillMaxWidth()) {
                                Text("${idx + 1}. ${appLabel(pkg)}", Modifier.weight(1f), fontSize = 13.sp, maxLines = 1)
                                Text(formatMsCompact(ms), style = Counter, color = Coral, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            if (report.observations.isNotEmpty()) {
                Panel(color = CardElevated) {
                    Text("Factual observations", fontWeight = FontWeight.Bold)
                    report.observations.forEach { obs ->
                        Text("• $obs", color = SecondaryText, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            } else {
                Text("Keep using LatchGate to unlock week-over-week factual observations once enough history is recorded.", color = Muted, fontSize = 12.sp)
            }

            Panel(color = CardElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide app names when sharing", Modifier.weight(1f), fontSize = 13.sp)
                    Switch(hideAppNames, { hideAppNames = it })
                }
                Button(
                    {
                        val ok = shareWeeklyReportImage(ctx, report, accentArgbFor(prefs), hideAppNames, ::appLabel)
                        shareNote = if (ok) "Report image ready to share." else "Could not create report image."
                    },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) { Text("Share report image", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String, sub: String?, valueColor: Color = Primary) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = SecondaryText, fontSize = 13.sp)
            if (!sub.isNullOrBlank()) Text(sub, color = Muted, fontSize = 11.sp)
        }
        Text(value, style = Counter, color = valueColor, fontSize = 14.sp)
    }
}
