package com.omkar.latchgate

import java.time.DayOfWeek
import java.time.LocalDateTime

data class BedtimeDayRule(
    val dayIndex: Int, // 0=Mon .. 6=Sun
    val enabled: Boolean = true,
    val startMinute: Int = 22 * 60 + 30,
    val endMinute: Int = 7 * 60
)

data class BedtimeConfig(
    val enabled: Boolean = false,
    val windDownMinutes: Int = 30,
    val dimInterface: Boolean = true,
    val days: List<BedtimeDayRule> = (0..6).map { BedtimeDayRule(it, enabled = true) },
    val restrictedPackages: Set<String> = emptySet()
) {
    fun ruleFor(dayOfWeek: DayOfWeek): BedtimeDayRule =
        days.find { it.dayIndex == dayOfWeek.value - 1 } ?: BedtimeDayRule(dayOfWeek.value - 1)

    fun isActiveAt(dt: LocalDateTime): Boolean {
        if (!enabled) return false
        val minute = dt.hour * 60 + dt.minute
        val todayRule = ruleFor(dt.dayOfWeek)
        if (todayRule.enabled && todayRule.startMinute != todayRule.endMinute) {
            val overnight = todayRule.startMinute > todayRule.endMinute
            if (!overnight && minute in todayRule.startMinute until todayRule.endMinute) return true
            if (overnight && minute >= todayRule.startMinute) return true
        }
        val prevRule = ruleFor(dt.minusDays(1).dayOfWeek)
        if (prevRule.enabled && prevRule.startMinute > prevRule.endMinute && minute < prevRule.endMinute) {
            return true
        }
        return false
    }

    fun isWindDownAt(dt: LocalDateTime): Boolean {
        if (!enabled || windDownMinutes <= 0 || isActiveAt(dt)) return false
        val minute = dt.hour * 60 + dt.minute
        val todayRule = ruleFor(dt.dayOfWeek)
        if (todayRule.enabled) {
            val diff = todayRule.startMinute - minute
            if (diff in 1..windDownMinutes) return true
        }
        val tomorrowRule = ruleFor(dt.plusDays(1).dayOfWeek)
        if (tomorrowRule.enabled) {
            val diffMidnight = (1440 - minute) + tomorrowRule.startMinute
            if (diffMidnight in 1..windDownMinutes) return true
        }
        return false
    }

    fun shouldRestrict(pkg: String, dt: LocalDateTime): Boolean =
        isActiveAt(dt) && pkg in restrictedPackages

    // Pure-Kotlin pipe/semicolon encoding so JVM regression tests run without Android org.json.
    fun serialize(): String {
        val dayStr = days.joinToString(";") { "${it.dayIndex},${if (it.enabled) 1 else 0},${it.startMinute},${it.endMinute}" }
        val appStr = restrictedPackages.sorted().joinToString(",") { it.replace('|', '_').replace(',', '_') }
        return listOf(
            if (enabled) "1" else "0",
            windDownMinutes.coerceIn(0, 120).toString(),
            if (dimInterface) "1" else "0",
            dayStr,
            appStr
        ).joinToString("|")
    }

    companion object {
        fun parse(raw: String): BedtimeConfig {
            if (raw.isBlank()) return BedtimeConfig()
            val parts = raw.split('|')
            if (parts.size < 4) return BedtimeConfig()
            return runCatching {
                val dayMap = mutableMapOf<Int, BedtimeDayRule>()
                parts[3].split(';').forEach { token ->
                    val f = token.split(',')
                    if (f.size == 4) {
                        val di = f[0].toInt().coerceIn(0, 6)
                        dayMap[di] = BedtimeDayRule(
                            dayIndex = di,
                            enabled = f[1] == "1",
                            startMinute = f[2].toInt().coerceIn(0, 1439),
                            endMinute = f[3].toInt().coerceIn(0, 1439)
                        )
                    }
                }
                val days = (0..6).map { dayMap[it] ?: BedtimeDayRule(it, false) }
                val apps = parts.getOrNull(4).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
                BedtimeConfig(
                    enabled = parts[0] == "1",
                    windDownMinutes = parts[1].toInt().coerceIn(0, 120),
                    dimInterface = parts[2] == "1",
                    days = days,
                    restrictedPackages = apps
                )
            }.getOrDefault(BedtimeConfig())
        }
    }
}
