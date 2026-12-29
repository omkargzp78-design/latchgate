package com.omkar.latchgate

import java.time.LocalDate

data class FocusScorePart(
    val key: String,
    val label: String,
    val baseWeight: Int,
    val effectiveWeight: Int,
    val rawPercent: Int
)

data class FocusScoreResult(
    val score: Int,
    val parts: List<FocusScorePart>,
    val explanation: String
)

/**
 * Computes the transparent Daily Focus Score (0..100):
 * - Habits: 30%
 * - Focus goal: 30%
 * - Screen-time goal adherence: 25%
 * - Intentional app-opening decisions: 15%
 * Unavailable components (null) are excluded and remaining weights scale proportionally to 100%.
 * Returns null if no component has real data yet.
 */
fun computeDailyFocusScore(
    habitPercent: Int?,
    focusPercent: Int?,
    screenBudgetPercent: Int?,
    intentionalDecisionPercent: Int?
): FocusScoreResult? {
    val raw = listOf(
        Triple("habits", "Habits", 30) to habitPercent?.coerceIn(0, 100),
        Triple("focus", "Focus goal", 30) to focusPercent?.coerceIn(0, 100),
        Triple("screen", "Screen limits", 25) to screenBudgetPercent?.coerceIn(0, 100),
        Triple("intent", "Intentional opens", 15) to intentionalDecisionPercent?.coerceIn(0, 100)
    )
    val available = raw.filter { it.second != null }
    if (available.isEmpty()) return null
    val totalWeight = available.sumOf { it.first.third }
    if (totalWeight <= 0) return null

    var weightedSum = 0.0
    val parts = available.map { (meta, pct) ->
        val value = pct!!
        val effWeight = ((meta.third * 100.0) / totalWeight).toInt()
        weightedSum += value * (meta.third.toDouble() / totalWeight.toDouble())
        FocusScorePart(meta.first, meta.second, meta.third, effWeight, value)
    }
    val score = weightedSum.toInt().coerceIn(0, 100)
    val explanation = when {
        score >= 85 -> "Strong, steady focus today across your tracked goals."
        score >= 65 -> "Solid progress. A short focus block or habit check-in nudges this higher."
        score >= 40 -> "Balanced start — small intentional steps matter more than perfection."
        else -> "Every fresh pause counts. Start with one small habit or a 10m timer."
    }
    return FocusScoreResult(score, parts, explanation)
}

data class DailyScoreEntry(val date: LocalDate, val score: Int?)

fun buildSevenDayScoreHistory(
    today: LocalDate,
    habitPctFor: (LocalDate) -> Int?,
    focusPctFor: (LocalDate) -> Int?,
    screenPctFor: (LocalDate) -> Int?,
    intentPctFor: (LocalDate) -> Int?
): List<DailyScoreEntry> = (6 downTo 0).map { offset ->
    val d = today.minusDays(offset.toLong())
    val res = computeDailyFocusScore(habitPctFor(d), focusPctFor(d), screenPctFor(d), intentPctFor(d))
    DailyScoreEntry(d, res?.score)
}
