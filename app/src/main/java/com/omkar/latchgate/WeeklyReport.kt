package com.omkar.latchgate

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class ReportHabitCompletion(val habitId: Long, val dateKey: String)
data class ReportFocusItem(val dateKey: String, val completedMinutes: Int, val completed: Boolean, val mode: String, val cyclesCompleted: Int)
data class ReportLedgerItem(val deltaPasses: Int, val durationMinutes: Int, val timestamp: Long)
data class ReportImpulseItem(val type: EventType, val timestamp: Long)

data class WeeklyReportData(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalFocusMinutes: Int,
    val prevFocusMinutes: Int,
    val completedPomodoroCycles: Int,
    val habitsCompleted: Int,
    val prevHabitsCompleted: Int,
    val habitCompletionPercent: Int,
    val screenTimeMs: Long?,
    val prevScreenTimeMs: Long?,
    val topDistractingApps: List<Pair<String, Long>>,
    val mostProductiveDay: LocalDate?,
    val longestFocusMinutes: Int,
    val gateBailouts: Int,
    val passesEarned: Int,
    val passesSpent: Int,
    val minutesEarned: Int,
    val minutesSpent: Int,
    val observations: List<String>
)

fun buildWeeklyReport(
    today: LocalDate,
    zone: ZoneId,
    habits: List<HabitConsistencyInput>,
    completions: List<ReportHabitCompletion>,
    focusItems: List<ReportFocusItem>,
    ledger: List<ReportLedgerItem>,
    impulses: List<ReportImpulseItem>,
    distractingByPkg: Map<String, Long>,
    screenTimeMs: Long?,
    prevScreenTimeMs: Long?
): WeeklyReportData {
    val weekStart = today.minusDays(6)
    val prevStart = today.minusDays(13)

    val parsedCompletions = completions.mapNotNull { c -> parseDateKey(c.dateKey)?.let { it to c.habitId } }
    val habitsThis = parsedCompletions.count { !it.first.isBefore(weekStart) && !it.first.isAfter(today) }
    val habitsPrev = parsedCompletions.count { !it.first.isBefore(prevStart) && it.first.isBefore(weekStart) }
    val habitPct = computeOverallConsistencyPercent(habits, today, 7)

    var focusThis = 0
    var focusPrev = 0
    var pomoCycles = 0
    var longestFocus = 0
    val focusByDay = HashMap<LocalDate, Int>()
    focusItems.forEach { f ->
        val d = parseDateKey(f.dateKey) ?: return@forEach
        if (!d.isBefore(weekStart) && !d.isAfter(today)) {
            focusThis += f.completedMinutes.coerceAtLeast(0)
            // Each completed POMODORO row represents one completed focus cycle.
            if (f.mode == "POMODORO" && f.completed) pomoCycles += 1
            if (f.completed && f.completedMinutes > longestFocus) longestFocus = f.completedMinutes
            focusByDay[d] = (focusByDay[d] ?: 0) + f.completedMinutes.coerceAtLeast(0)
        } else if (!d.isBefore(prevStart) && d.isBefore(weekStart)) {
            focusPrev += f.completedMinutes.coerceAtLeast(0)
        }
    }

    val habitsByDay = parsedCompletions
        .filter { !it.first.isBefore(weekStart) && !it.first.isAfter(today) }
        .groupingBy { it.first }
        .eachCount()

    // Choose most productive day only if real activity exists this week.
    val candidateDays = (0..6).map { weekStart.plusDays(it.toLong()) }
    val bestDay = candidateDays
        .map { d -> d to ((focusByDay[d] ?: 0) + (habitsByDay[d] ?: 0) * 15) }
        .filter { it.second > 0 }
        .maxByOrNull { it.second }
        ?.first

    var passesEarned = 0
    var passesSpent = 0
    var minutesEarned = 0
    var minutesSpent = 0
    ledger.forEach { e ->
        val d = Instant.ofEpochMilli(e.timestamp).atZone(zone).toLocalDate()
        if (!d.isBefore(weekStart) && !d.isAfter(today)) {
            if (e.deltaPasses > 0) {
                passesEarned += e.deltaPasses
                minutesEarned += e.deltaPasses * e.durationMinutes
            } else if (e.deltaPasses < 0) {
                val n = -e.deltaPasses
                passesSpent += n
                minutesSpent += n * e.durationMinutes
            }
        }
    }

    var bailouts = 0
    var eveningSocialThis = 0
    var eveningSocialPrev = 0
    impulses.forEach { imp ->
        val z = Instant.ofEpochMilli(imp.timestamp).atZone(zone)
        val d = z.toLocalDate()
        val isEvening = z.hour >= 18
        if (!d.isBefore(weekStart) && !d.isAfter(today)) {
            if (imp.type == EventType.SOCIAL_BAILED) bailouts++
            if (imp.type == EventType.SOCIAL_OPENED && isEvening) eveningSocialThis++
        } else if (!d.isBefore(prevStart) && d.isBefore(weekStart)) {
            if (imp.type == EventType.SOCIAL_OPENED && isEvening) eveningSocialPrev++
        }
    }

    val topDist = distractingByPkg.entries
        .filter { it.value > 0L }
        .sortedByDescending { it.value }
        .take(3)
        .map { it.key to it.value }

    // Generate ONLY factual observations backed by real measured deltas.
    val notes = mutableListOf<String>()
    if (habitsPrev > 0 && habitsThis != habitsPrev) {
        val diff = habitsThis - habitsPrev
        notes.add(
            if (diff > 0) "You completed $diff more ${if (diff == 1) "habit" else "habits"} than last week."
            else "You completed ${-diff} fewer ${if (-diff == 1) "habit" else "habits"} than last week."
        )
    }
    if (focusPrev > 0 && focusThis != focusPrev) {
        val diff = focusThis - focusPrev
        notes.add(
            if (diff > 0) "Your focus time increased by ${diff}m compared with last week."
            else "Your focus time was ${-diff}m lower than last week."
        )
    }
    if (eveningSocialPrev >= 3 && eveningSocialThis < eveningSocialPrev) {
        val pct = (((eveningSocialPrev - eveningSocialThis) * 100.0) / eveningSocialPrev).toInt()
        if (pct > 0) notes.add("Your evening social app openings decreased by $pct%.")
    }
    if (bailouts >= 3) {
        notes.add("You chose to close distracting apps $bailouts times after pausing at a gate.")
    }
    if (bestDay != null && (focusThis > 0 || habitsThis > 0)) {
        val name = bestDay.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        notes.add("$name was your most productive day this week.")
    }

    return WeeklyReportData(
        startDate = weekStart,
        endDate = today,
        totalFocusMinutes = focusThis,
        prevFocusMinutes = focusPrev,
        completedPomodoroCycles = pomoCycles,
        habitsCompleted = habitsThis,
        prevHabitsCompleted = habitsPrev,
        habitCompletionPercent = habitPct,
        screenTimeMs = screenTimeMs,
        prevScreenTimeMs = prevScreenTimeMs,
        topDistractingApps = topDist,
        mostProductiveDay = bestDay,
        longestFocusMinutes = longestFocus,
        gateBailouts = bailouts,
        passesEarned = passesEarned,
        passesSpent = passesSpent,
        minutesEarned = minutesEarned,
        minutesSpent = minutesSpent,
        observations = notes
    )
}
