package com.omkar.latchgate

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private data class MonthlyEstimate(val weekTotalMs: Long, val prevWeekTotalMs: Long, val monthTotalMs: Long, val daysWithData: Int)

private fun Context.screenReport(today: LocalDate): UsageReport? {
    if (!usageAllowed()) return null
    val now = System.currentTimeMillis()
    val result = UsageReport(today, ZoneId.systemDefault())
    val events = getSystemService(UsageStatsManager::class.java).queryEvents(dayStart(today.minusDays(7)), now) ?: return null
    val e = UsageEvents.Event()
    while (events.hasNextEvent()) {
        events.getNextEvent(e)
        when (e.eventType) {
            1 -> e.packageName?.let { result.resume(it, e.timeStamp) }
            2 -> e.packageName?.let { result.pause(it, e.timeStamp) }
            16, 17, 26 -> result.stop(e.timeStamp)
        }
    }
    result.stop(now)
    return result
}

private fun Context.monthlyEstimate(today: LocalDate): MonthlyEstimate? {
    if (!usageAllowed()) return null
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val start30 = dayStart(today.minusDays(29))
    val stats = getSystemService(UsageStatsManager::class.java)
        .queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start30, now) ?: return null
    val byDayPkg = mutableMapOf<Pair<LocalDate, String>, Long>()
    stats.forEach { s ->
        if (s.totalTimeInForeground <= 0L) return@forEach
        val bucketDay = Instant.ofEpochMilli(s.lastTimeStamp.coerceAtLeast(s.firstTimeStamp))
            .atZone(zone).toLocalDate()
        if (bucketDay.isBefore(today.minusDays(29)) || bucketDay.isAfter(today)) return@forEach
        val key = bucketDay to s.packageName
        byDayPkg[key] = maxOf(byDayPkg[key] ?: 0L, s.totalTimeInForeground)
    }
    val dailyTotals = mutableMapOf<LocalDate, Long>()
    byDayPkg.forEach { (key, ms) -> dailyTotals[key.first] = (dailyTotals[key.first] ?: 0L) + ms }
    val weekStart = today.minusDays(6)
    val prevWeekStart = today.minusDays(13)
    var weekMs = 0L
    var prevMs = 0L
    var monthMs = 0L
    dailyTotals.forEach { (d, ms) ->
        monthMs += ms
        if (!d.isBefore(weekStart)) weekMs += ms
        else if (!d.isBefore(prevWeekStart)) prevMs += ms
    }
    return MonthlyEstimate(weekMs, prevMs, monthMs, dailyTotals.size)
}

private fun duration(ms: Long): String {
    val min = ms / 60000
    return when {
        min >= 60 -> "${min / 60}h ${min % 60}m"
        min > 0 -> "${min}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

fun Preferences.daily(key: String, day: LocalDate, value: Int, maximum: Boolean = false): Preferences {
    val json = runCatching { JSONObject(extra) }.getOrDefault(JSONObject())
    val stats = json.optJSONObject(key) ?: JSONObject()
    val stamp = day.toString()
    val old = stats.optInt(stamp)
    stats.put(stamp, if (maximum) maxOf(old, value) else old + value)
    val cutoff = LocalDate.now().minusDays(6).toString()
    stats.keys().asSequence().filter { it < cutoff }.toList().forEach { stats.remove(it) }
    return set(key, stats)
}

@Composable
fun ScreenTime(p: Preferences, avg: Boolean, today: LocalDate = LocalDate.now(), rules: List<Rule> = emptyList()) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val view = LocalView.current
    var report by remember { mutableStateOf<UsageReport?>(null) }
    var monthly by remember { mutableStateOf<MonthlyEstimate?>(null) }
    var loaded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(today) {
        val job = scope.launch {
            while (isActive) {
                report = withContext(Dispatchers.IO) { runCatching { ctx.screenReport(today) }.getOrNull() }
                monthly = withContext(Dispatchers.IO) { runCatching { ctx.monthlyEstimate(today) }.getOrNull() }
                loaded = true
                delay(60000)
            }
        }
        onPauseOrDispose { job.cancel() }
    }
    val data = report
    val customCats = remember(p.extra) { p.customCategories() }
    val rulesByPkg = remember(rules) { rules.associateBy { it.packageName } }
    val dates = (0..if (avg) 6 else 0).map { today.minusDays(it.toLong()).toString() }
    val stats = remember(p.extra) { runCatching { JSONObject(p.extra) }.getOrDefault(JSONObject()) }
    fun values(key: String) = dates.map { stats.optJSONObject(key)?.optInt(it) ?: 0 }
    val peak = values("bestFocus").maxOrNull() ?: 0

    if (data != null) {
        val millisByPkg = remember(data, avg) {
            (if (avg) data.weekApps else data.apps).mapValues { it.value.millis }
        }
        val split = remember(millisByPkg, rulesByPkg, customCats) {
            computeCategorySplit(millisByPkg) { pkg ->
                val r = rulesByPkg[pkg]
                val catId = effectiveCategoryId(pkg, r?.category ?: "NONE", r?.isSocialTracked == true)
                categoryById(catId, customCats).kind
            }
        }
        CategorySplitCard(split, avg)
    }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Screen time", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Badge("Estimated", Muted)
        }
        if (data == null) Text(if (!loaded) "Reading usage…" else "Enable Usage access to see screen time.", color = Muted)
        else {
            var pickedDay by remember { mutableIntStateOf(-1) }
            val total = if (avg) data.days.sum() / 7 else data.days.last()
            Text(duration(total), style = Counter, fontSize = 32.sp, color = accent)
            Text(
                if (pickedDay in 0..6) "${data.today.minusDays(6L - pickedDay)} · ${duration(data.days[pickedDay])} (tap bar to clear)"
                else "Estimated foreground events · last seven days",
                fontSize = 12.sp,
                color = if (pickedDay in 0..6) accent else Muted
            )
            val max = data.days.maxOrNull()!!.coerceAtLeast(1)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                data.days.forEachIndexed { i, ms ->
                    Column(
                        Modifier.weight(1f).clickable {
                            view.pulse(Feedback.Tick)
                            pickedDay = if (pickedDay == i) -1 else i
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("${ms / 60000}", color = SecondaryText, fontSize = 10.sp)
                        Spacer(
                            Modifier.width(16.dp).height((4 + 68f * ms / max).dp)
                                .background(
                                    when {
                                        pickedDay == i -> Primary
                                        i == 6 -> accent
                                        else -> accent.copy(0.38f)
                                    },
                                    CircleShape
                                )
                        )
                        Text(data.today.minusDays(6L - i).dayOfWeek.name.take(2), fontSize = 10.sp, color = Muted)
                    }
                }
            }
            Text("Minutes by day · hourly activity below", fontSize = 12.sp, color = Muted)
            val hours = if (avg) data.weekHours else data.hours
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                hours.forEach { ms ->
                    val strength = (ms / (3600000f * dates.size)).coerceIn(0f, 1f)
                    Spacer(
                        Modifier.weight(1f).height(26.dp).background(
                            lerp(CellEmpty, accent, strength),
                            RoundedCornerShape(3.dp)
                        )
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("12A", "6A", "12P", "6P", "11P").forEach { Text(it, fontSize = 11.sp, color = Muted) }
            }
            monthly?.let { m ->
                val wkDelta = percentDelta(m.weekTotalMs, m.prevWeekTotalMs)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("30d daily summary (${m.daysWithData}d retained)", color = Muted, fontSize = 11.sp)
                    Text("${duration(m.monthTotalMs)} · ${formatDelta(wkDelta)}", style = Counter, color = SecondaryText, fontSize = 11.sp)
                }
            }
        }
        Text("Longest completed focus · " + if (peak == 0) "—" else "${peak}m", color = Primary)
    }
    if (data != null) {
        var sort by rememberSaveable { mutableIntStateOf(0) }
        var limit by remember(data.today) { mutableIntStateOf(5) }
        val entries = remember(data, avg, sort) {
            (if (avg) data.weekApps else data.apps).entries.sortedByDescending {
                if (sort == 0) it.value.millis else it.value.opens.toLong()
            }
        }
        Panel {
            Choices(listOf("Most time", "Most opens"), sort, accent) { sort = it }
            entries.take(limit).forEach { (pkg, t) ->
                val name = remember(pkg) {
                    runCatching {
                        ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppIcon(pkg)
                    Text(name, Modifier.weight(1f), maxLines = 2)
                    Column(horizontalAlignment = Alignment.End) {
                        Text(duration(t.millis / dates.size), style = Counter)
                        Text(if (avg) "%.1f opens/day".format(t.opens / 7.0) else "${t.opens} opens", color = Muted, fontSize = 12.sp)
                    }
                }
            }
            if (entries.size > limit) TextButton({ limit += 10 }) { Text("More apps", color = accent) }
            Text("Android event history may be incomplete. Averages include all seven days.", fontSize = 12.sp, color = Muted)
        }
    }
    if (p.on("intent")) Panel {
        Text(if (avg) "Reasons · past seven days" else "Reasons today", fontWeight = FontWeight.Bold)
        intentions.forEachIndexed { i, name ->
            Row { Text(name, Modifier.weight(1f)); Text(values("reason$i").sum().toString(), style = Counter, color = accent) }
        }
    }
}
