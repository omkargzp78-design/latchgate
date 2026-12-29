package com.omkar.latchgate

import android.app.usage.UsageStatsManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLimitsSheet(
    repo: Repository,
    targets: List<Target>,
    budgets: List<AppBudget>,
    today: LocalDate,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()

    var usedToday by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var usedWeek by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var dailyHistory by remember { mutableStateOf<Map<String, List<Int>>>(emptyMap()) }
    var pickingApp by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Target, AppBudget>?>(null) }

    LaunchedEffect(today) {
        withContext(Dispatchers.IO) {
            if (!ctx.usageAllowed()) return@withContext
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val stats = ctx.getSystemService(UsageStatsManager::class.java)
                .queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStart(today.minusDays(6)), now)
                ?: return@withContext
            val byDayPkg = HashMap<Pair<LocalDate, String>, Long>()
            stats.forEach { s ->
                if (s.totalTimeInForeground <= 0L) return@forEach
                val d = Instant.ofEpochMilli(s.lastTimeStamp.coerceAtLeast(s.firstTimeStamp)).atZone(zone).toLocalDate()
                if (d.isBefore(today.minusDays(6)) || d.isAfter(today)) return@forEach
                val k = d to s.packageName
                byDayPkg[k] = maxOf(byDayPkg[k] ?: 0L, s.totalTimeInForeground)
            }
            val tMap = HashMap<String, Int>()
            val wMap = HashMap<String, Int>()
            val hMap = HashMap<String, MutableList<Int>>()
            byDayPkg.forEach { (k, ms) ->
                val mins = (ms / 60_000L).toInt()
                if (mins <= 0) return@forEach
                val (d, pkg) = k
                if (d == today) tMap[pkg] = mins
                wMap[pkg] = (wMap[pkg] ?: 0) + mins
                hMap.getOrPut(pkg) { mutableListOf() }.add(mins)
            }
            usedToday = tMap
            usedWeek = wMap
            dailyHistory = hMap
        }
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Smart App Limits", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Optional budgets & gentle reminders. Emergency apps stay unrestricted.", color = Muted, fontSize = 12.sp)
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }

            OutlinedButton({ pickingApp = true }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                Text("＋ Add app limit", color = accent)
            }

            if (budgets.isEmpty()) {
                Panel(color = CardElevated) {
                    Text("No app budgets configured", fontWeight = FontWeight.SemiBold)
                    Text("Set weekday/weekend daily or weekly minute budgets. Historical suggestions always require your approval before applying.", color = SecondaryText, fontSize = 12.sp)
                }
            } else {
                budgets.forEach { b ->
                    val label = targets.find { it.pkg == b.packageName }?.label ?: b.packageName
                    val eval = remember(b, usedToday, usedWeek, today) {
                        evaluateAppBudget(
                            b.dailyWeekdayMin, b.dailyWeekendMin, b.weeklyMin,
                            usedToday[b.packageName] ?: 0, usedWeek[b.packageName] ?: 0, today
                        )
                    }
                    val statusColor = when (eval.status) {
                        BudgetStatus.EXCEEDED -> Coral
                        BudgetStatus.APPROACHING -> Amber
                        else -> accent
                    }
                    Panel(color = CardElevated) {
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                editing = Target(b.packageName, label) to b
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppIcon(b.packageName)
                            Column(Modifier.weight(1f)) {
                                Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    buildString {
                                        if (eval.dailyLimitMinutes > 0) append("Today ${eval.dailyUsedMinutes}/${eval.dailyLimitMinutes}m")
                                        if (eval.dailyLimitMinutes > 0 && eval.weeklyLimitMinutes > 0) append(" · ")
                                        if (eval.weeklyLimitMinutes > 0) append("Week ${eval.weeklyUsedMinutes}/${eval.weeklyLimitMinutes}m")
                                    },
                                    color = SecondaryText, fontSize = 12.sp
                                )
                            }
                            Badge(
                                when (eval.status) {
                                    BudgetStatus.EXCEEDED -> "Over"
                                    BudgetStatus.APPROACHING -> "${eval.dailyRemainingMinutes}m left"
                                    BudgetStatus.OK -> "${eval.dailyRemainingMinutes}m left"
                                    BudgetStatus.NO_LIMIT -> "Off"
                                },
                                statusColor
                            )
                        }
                        if (eval.dailyLimitMinutes > 0) {
                            LinearProgressIndicator(
                                progress = { (eval.dailyUsedMinutes.toFloat() / eval.dailyLimitMinutes.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = statusColor, trackColor = CellEmpty
                            )
                        }
                    }
                }
            }
        }
    }

    if (pickingApp) {
        var q by remember { mutableStateOf("") }
        val search = remember(targets) { AppSearch(targets) }
        val matches = remember(search, q) { search.matches(q) }
        AlertDialog(
            onDismissRequest = { pickingApp = false },
            containerColor = CardBlack,
            title = { Text("Choose app") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(q, { q = it.take(60) }, label = { Text("Search apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    matches.take(8).forEach { t ->
                        TextButton({
                            pickingApp = false
                            val existing = budgets.find { it.packageName == t.pkg } ?: AppBudget(t.pkg, dailyWeekdayMin = 30, dailyWeekendMin = 45, weeklyMin = 0, remindEnabled = 1)
                            editing = t to existing
                        }) { Text(t.label, color = Primary) }
                    }
                }
            },
            confirmButton = { TextButton({ pickingApp = false }) { Text("Cancel", color = accent) } }
        )
    }

    editing?.let { (target, b) ->
        var wd by remember(b) { mutableIntStateOf(b.dailyWeekdayMin) }
        var we by remember(b) { mutableIntStateOf(b.dailyWeekendMin) }
        var wk by remember(b) { mutableIntStateOf(b.weeklyMin) }
        var remind by remember(b) { mutableStateOf(b.remindEnabled == 1) }
        val suggestion = remember(dailyHistory, b.packageName) { suggestDailyBudgetMinutes(dailyHistory[b.packageName].orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = CardBlack,
            title = { Text(target.label) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (suggestion != null) {
                        Panel(color = CardElevated) {
                            Text("Suggested weekday limit: ${suggestion}m/day", fontSize = 12.sp, color = accent)
                            Text("Based on 85% of your real 7-day average. Tap to apply.", fontSize = 11.sp, color = Muted)
                            TextButton({ wd = suggestion; we = (suggestion + 15).coerceAtMost(240) }) { Text("Apply suggestion", color = accent) }
                        }
                    }
                    StepperRow("Weekday daily", wd, 5, 0, 360) { wd = it }
                    StepperRow("Weekend daily", we, 5, 0, 360) { we = it }
                    StepperRow("Weekly total (0=off)", wk, 15, 0, 1200) { wk = it }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Gentle budget reminders", Modifier.weight(1f), fontSize = 13.sp)
                        Switch(remind, { remind = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    {
                        scope.launch {
                            repo.dao.saveBudget(AppBudget(target.pkg, wd, we, wk, if (remind) 1 else 0))
                            editing = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (budgets.any { it.packageName == target.pkg }) {
                        TextButton({
                            scope.launch { repo.dao.removeBudget(target.pkg); editing = null }
                        }) { Text("Remove", color = Coral) }
                    }
                    TextButton({ editing = null }) { Text("Cancel", color = SecondaryText) }
                }
            }
        )
    }
}

@Composable
private fun StepperRow(label: String, value: Int, step: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("$label: ${value}m", fontSize = 12.sp, color = SecondaryText)
        Row {
            TextButton({ onChange((value - step).coerceAtLeast(min)) }) { Text("−") }
            TextButton({ onChange((value + step).coerceAtMost(max)) }) { Text("+") }
        }
    }
}
