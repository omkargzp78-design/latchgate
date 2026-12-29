package com.omkar.latchgate

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

enum class BudgetStatus { NO_LIMIT, OK, APPROACHING, EXCEEDED }

data class BudgetEvaluation(
    val dailyLimitMinutes: Int,
    val dailyUsedMinutes: Int,
    val dailyRemainingMinutes: Int,
    val weeklyLimitMinutes: Int,
    val weeklyUsedMinutes: Int,
    val weeklyRemainingMinutes: Int,
    val status: BudgetStatus,
    val adherencePercent: Int?
)

fun isWeekendDay(date: LocalDate): Boolean =
    date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

fun evaluateAppBudget(
    dailyWeekdayMin: Int,
    dailyWeekendMin: Int,
    weeklyMin: Int,
    usedTodayMin: Int,
    usedWeekMin: Int,
    today: LocalDate
): BudgetEvaluation {
    val activeDaily = if (isWeekendDay(today)) dailyWeekendMin else dailyWeekdayMin
    val safeToday = usedTodayMin.coerceAtLeast(0)
    val safeWeek = usedWeekMin.coerceAtLeast(0)
    val dailyRem = if (activeDaily > 0) (activeDaily - safeToday).coerceAtLeast(0) else 0
    val weeklyRem = if (weeklyMin > 0) (weeklyMin - safeWeek).coerceAtLeast(0) else 0

    val status = when {
        activeDaily <= 0 && weeklyMin <= 0 -> BudgetStatus.NO_LIMIT
        (activeDaily > 0 && safeToday >= activeDaily) || (weeklyMin > 0 && safeWeek >= weeklyMin) -> BudgetStatus.EXCEEDED
        (activeDaily > 0 && safeToday >= (activeDaily * 0.8f)) || (weeklyMin > 0 && safeWeek >= (weeklyMin * 0.8f)) -> BudgetStatus.APPROACHING
        else -> BudgetStatus.OK
    }
    val adherence = when {
        activeDaily > 0 -> {
            if (safeToday <= activeDaily) 100
            else (100 - (((safeToday - activeDaily) * 100) / activeDaily.coerceAtLeast(1))).coerceIn(0, 100)
        }
        weeklyMin > 0 -> {
            if (safeWeek <= weeklyMin) 100
            else (100 - (((safeWeek - weeklyMin) * 100) / weeklyMin.coerceAtLeast(1))).coerceIn(0, 100)
        }
        else -> null
    }
    return BudgetEvaluation(activeDaily, safeToday, dailyRem, weeklyMin, safeWeek, weeklyRem, status, adherence)
}

/**
 * Suggests an achievable daily budget (85% of recent daily average, rounded to 5m, minimum 10m).
 * Returns null if fewer than 3 days or under 15m/day average so suggestions never fabricate baselines.
 */
fun suggestDailyBudgetMinutes(recentDailyMinutes: List<Int>): Int? {
    val valid = recentDailyMinutes.filter { it > 0 }
    if (valid.size < 3) return null
    val avg = valid.sum().toDouble() / valid.size.toDouble()
    if (avg < 15.0) return null
    val raw = (avg * 0.85 / 5.0).roundToInt() * 5
    return raw.coerceIn(10, 240)
}
