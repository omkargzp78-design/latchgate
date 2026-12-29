package com.omkar.latchgate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorningBriefingSheet(
    briefing: MorningBriefingData,
    upcomingHabits: List<Habit>,
    activeSpaceName: String?,
    onStartFocus: () -> Unit,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Morning Briefing", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            Panel(color = CardElevated) {
                Text("Yesterday’s recap", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${briefing.yesterdayHabitsDone}", style = Counter, fontSize = 26.sp, color = accent)
                        Text("Habits done", color = SecondaryText, fontSize = 12.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("${briefing.yesterdayFocusMinutes}m", style = Counter, fontSize = 26.sp, color = Primary)
                        Text("Focus time", color = SecondaryText, fontSize = 12.sp)
                    }
                }
            }
            Panel(color = CardElevated) {
                Text("Today’s plan", fontWeight = FontWeight.Bold)
                activeSpaceName?.let { Badge("Space: $it", accent) }
                if (upcomingHabits.isEmpty()) {
                    Text("No habits remaining today.", color = SecondaryText, fontSize = 13.sp)
                } else {
                    upcomingHabits.forEach { h ->
                        Text("• ${h.title}", fontSize = 14.sp, color = Primary)
                    }
                }
            }
            Button(
                onStartFocus,
                Modifier.fillMaxWidth().heightIn(min = 50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) { Text("Start Focus Session", fontWeight = FontWeight.Bold) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EveningReflectionSheet(
    repo: Repository,
    today: LocalDate,
    existing: DailyReflection?,
    habitsDone: Int,
    focusMinutes: Int,
    gateBailouts: Int,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    var wins by remember(existing) { mutableStateOf(existing?.wins.orEmpty()) }
    var distractions by remember(existing) { mutableStateOf(existing?.distractions.orEmpty()) }
    var mood by remember(existing) { mutableIntStateOf(existing?.mood ?: 2) }
    val moods = listOf("Drained", "Okay", "Steady", "Focused", "Great")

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
                Text("Evening Reflection", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Close", color = SecondaryText) }
            }
            Panel(color = CardElevated) {
                Text("$habitsDone habits · ${focusMinutes}m focus · $gateBailouts gate bailouts", style = Counter, color = accent, fontSize = 12.sp)
            }
            Text("How did today feel?", color = Muted, fontSize = 12.sp)
            Choices(moods, mood.coerceIn(0, moods.lastIndex), accent) { mood = it }
            OutlinedTextField(
                wins, { wins = it.take(300) },
                label = { Text("What went well today?") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp)
            )
            OutlinedTextField(
                distractions, { distractions = it.take(300) },
                label = { Text("What pulled your attention away?") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp)
            )
            Button(
                {
                    scope.launch {
                        repo.dao.saveReflection(
                            DailyReflection(
                                dateKey = today.toString(),
                                wins = wins.trim(),
                                distractions = distractions.trim(),
                                mood = mood,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        onClose()
                    }
                },
                Modifier.fillMaxWidth().heightIn(min = 50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) { Text("Save reflection", fontWeight = FontWeight.Bold) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimelineSheet(
    items: List<TimelineItem>,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val fmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }
    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Focus Timeline", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            if (items.isEmpty()) {
                Panel(color = CardElevated) {
                    Text("No events recorded today yet.", fontWeight = FontWeight.SemiBold)
                    Text("Completed focus sessions, habit check-ins, and gate choices appear chronologically here.", color = SecondaryText, fontSize = 12.sp)
                }
            } else {
                items.forEach { item ->
                    val col = when (item.kind) {
                        TimelineKind.FOCUS -> accent
                        TimelineKind.HABIT -> Sky
                        TimelineKind.GATE_BAILED -> accent
                        TimelineKind.GATE_OPENED -> Amber
                        TimelineKind.SHORT_FORM -> Coral
                    }
                    Panel(color = CardElevated) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(fmt.format(Instant.ofEpochMilli(item.timestamp)), style = Counter, color = Muted, fontSize = 12.sp)
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(item.detail, color = col, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppLaunchHeatmapCard(
    grid: Array<IntArray>,
    today: LocalDate
) {
    val maxVal = remember(grid) { grid.flatMap { it.toList() }.maxOrNull()?.coerceAtLeast(1) ?: 1 }
    val total = remember(grid) { grid.sumOf { it.sum() } }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("App Launch Heatmap (7×24)", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Badge(if (total == 0) "Quiet" else "$total events", if (total == 0) Muted else Amber)
        }
        Text("Shows when distracting apps were repeatedly opened or bounced over the last 7 days.", color = Muted, fontSize = 11.sp)
        Canvas(Modifier.fillMaxWidth().height(112.dp)) {
            val cols = 24
            val rows = 7
            val gap = 2.dp.toPx()
            val cellW = (size.width - gap * (cols - 1)) / cols
            val cellH = (size.height - gap * (rows - 1)) / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val v = grid[r][c]
                    val col = if (v == 0) CellEmpty else {
                        val f = (v.toFloat() / maxVal).coerceIn(0.28f, 1f)
                        if (f > 0.72f) Coral.copy(alpha = 0.55f + 0.45f * f)
                        else Amber.copy(alpha = 0.25f + 0.7f * f)
                    }
                    drawRoundRect(col, Offset(c * (cellW + gap), r * (cellH + gap)), Size(cellW, cellH), CornerRadius(2.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12A", "6A", "12P", "6P", "11P").forEach { Text(it, color = Muted, fontSize = 10.sp) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitChainsSheet(
    repo: Repository,
    chains: List<HabitChain>,
    habits: List<Habit>,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }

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
                Text("Habit Chains", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            Text("Connect habits into ordered morning, evening, or custom routines.", color = Muted, fontSize = 12.sp)
            OutlinedButton({ creating = !creating }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                Text(if (creating) "Cancel new chain" else "＋ New chain", color = accent)
            }

            if (creating) {
                var name by remember { mutableStateOf("") }
                var periodIdx by remember { mutableIntStateOf(0) }
                var selected by remember { mutableStateOf(emptyList<Long>()) }
                val periods = listOf("MORNING", "EVENING", "CUSTOM")
                Panel(color = CardElevated) {
                    OutlinedTextField(name, { name = it.take(32) }, label = { Text("Chain name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Choices(listOf("Morning", "Evening", "Custom"), periodIdx, accent) { periodIdx = it }
                    habits.forEach { h ->
                        val on = h.id in selected
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                selected = if (on) selected - h.id else selected + h.id
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(on, null)
                            Text(h.title, Modifier.padding(start = 6.dp), fontSize = 13.sp)
                        }
                    }
                    Button(
                        {
                            scope.launch {
                                repo.dao.saveChain(
                                    HabitChain(
                                        name = name.trim(),
                                        iconKey = if (periodIdx == 0) "sun" else if (periodIdx == 1) "moon" else "check",
                                        colorIndex = periodIdx,
                                        habitIdsCsv = selected.joinToString(","),
                                        period = periods[periodIdx]
                                    )
                                )
                                creating = false
                            }
                        },
                        Modifier.fillMaxWidth(),
                        enabled = name.isNotBlank() && selected.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                    ) { Text("Save chain", fontWeight = FontWeight.Bold) }
                }
            }

            if (chains.isEmpty() && !creating) {
                Panel(color = CardElevated) {
                    Text("No habit chains yet", fontWeight = FontWeight.SemiBold)
                    Text("Link two or more habits to follow a step-by-step morning or evening routine.", color = SecondaryText, fontSize = 12.sp)
                }
            } else {
                val doneIds = remember(habits) { habits.filter { it.isCompletedToday }.map { it.id }.toSet() }
                val habitMap = remember(habits) { habits.associateBy { it.id } }
                chains.forEach { chain ->
                    val ids = remember(chain.habitIdsCsv) { parseIdCsv(chain.habitIdsCsv) }
                    val prog = remember(ids, doneIds) { evaluateHabitChain(ids, doneIds) }
                    val col = habitColor(chain.colorIndex)
                    Panel(color = CardElevated) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(chain.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text("${chain.period.lowercase().replaceFirstChar { it.uppercase() }} · ${prog.completed}/${prog.total}", color = Muted, fontSize = 11.sp)
                            }
                            TextButton({ scope.launch { repo.dao.removeChain(chain.id) } }) { Text("Delete", color = Coral, fontSize = 11.sp) }
                        }
                        Text(
                            ids.mapNotNull { habitMap[it]?.title }.joinToString(" → "),
                            color = SecondaryText, fontSize = 12.sp
                        )
                        if (prog.isComplete) Badge("Chain complete ✓", col)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistractionJournalSheet(
    repo: Repository,
    thoughts: List<DistractionThought>,
    currentSessionLabel: String,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    val fmt = remember { DateTimeFormatter.ofPattern("MMM d · HH:mm").withZone(ZoneId.systemDefault()) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Distraction Journal", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            Text("Park distracting thoughts locally so you can stay in focus and revisit them later.", color = Muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(draft, { draft = it.take(180) }, label = { Text("Capture a thought…") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    {
                        val text = draft.trim()
                        draft = ""
                        scope.launch { repo.dao.addDistraction(DistractionThought(text = text, sessionLabel = currentSessionLabel)) }
                    },
                    enabled = draft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) { Text("Add") }
            }
            if (thoughts.isEmpty()) {
                Panel(color = CardElevated) { Text("Your mind is clear — no captured thoughts yet.", color = SecondaryText, fontSize = 13.sp) }
            } else {
                thoughts.forEach { t ->
                    Panel(color = CardElevated) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.text, color = if (t.resolved == 1) Muted else Primary, fontSize = 14.sp)
                                Text(
                                    fmt.format(Instant.ofEpochMilli(t.timestamp)) + if (t.sessionLabel.isNotBlank()) " · ${t.sessionLabel}" else "",
                                    color = Muted, fontSize = 10.sp
                                )
                            }
                            TextButton({ scope.launch { repo.dao.setDistractionResolved(t.id, if (t.resolved == 1) 0 else 1) } }) {
                                Text(if (t.resolved == 1) "Reopen" else "Done", color = accent, fontSize = 11.sp)
                            }
                            TextButton({ scope.launch { repo.dao.removeDistraction(t.id) } }) { Text("✕", color = Coral, fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
    }
}
