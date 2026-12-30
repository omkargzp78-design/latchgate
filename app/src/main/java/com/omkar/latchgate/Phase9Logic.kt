package com.omkar.latchgate

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class MorningBriefingData(
    val yesterdayHabitsDone: Int,
    val yesterdayFocusMinutes: Int,
    val todayHabitsTotal: Int,
    val todayHabitsRemaining: Int,
    val headline: String
)

fun buildMorningBriefing(
    yesterdayHabitsDone: Int,
    yesterdayFocusMinutes: Int,
    todayHabitsTotal: Int,
    todayHabitsDone: Int
): MorningBriefingData {
    val rem = (todayHabitsTotal - todayHabitsDone).coerceAtLeast(0)
    val headline = when {
        yesterdayHabitsDone > 0 && yesterdayFocusMinutes > 0 ->
            "Yesterday: $yesterdayHabitsDone habits & ${yesterdayFocusMinutes}m focus."
        yesterdayFocusMinutes > 0 -> "Yesterday: ${yesterdayFocusMinutes}m of deep focus."
        yesterdayHabitsDone > 0 -> "Yesterday: $yesterdayHabitsDone ${if (yesterdayHabitsDone == 1) "habit" else "habits"} completed."
        todayHabitsTotal > 0 -> "$rem ${if (rem == 1) "habit" else "habits"} lined up for today."
        else -> "Start with one small habit or a 25m focus session."
    }
    return MorningBriefingData(yesterdayHabitsDone, yesterdayFocusMinutes, todayHabitsTotal, rem, headline)
}

enum class TimelineKind { FOCUS, HABIT, GATE_BAILED, GATE_OPENED, SHORT_FORM }

data class TimelineItem(
    val timestamp: Long,
    val kind: TimelineKind,
    val title: String,
    val detail: String
)

fun buildDayTimeline(
    focusItems: List<Triple<Long, String, Int>>, // endedAt, label, minutes
    habitItems: List<Pair<Long, String>>,        // completedAt, title
    impulseItems: List<Triple<Long, EventType, String?>> // timestamp, type, label
): List<TimelineItem> {
    val items = mutableListOf<TimelineItem>()
    focusItems.forEach { (ts, lbl, mins) ->
        items.add(TimelineItem(ts, TimelineKind.FOCUS, lbl, "${mins}m focus"))
    }
    habitItems.forEach { (ts, title) ->
        items.add(TimelineItem(ts, TimelineKind.HABIT, title, "Completed"))
    }
    impulseItems.forEach { (ts, type, lbl) ->
        val name = lbl ?: "App"
        when (type) {
            EventType.SOCIAL_BAILED -> items.add(TimelineItem(ts, TimelineKind.GATE_BAILED, "Closed $name", "Chose to bail out"))
            EventType.SOCIAL_OPENED -> items.add(TimelineItem(ts, TimelineKind.GATE_OPENED, "Opened $name", "Intentional session"))
            EventType.SHORT_FORM_BLOCKED -> items.add(TimelineItem(ts, TimelineKind.SHORT_FORM, "Exited short-form", name))
            EventType.ADULT_SITE_BLOCKED -> items.add(TimelineItem(ts, TimelineKind.SHORT_FORM, "Closed restricted site", "Child Protection"))
            else -> Unit
        }
    }
    return items.sortedByDescending { it.timestamp }
}

/**
 * Builds a 7-day × 24-hour matrix (`[dayOffset 0..6][hour 0..23]`) from real impulse timestamps.
 */
fun buildAppLaunchHeatmap(
    timestamps: List<Pair<Long, EventType>>,
    today: LocalDate,
    zone: ZoneId
): Array<IntArray> {
    val grid = Array(7) { IntArray(24) }
    val start = today.minusDays(6)
    timestamps.forEach { (ts, type) ->
        if (type != EventType.SOCIAL_INTERCEPTED && type != EventType.SOCIAL_OPENED && type != EventType.SHORT_FORM_BLOCKED) return@forEach
        val z = Instant.ofEpochMilli(ts).atZone(zone)
        val d = z.toLocalDate()
        if (d.isBefore(start) || d.isAfter(today)) return@forEach
        val idx = (d.toEpochDay() - start.toEpochDay()).toInt().coerceIn(0, 6)
        grid[idx][z.hour]++
    }
    return grid
}

data class HabitChainProgress(
    val total: Int,
    val completed: Int,
    val nextHabitId: Long?,
    val isComplete: Boolean
)

fun evaluateHabitChain(orderedHabitIds: List<Long>, completedTodayIds: Set<Long>): HabitChainProgress {
    val clean = orderedHabitIds.distinct()
    val done = clean.count { it in completedTodayIds }
    val next = clean.firstOrNull { it !in completedTodayIds }
    return HabitChainProgress(clean.size, done, next, clean.isNotEmpty() && done == clean.size)
}

fun parseIdCsv(csv: String): List<Long> =
    csv.split(',').mapNotNull { it.trim().toLongOrNull() }.filter { it > 0L }.distinct()

data class MonthlyWrappedData(
    val monthLabel: String,
    val totalFocusMinutes: Int,
    val completedSessions: Int,
    val habitsCompleted: Int,
    val bestDayLabel: String?,
    val gateBailouts: Int,
    val topDistractingApp: Pair<String, Long>?,
    val highlights: List<String>
)

fun buildMonthlyWrapped(
    today: LocalDate,
    focusByDate: Map<LocalDate, Int>,
    completedFocusSessions: Int,
    habitsCompleted: Int,
    gateBailouts: Int,
    topDistractingApp: Pair<String, Long>?
): MonthlyWrappedData {
    val start = today.minusDays(29)
    val inMonth = focusByDate.filterKeys { !it.isBefore(start) && !it.isAfter(today) }
    val totalMins = inMonth.values.sum()
    val bestEntry = inMonth.filterValues { it > 0 }.maxByOrNull { it.value }
    val bestLabel = bestEntry?.key?.let {
        "${it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}, ${it.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${it.dayOfMonth}"
    }
    val monthLabel = "${start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${start.dayOfMonth} – ${today.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${today.dayOfMonth}"
    val notes = mutableListOf<String>()
    if (totalMins >= 60) notes.add("You invested ${totalMins / 60}h ${totalMins % 60}m in deep focus.")
    else if (totalMins > 0) notes.add("You logged ${totalMins}m of deep focus over the last 30 days.")
    if (habitsCompleted > 0) notes.add("You completed $habitsCompleted habit ${if (habitsCompleted == 1) "check-in" else "check-ins"}.")
    if (gateBailouts > 0) notes.add("You paused and closed distracting apps $gateBailouts ${if (gateBailouts == 1) "time" else "times"}.")
    return MonthlyWrappedData(monthLabel, totalMins, completedFocusSessions, habitsCompleted, bestLabel, gateBailouts, topDistractingApp, notes)
}

fun greetingForHour(hour: Int, userName: String): String {
    val prefix = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Quiet night"
    }
    val trimmed = userName.trim().take(28)
    return if (trimmed.isNotEmpty()) "$prefix, $trimmed" else prefix
}

fun formatMinutesCompact(mins: Int): String = when {
    mins >= 60 -> "${mins / 60}h ${mins % 60}m"
    else -> "${mins}m"
}

fun generateBehavioralSuggestions(
    hasActiveSpace: Boolean,
    openJournalThoughts: Int,
    focusMinutesToday: Int,
    habitsPending: Int,
    eveningOpens: Int
): List<SmartInsightSuggestion> {
    val list = mutableListOf<SmartInsightSuggestion>()
    if (!hasActiveSpace) {
        list.add(SmartInsightSuggestion("Try a Focus Space", "Set up Study, Sleep or Personal rules to shield apps automatically.", "FOCUS"))
    }
    if (openJournalThoughts > 0) {
        list.add(SmartInsightSuggestion("Review your Distraction Journal", "$openJournalThoughts captured ${if (openJournalThoughts == 1) "thought" else "thoughts"} waiting for review.", "BALANCE"))
    }
    if (eveningOpens >= 4) {
        list.add(SmartInsightSuggestion("High evening app openings", "Consider activating Sleep Mode or Bedtime wind-down 30m earlier.", "DISTRACTION"))
    }
    if (focusMinutesToday == 0 && habitsPending > 0) {
        list.add(SmartInsightSuggestion("Kick off with a quick win", "Complete one habit or a 15m focus block to build momentum.", "FOCUS"))
    }
    return list
}
