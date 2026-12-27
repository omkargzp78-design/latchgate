package com.omkar.latchgate

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun levelColor(level: Int, accent: Color): Color = when (level) {
    1 -> accent.copy(alpha = 0.28f)
    2 -> accent.copy(alpha = 0.52f)
    3 -> accent.copy(alpha = 0.76f)
    4 -> accent
    else -> CellEmpty
}

@Composable
fun ContributionCalendarCard(
    completions: List<HabitCompletion>,
    habits: List<Habit>,
    today: LocalDate,
    weeks: Int = 16
) {
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current
    val view = LocalView.current
    val habitsById = remember(habits) { habits.associateBy { it.id } }
    val groupedByDate = remember(completions) {
        completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { it to c } }
            .groupBy({ it.first }, { it.second.habitId })
    }
    val countsByDate = remember(groupedByDate) {
        groupedByDate.mapValues { (_, ids) -> ids.distinct().size }
    }
    val grid = remember(countsByDate, habits, today, weeks) {
        buildContributionGrid(
            countsByDate = countsByDate,
            scheduledCountFor = { date -> habits.count { scheduledOn(it.daysMask, date) } },
            today = today,
            weeks = weeks
        )
    }
    var selected by remember { mutableStateOf<ContributionDay?>(null) }
    val scroll = rememberScrollState()
    LaunchedEffect(grid.size) {
        scroll.scrollTo(scroll.maxValue)
    }
    val totalLogged = remember(completions) { completions.size }
    val activeDaysCount = remember(countsByDate) { countsByDate.count { it.value > 0 } }
    val formatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Habit calendar", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (activeDaysCount == 0) "No completed habits logged yet"
                    else "$totalLogged ${if (totalLogged == 1) "completion" else "completions"} · $activeDaysCount active ${if (activeDaysCount == 1) "day" else "days"}",
                    color = Muted,
                    fontSize = 12.sp
                )
            }
            Badge("${weeks}w", accent)
        }

        ContributionGridView(
            grid = grid,
            accent = accent,
            cellSize = 14.dp,
            gap = 4.dp,
            selectedDate = selected?.date,
            scrollState = scroll,
            onSelect = { day ->
                if (!day.inFuture) {
                    view.pulse(Feedback.Tick)
                    selected = if (selected?.date == day.date) null else day
                }
            }
        )

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tap any day to inspect", color = Muted, fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Less", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.width(2.dp))
                (0..4).forEach { lvl ->
                    Spacer(
                        Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(levelColor(lvl, accent))
                    )
                }
                Spacer(Modifier.width(2.dp))
                Text("More", color = Muted, fontSize = 11.sp)
            }
        }

        AnimatedVisibility(
            visible = selected != null,
            enter = if (reduced) fadeIn() else expandVertically() + fadeIn(),
            exit = if (reduced) fadeOut() else shrinkVertically() + fadeOut()
        ) {
            selected?.let { day ->
                val ids = groupedByDate[day.date].orEmpty().distinct()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardElevated)
                        .border(Hairline, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(day.date.format(formatter), Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(
                            if (day.count == 0) "None" else "${day.count} done",
                            style = Counter,
                            color = if (day.count > 0) accent else Muted,
                            fontSize = 12.sp
                        )
                    }
                    if (ids.isEmpty()) {
                        Text("No logged completions on this date.", color = Muted, fontSize = 12.sp)
                    } else {
                        ids.forEach { id ->
                            val h = habitsById[id]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Spacer(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (h != null) habitColor(h.colorIndex) else accent)
                                )
                                Text(h?.title ?: "Archived habit", color = SecondaryText, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        Text(
            "Records come from real completions and non-grouped rewards. Unlogged past days stay blank.",
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun ContributionGridView(
    grid: List<ContributionWeek>,
    accent: Color,
    cellSize: Dp,
    gap: Dp,
    selectedDate: LocalDate?,
    scrollState: androidx.compose.foundation.ScrollState,
    onSelect: (ContributionDay) -> Unit
) {
    Row(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(top = 22.dp, end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            dayInitials.forEachIndexed { i, ch ->
                Box(Modifier.height(cellSize), contentAlignment = Alignment.Center) {
                    Text(
                        if (i == 0 || i == 2 || i == 4) ch else "",
                        color = Muted,
                        fontSize = 9.sp,
                        lineHeight = 10.sp
                    )
                }
            }
        }
        Row(
            Modifier.weight(1f).horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            grid.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    Box(Modifier.height(18.dp), contentAlignment = Alignment.CenterStart) {
                        week.monthLabel?.let {
                            Text(it, color = Muted, fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1)
                        }
                    }
                    week.days.forEach { day ->
                        val isSelected = selectedDate == day.date
                        val desc = "${day.date}: ${day.count} completions"
                        Box(
                            Modifier
                                .size(cellSize)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (day.inFuture) Color.Transparent
                                    else levelColor(day.level, accent)
                                )
                                .then(
                                    if (isSelected) Modifier.border(1.5.dp, Primary, RoundedCornerShape(3.dp))
                                    else Modifier
                                )
                                .semantics { contentDescription = desc }
                                .clickable(enabled = !day.inFuture) { onSelect(day) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailSheet(
    habit: Habit,
    completions: List<HabitCompletion>,
    today: LocalDate,
    onEdit: () -> Unit,
    onClose: () -> Unit
) {
    val color = habitColor(habit.colorIndex)
    val dates = remember(completions, habit.id) {
        completions.filter { it.habitId == habit.id }
            .mapNotNull { parseDateKey(it.dateKey) }
            .toSet()
    }
    val streak = remember(dates, habit.daysMask, today) {
        computeHabitStreak(dates, habit.daysMask, today)
    }
    val counts = remember(dates) { dates.associateWith { 1 } }
    val grid = remember(counts, habit.daysMask, today) {
        buildContributionGrid(
            countsByDate = counts,
            scheduledCountFor = { if (scheduledOn(habit.daysMask, it)) 1 else 0 },
            today = today,
            weeks = 12
        )
    }
    val scroll = rememberScrollState()
    var picked by remember { mutableStateOf<ContributionDay?>(null) }
    val view = LocalView.current
    LaunchedEffect(grid.size) { scroll.scrollTo(scroll.maxValue) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HabitIconBadge(habitIcon(habit.iconKey), color, habit.isCompletedToday, size = 46.dp)
                Column(Modifier.weight(1f)) {
                    Text(habit.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${sources[habit.category.ordinal]} · ${formatDays(habit.daysMask)}",
                        color = Muted,
                        fontSize = 13.sp
                    )
                }
                TextButton(onEdit) { Text("Edit", color = color) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Current", "${streak.current}d", color, Modifier.weight(1f))
                StatTile("Best", "${streak.best}d", Primary, Modifier.weight(1f))
                StatTile("Total", "${streak.total}", SecondaryText, Modifier.weight(1f))
                StatTile("30d rate", "${streak.recentRatePercent}%", if (streak.recentRatePercent >= 80) color else Primary, Modifier.weight(1f))
            }

            Panel(color = CardElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Last 12 weeks", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(
                        picked?.let { "${it.date.format(DateTimeFormatter.ofPattern("MMM d"))} · ${if (it.count > 0) "Done" else "No log"}" }
                            ?: if (habit.ruleGroupId != null) "Daily group" else "+${habit.rewardMinutes}m pass",
                        color = if (picked?.count ?: 0 > 0) color else Muted,
                        fontSize = 12.sp
                    )
                }
                ContributionGridView(
                    grid = grid,
                    accent = color,
                    cellSize = 18.dp,
                    gap = 4.dp,
                    selectedDate = picked?.date,
                    scrollState = scroll,
                    onSelect = {
                        if (!it.inFuture) {
                            view.pulse(Feedback.Tick)
                            picked = if (picked?.date == it.date) null else it
                        }
                    }
                )
            }

            HorizontalDivider(color = Muted.copy(alpha = 0.15f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClose) { Text("Done", color = Primary) }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardElevated)
            .border(Hairline, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = Counter, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = valueColor)
        Text(label, color = Muted, fontSize = 11.sp)
    }
}
