package com.omkar.latchgate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun formatDurationShort(ms: Long): String {
    val min = ms / 60_000L
    return when {
        min >= 60 -> "${min / 60}h ${min % 60}m"
        min > 0 -> "${min}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

@Composable
fun WeeklySummaryCard(
    focusSummary: FocusSummary,
    habitConsistency7d: Int,
    winRatePercent: Int?,
    peakHourLabel: String?,
    onOpenReport: () -> Unit = {}
) {
    val accent = LocalAccent.current
    val focusDelta = percentDelta(focusSummary.weekMinutes.toLong(), focusSummary.prevWeekMinutes.toLong())
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Weekly summary", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Badge("Report →", accent, onOpenReport)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryBox(
                label = "Focus (7d)",
                value = "${focusSummary.weekMinutes}m",
                sub = formatDelta(focusDelta),
                valueColor = accent,
                modifier = Modifier.weight(1f)
            )
            SummaryBox(
                label = "Habit rate",
                value = "$habitConsistency7d%",
                sub = "Last 7 scheduled",
                valueColor = Primary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryBox(
                label = "Win rate",
                value = winRatePercent?.let { "$it%" } ?: "—",
                sub = "Bailed vs opened",
                valueColor = if ((winRatePercent ?: 0) >= 50) accent else Amber,
                modifier = Modifier.weight(1f)
            )
            SummaryBox(
                label = "Peak hour",
                value = peakHourLabel ?: "—",
                sub = "Most impulses",
                valueColor = if (peakHourLabel != null) Coral else Muted,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryBox(label: String, value: String, sub: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardElevated)
            .border(Hairline, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = Muted, fontSize = 11.sp)
        Text(value, style = Counter, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = valueColor)
        Text(sub, color = SecondaryText, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun CategorySplitCard(split: CategorySplit, avg: Boolean) {
    val accent = LocalAccent.current
    if (split.totalMs <= 0L) return
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (avg) "Usage balance · 7d" else "Usage balance · today", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Badge("Estimated", Muted)
        }
        Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
            if (split.productiveMs > 0L) Spacer(Modifier.weight(split.productiveMs.toFloat()).height(12.dp).background(accent))
            if (split.neutralMs > 0L) Spacer(Modifier.weight(split.neutralMs.toFloat()).height(12.dp).background(Untyped))
            if (split.distractingMs > 0L) Spacer(Modifier.weight(split.distractingMs.toFloat()).height(12.dp).background(Coral))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SplitLegend("Productive", "${split.productivePercent}% · ${formatDurationShort(split.productiveMs)}", accent)
            SplitLegend("Neutral", "${split.neutralPercent}%", SecondaryText)
            SplitLegend("Distracting", "${split.distractingPercent}% · ${formatDurationShort(split.distractingMs)}", Coral)
        }
        Text("Based on your App Categories and Android foreground events.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun SplitLegend(title: String, detail: String, color: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Spacer(Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(title, color = SecondaryText, fontSize = 11.sp)
        }
        Text(detail, style = Counter, color = color, fontSize = 11.sp)
    }
}

@Composable
fun FocusInsightsCard(sessions: List<FocusSession>, today: LocalDate) {
    val accent = LocalAccent.current
    val view = LocalView.current
    val records = remember(sessions) {
        sessions.map { FocusRecord(it.dateKey, it.completedMinutes, it.completed) }
    }
    val summary = remember(records, today) { summarizeFocus(records, today) }
    var range30 by rememberSaveable { mutableStateOf(false) }
    val series = if (range30) summary.daily30 else summary.daily7
    val maxMin = series.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
    var selectedIdx by remember(range30) { mutableIntStateOf(-1) }
    val fmt = remember { DateTimeFormatter.ofPattern("MMM d · HH:mm").withZone(ZoneId.systemDefault()) }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Focus minutes", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Measured directly by LatchGate", color = Muted, fontSize = 11.sp)
            }
            Choices(listOf("7D", "30D"), if (range30) 1 else 0, accent) { range30 = it == 1 }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryBox("7d total", "${summary.weekMinutes}m", formatDelta(percentDelta(summary.weekMinutes.toLong(), summary.prevWeekMinutes.toLong())), accent, Modifier.weight(1f))
            SummaryBox("30d total", "${summary.monthMinutes}m", "${summary.completedSessions} completed", Primary, Modifier.weight(1f))
        }

        val picked = series.getOrNull(selectedIdx)
        Text(
            picked?.let { "${it.date.format(dayFmt)} · ${it.minutes}m (${it.sessions} completed)" }
                ?: "Tap or scrub bars to inspect daily focus minutes",
            color = if (picked != null) accent else Muted,
            fontSize = 12.sp
        )

        Canvas(
            Modifier.fillMaxWidth().height(110.dp).pointerInput(series.size) {
                detectTapGestures { offset ->
                    val idx = ((offset.x / size.width) * series.size).toInt().coerceIn(0, series.lastIndex)
                    if (selectedIdx != idx) view.pulse(Feedback.Tick)
                    selectedIdx = idx
                }
            }.pointerInput(series.size) {
                // Horizontal-only drag so vertical scrolling passes smoothly to the parent column.
                detectHorizontalDragGestures { change, _ ->
                    val idx = ((change.position.x / size.width) * series.size).toInt().coerceIn(0, series.lastIndex)
                    if (selectedIdx != idx) view.pulse(Feedback.Tick)
                    selectedIdx = idx
                }
            }
        ) {
            val step = size.width / series.size
            series.forEachIndexed { i, stat ->
                val f = stat.minutes.toFloat() / maxMin
                val h = if (stat.minutes == 0) 4.dp.toPx() else (8.dp.toPx() + f * (size.height - 8.dp.toPx()))
                val barColor = when {
                    selectedIdx == i -> Primary
                    stat.minutes == 0 -> CellEmpty
                    i == series.lastIndex -> accent
                    else -> accent.copy(alpha = 0.45f + 0.45f * f)
                }
                drawRoundRect(
                    barColor,
                    Offset(step * (i + 0.16f), size.height - h),
                    Size((step * 0.68f).coerceAtLeast(2f), h),
                    CornerRadius(3.dp.toPx())
                )
            }
        }

        if (sessions.isEmpty()) {
            Text("Focus session history records sessions started in Beta 6.", color = Muted, fontSize = 12.sp)
        } else {
            HorizontalDivider(color = Muted.copy(alpha = 0.15f))
            Text("RECENT SESSIONS", color = Muted, fontSize = 11.sp)
            sessions.take(5).forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(s.label, fontSize = 14.sp, maxLines = 1)
                        Text(
                            "${s.mode.lowercase().replaceFirstChar { it.uppercase() }} · ${fmt.format(Instant.ofEpochMilli(s.endedAt))}" +
                                if (s.totalCycles > 1) " · C${s.cyclesCompleted}/${s.totalCycles}" else "",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                    Badge(
                        if (s.completed) "${s.completedMinutes}m ✓" else "${s.completedMinutes}m partial",
                        if (s.completed) accent else Amber
                    )
                }
            }
        }
    }
}

@Composable
fun HabitConsistencyCard(habits: List<Habit>, completions: List<HabitCompletion>, today: LocalDate) {
    val accent = LocalAccent.current
    if (habits.isEmpty()) return
    val datesByHabit = remember(completions) {
        completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { c.habitId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.toSet() }
    }
    val overall7 = remember(habits, datesByHabit, today) {
        computeOverallConsistencyPercent(
            habits.map { HabitConsistencyInput(it.daysMask, datesByHabit[it.id].orEmpty()) },
            today, 7
        )
    }
    val overall30 = remember(habits, datesByHabit, today) {
        computeOverallConsistencyPercent(
            habits.map { HabitConsistencyInput(it.daysMask, datesByHabit[it.id].orEmpty()) },
            today, 30
        )
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Habit consistency", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Badge("7d $overall7% · 30d $overall30%", accent)
        }
        habits.take(6).forEach { h ->
            val st = remember(datesByHabit, h.id, h.daysMask, today) {
                computeHabitStreak(datesByHabit[h.id].orEmpty(), h.daysMask, today)
            }
            val color = habitColor(h.colorIndex)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(h.title, Modifier.weight(1f), fontSize = 14.sp, maxLines = 1)
                    Text("${st.current}d · ${st.recentRatePercent}%", style = Counter, color = if (st.recentRatePercent >= 80) color else SecondaryText, fontSize = 12.sp)
                }
                LinearProgressIndicator(
                    progress = { (st.recentRatePercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = color,
                    trackColor = CellEmpty
                )
            }
        }
    }
}
