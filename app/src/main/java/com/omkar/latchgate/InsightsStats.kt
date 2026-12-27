package com.omkar.latchgate

import java.time.LocalDate

data class CategorySplit(
    val productiveMs: Long,
    val neutralMs: Long,
    val distractingMs: Long
) {
    val totalMs: Long get() = productiveMs + neutralMs + distractingMs
    val productivePercent: Int get() = if (totalMs <= 0L) 0 else ((productiveMs * 100L) / totalMs).toInt()
    val distractingPercent: Int get() = if (totalMs <= 0L) 0 else ((distractingMs * 100L) / totalMs).toInt()
    val neutralPercent: Int get() = if (totalMs <= 0L) 0 else (100 - productivePercent - distractingPercent).coerceAtLeast(0)
}

fun computeCategorySplit(
    millisByPackage: Map<String, Long>,
    kindForPackage: (String) -> CategoryKind
): CategorySplit {
    var prod = 0L
    var neutral = 0L
    var dist = 0L
    millisByPackage.forEach { (pkg, ms) ->
        if (ms <= 0L) return@forEach
        when (kindForPackage(pkg)) {
            CategoryKind.PRODUCTIVE -> prod += ms
            CategoryKind.NEUTRAL -> neutral += ms
            CategoryKind.DISTRACTING -> dist += ms
        }
    }
    return CategorySplit(productiveMs = prod, neutralMs = neutral, distractingMs = dist)
}

data class FocusRecord(
    val dateKey: String,
    val completedMinutes: Int,
    val completed: Boolean
)

data class FocusDayStat(
    val date: LocalDate,
    val minutes: Int,
    val sessions: Int
)

data class FocusSummary(
    val weekMinutes: Int,
    val prevWeekMinutes: Int,
    val monthMinutes: Int,
    val totalSessions: Int,
    val completedSessions: Int,
    val bestMinutes: Int,
    val daily7: List<FocusDayStat>,
    val daily30: List<FocusDayStat>
)

fun summarizeFocus(records: List<FocusRecord>, today: LocalDate): FocusSummary {
    val byDate = HashMap<LocalDate, Pair<Int, Int>>()
    var totalSessions = 0
    var completedSessions = 0
    var best = 0
    records.forEach { r ->
        val date = parseDateKey(r.dateKey) ?: return@forEach
        if (date.isAfter(today)) return@forEach
        totalSessions++
        if (r.completed) completedSessions++
        val mins = r.completedMinutes.coerceAtLeast(0)
        if (r.completed && mins > best) best = mins
        val prev = byDate[date] ?: (0 to 0)
        byDate[date] = (prev.first + mins) to (prev.second + if (r.completed) 1 else 0)
    }

    val daily30 = (29 downTo 0).map { offset ->
        val d = today.minusDays(offset.toLong())
        val pair = byDate[d] ?: (0 to 0)
        FocusDayStat(d, pair.first, pair.second)
    }
    val daily7 = daily30.takeLast(7)
    val weekStart = today.minusDays(6)
    val prevStart = today.minusDays(13)
    var weekMins = 0
    var prevMins = 0
    var monthMins = 0
    val monthStart = today.minusDays(29)
    byDate.forEach { (d, pair) ->
        if (!d.isBefore(monthStart) && !d.isAfter(today)) monthMins += pair.first
        if (!d.isBefore(weekStart) && !d.isAfter(today)) weekMins += pair.first
        else if (!d.isBefore(prevStart) && d.isBefore(weekStart)) prevMins += pair.first
    }
    return FocusSummary(
        weekMinutes = weekMins,
        prevWeekMinutes = prevMins,
        monthMinutes = monthMins,
        totalSessions = totalSessions,
        completedSessions = completedSessions,
        bestMinutes = best,
        daily7 = daily7,
        daily30 = daily30
    )
}

fun percentDelta(current: Long, previous: Long): Int? {
    if (previous <= 0L) return null
    return (((current - previous) * 100.0) / previous.toDouble()).toInt()
}

fun formatDelta(delta: Int?): String = when {
    delta == null -> "No prior baseline"
    delta > 0 -> "+$delta% vs prior"
    delta < 0 -> "$delta% vs prior"
    else -> "Even vs prior"
}

data class HabitConsistencyInput(
    val daysMask: Int,
    val completedDates: Set<LocalDate>
)

fun computeOverallConsistencyPercent(
    habits: List<HabitConsistencyInput>,
    today: LocalDate,
    days: Int = 7
): Int {
    if (habits.isEmpty() || days <= 0) return 0
    val start = today.minusDays((days - 1).toLong())
    var scheduled = 0
    var done = 0
    habits.forEach { h ->
        val earliest = h.completedDates.minOrNull() ?: return@forEach
        val effectiveStart = maxOf(start, earliest)
        var d = effectiveStart
        while (!d.isAfter(today)) {
            if (scheduledOn(h.daysMask, d)) {
                scheduled++
                if (d in h.completedDates) done++
            }
            d = d.plusDays(1)
        }
    }
    if (scheduled <= 0) return 0
    return ((done * 100) / scheduled).coerceIn(0, 100)
}
