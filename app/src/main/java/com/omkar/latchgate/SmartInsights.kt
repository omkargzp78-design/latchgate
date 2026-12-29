package com.omkar.latchgate

import java.time.LocalDate

data class SmartInsightSuggestion(
    val title: String,
    val detail: String,
    val category: String // "FOCUS", "DISTRACTION", "BALANCE", "POSITIVE"
)

data class SmartInsightsResult(
    val hasEnoughData: Boolean,
    val peakHours: List<Int>,
    val dailyScreenMs: Long?,
    val weeklyAvgScreenMs: Long?,
    val screenTrendPercent: Int?,
    val reopenedApps: List<Pair<String, Int>>,
    val focusDaysThisWeek: Int,
    val focusDaysPrevWeek: Int,
    val focusImproved: Boolean,
    val suggestions: List<SmartInsightSuggestion>
)

/**
 * Deterministic, completely offline insights engine.
 * Never fabricates statistics — returns empty/null fields and hasEnoughData = false
 * whenever underlying data is missing or too sparse.
 */
fun computeSmartInsights(
    today: LocalDate,
    impulseCountsByHour: IntArray,
    screenTimeDaysMs: LongArray?,
    appOpensToday: Map<String, Int>,
    focusMinutesByDate: Map<LocalDate, Int>,
    habitCompletionPct7d: Int?,
    reopenThreshold: Int = 5
): SmartInsightsResult {
    val peakHours = impulseCountsByHour.indices
        .filter { impulseCountsByHour[it] > 0 }
        .sortedByDescending { impulseCountsByHour[it] }
        .take(2)

    val validScreenDays = screenTimeDaysMs?.filter { it > 0L }.orEmpty()
    val dailyMs = screenTimeDaysMs?.lastOrNull()?.takeIf { it > 0L }
    val weeklyAvgMs = if (validScreenDays.size >= 3) validScreenDays.sum() / validScreenDays.size else null
    val trendPct = if (dailyMs != null && weeklyAvgMs != null && weeklyAvgMs > 0L) {
        (((dailyMs - weeklyAvgMs) * 100.0) / weeklyAvgMs.toDouble()).toInt()
    } else null

    val reopened = appOpensToday.entries
        .filter { it.value >= reopenThreshold }
        .sortedByDescending { it.value }
        .take(3)
        .map { it.key to it.value }

    val weekStart = today.minusDays(6)
    val prevStart = today.minusDays(13)
    var daysThis = 0
    var daysPrev = 0
    var minsThis = 0
    var minsPrev = 0
    for (offset in 0..6) {
        val d1 = weekStart.plusDays(offset.toLong())
        val m1 = focusMinutesByDate[d1] ?: 0
        if (m1 > 0) daysThis++
        minsThis += m1

        val d0 = prevStart.plusDays(offset.toLong())
        val m0 = focusMinutesByDate[d0] ?: 0
        if (m0 > 0) daysPrev++
        minsPrev += m0
    }
    val focusImproved = (daysPrev > 0 && daysThis > daysPrev) || (minsPrev > 0 && minsThis >= (minsPrev * 1.15).toInt())

    val suggestions = mutableListOf<SmartInsightSuggestion>()
    if (peakHours.isNotEmpty()) {
        val hr = peakHours.first()
        val label = "${if (hr % 12 == 0) 12 else hr % 12}${if (hr < 12) " AM" else " PM"}"
        suggestions.add(
            SmartInsightSuggestion(
                title = "Peak distraction around $label",
                detail = "Consider scheduling a Study or Bedtime routine covering that hour.",
                category = "DISTRACTION"
            )
        )
    }
    if (trendPct != null && trendPct >= 20) {
        suggestions.add(
            SmartInsightSuggestion(
                title = "Screen time is +$trendPct% above your 7-day average",
                detail = "Try setting a gentle daily budget or starting one short 15m focus block.",
                category = "BALANCE"
            )
        )
    } else if (trendPct != null && trendPct <= -15) {
        suggestions.add(
            SmartInsightSuggestion(
                title = "Screen time is ${-trendPct}% below your 7-day average",
                detail = "Nice pacing today. Keep your routine comfortable and sustainable.",
                category = "POSITIVE"
            )
        )
    }
    if (reopened.isNotEmpty()) {
        val (_, opens) = reopened.first()
        suggestions.add(
            SmartInsightSuggestion(
                title = "One app opened $opens times today",
                detail = "Enabling Adaptive Friction or an intentional opening prompt can add a calm pause.",
                category = "DISTRACTION"
            )
        )
    }
    if (focusImproved) {
        suggestions.add(
            SmartInsightSuggestion(
                title = "Focus consistency is trending up",
                detail = "You focused on $daysThis days this week (vs $daysPrev last week).",
                category = "POSITIVE"
            )
        )
    } else if (minsThis == 0 && (habitCompletionPct7d ?: 0) > 0) {
        suggestions.add(
            SmartInsightSuggestion(
                title = "Ready for your first focus session",
                detail = "Even a 10–15 minute timer starts growing your Focus Garden and earns a pass.",
                category = "FOCUS"
            )
        )
    }

    val enough = peakHours.isNotEmpty() || weeklyAvgMs != null || reopened.isNotEmpty() || minsThis > 0 || minsPrev > 0
    return SmartInsightsResult(
        hasEnoughData = enough,
        peakHours = peakHours,
        dailyScreenMs = dailyMs,
        weeklyAvgScreenMs = weeklyAvgMs,
        screenTrendPercent = trendPct,
        reopenedApps = reopened,
        focusDaysThisWeek = daysThis,
        focusDaysPrevWeek = daysPrev,
        focusImproved = focusImproved,
        suggestions = suggestions
    )
}
