package com.omkar.latchgate

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

const val ALL_DAYS_MASK = 127
const val WEEKDAYS_MASK = 31
const val WEEKENDS_MASK = 96

val dayInitials = listOf("M", "T", "W", "T", "F", "S", "S")
val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

fun scheduledOn(daysMask: Int, date: LocalDate): Boolean {
    val mask = daysMask and ALL_DAYS_MASK
    if (mask == 0) return false
    return (mask and (1 shl (date.dayOfWeek.value - 1))) != 0
}

fun formatDays(daysMask: Int): String {
    val mask = daysMask and ALL_DAYS_MASK
    return when (mask) {
        ALL_DAYS_MASK -> "Every day"
        WEEKDAYS_MASK -> "Weekdays"
        WEEKENDS_MASK -> "Weekends"
        0 -> "No days"
        else -> dayNames.filterIndexed { i, _ -> (mask and (1 shl i)) != 0 }.joinToString(" ")
    }
}

fun parseDateKey(key: String): LocalDate? =
    try { LocalDate.parse(key) } catch (_: Exception) { null }

data class HabitStreak(
    val current: Int,
    val best: Int,
    val total: Int,
    val recentDone: Int,
    val recentScheduled: Int
) {
    val recentRatePercent: Int
        get() = if (recentScheduled <= 0) 0 else ((recentDone * 100) / recentScheduled).coerceIn(0, 100)
}

/**
 * Computes schedule-aware per-habit streaks.
 * - Unscheduled days never break an active streak.
 * - Bonus completions on unscheduled days still count toward the streak.
 * - Missing today does not break a streak until tomorrow.
 */
fun computeHabitStreak(completed: Set<LocalDate>, daysMask: Int, today: LocalDate): HabitStreak {
    val mask = daysMask and ALL_DAYS_MASK
    val valid = completed.filter { !it.isAfter(today) }.toSet()
    if (valid.isEmpty() || mask == 0) {
        return HabitStreak(current = 0, best = 0, total = valid.size, recentDone = 0, recentScheduled = 0)
    }

    var current = 0
    var cursor = today
    // Start at today; if today is not yet completed, allow streak to remain live from previous day.
    if (cursor !in valid) cursor = cursor.minusDays(1)
    var scanned = 0
    while (scanned < 4000) {
        if (cursor in valid) {
            current++
        } else if (scheduledOn(mask, cursor)) {
            break
        }
        cursor = cursor.minusDays(1)
        scanned++
    }

    val earliest = valid.minOrNull()!!
    var best = 0
    var run = 0
    var d = earliest
    while (!d.isAfter(today)) {
        if (d in valid) {
            run++
            if (run > best) best = run
        } else if (scheduledOn(mask, d)) {
            run = 0
        }
        d = d.plusDays(1)
    }

    // Measure 30-day completion rate starting no earlier than the habit's first recorded completion
    // so new habits are not penalized for dates before tracking began.
    val windowStart = maxOf(today.minusDays(29), earliest)
    var recentDone = 0
    var recentScheduled = 0
    var r = windowStart
    while (!r.isAfter(today)) {
        val scheduled = scheduledOn(mask, r)
        if (scheduled) recentScheduled++
        if (r in valid && scheduled) recentDone++
        r = r.plusDays(1)
    }

    return HabitStreak(
        current = current,
        best = maxOf(best, current),
        total = valid.size,
        recentDone = recentDone,
        recentScheduled = recentScheduled
    )
}

fun computeGlobalStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
    var cursor = if (today in activeDays) today else today.minusDays(1)
    var streak = 0
    while (cursor in activeDays) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}

data class ContributionDay(
    val date: LocalDate,
    val count: Int,
    val level: Int,
    val inFuture: Boolean,
    val scheduledCount: Int
)

data class ContributionWeek(
    val days: List<ContributionDay>,
    val monthLabel: String?
)

fun intensityLevel(count: Int, scheduledCount: Int, maxCount: Int): Int {
    if (count <= 0) return 0
    if (scheduledCount > 0) {
        val ratio = count.toFloat() / scheduledCount.toFloat()
        return when {
            ratio >= 1f -> 4
            ratio >= 0.66f -> 3
            ratio >= 0.34f -> 2
            else -> 1
        }
    }
    val peak = maxCount.coerceAtLeast(1)
    val ratio = count.toFloat() / peak.toFloat()
    return when {
        ratio >= 0.75f -> 4
        ratio >= 0.5f -> 3
        ratio >= 0.25f -> 2
        else -> 1
    }
}

/**
 * Builds a GitHub-style Mon..Sun contribution grid ending in the week containing [today].
 */
fun buildContributionGrid(
    countsByDate: Map<LocalDate, Int>,
    scheduledCountFor: (LocalDate) -> Int,
    today: LocalDate,
    weeks: Int = 16
): List<ContributionWeek> {
    val safeWeeks = weeks.coerceIn(1, 53)
    val currentMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val startMonday = currentMonday.minusWeeks((safeWeeks - 1).toLong())
    val endDate = currentMonday.plusDays(6)
    val maxCount = countsByDate.filterKeys { !it.isBefore(startMonday) && !it.isAfter(today) }.values.maxOrNull() ?: 0

    var lastMonth = -1
    val result = ArrayList<ContributionWeek>(safeWeeks)
    for (w in 0 until safeWeeks) {
        val monday = startMonday.plusWeeks(w.toLong())
        val days = ArrayList<ContributionDay>(7)
        var label: String? = null
        for (i in 0 until 7) {
            val date = monday.plusDays(i.toLong())
            val inFuture = date.isAfter(today) || date.isAfter(endDate)
            val count = if (inFuture) 0 else (countsByDate[date] ?: 0)
            val scheduled = if (inFuture) 0 else scheduledCountFor(date)
            if (i == 0 || (w == 0 && i == 0) || date.monthValue != lastMonth && date.dayOfMonth <= 7 && !inFuture) {
                if (date.monthValue != lastMonth && !inFuture) {
                    label = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ENGLISH)
                    lastMonth = date.monthValue
                }
            }
            days.add(
                ContributionDay(
                    date = date,
                    count = count,
                    level = if (inFuture) 0 else intensityLevel(count, scheduled, maxCount),
                    inFuture = inFuture,
                    scheduledCount = scheduled
                )
            )
        }
        result.add(ContributionWeek(days = days, monthLabel = label))
    }
    return result
}
