package com.omkar.latchgate

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class QuietHours(
    val enabled: Boolean = true,
    val startMinute: Int = 22 * 60, // 22:00
    val endMinute: Int = 7 * 60     // 07:00
) {
    fun inQuietHours(minuteOfDay: Int): Boolean {
        if (!enabled || startMinute == endMinute) return false
        val m = minuteOfDay.coerceIn(0, 1439)
        return if (startMinute > endMinute) {
            m >= startMinute || m < endMinute
        } else {
            m in startMinute until endMinute
        }
    }

    fun serialize(): String = listOf(if (enabled) 1 else 0, startMinute.coerceIn(0, 1439), endMinute.coerceIn(0, 1439)).joinToString(",")

    companion object {
        fun parse(raw: String): QuietHours {
            if (raw.isBlank()) return QuietHours()
            val p = raw.split(',')
            if (p.size < 3) return QuietHours()
            return QuietHours(
                enabled = p[0] == "1",
                startMinute = p[1].toIntOrNull()?.coerceIn(0, 1439) ?: (22 * 60),
                endMinute = p[2].toIntOrNull()?.coerceIn(0, 1439) ?: (7 * 60)
            )
        }
    }
}

/**
 * Computes the next battery-efficient WorkManager trigger timestamp for a habit reminder.
 * - Returns null if disabled or no weekdays are selected.
 * - Respects active snoozes (unless inside quiet hours or already completed today).
 * - Automatically suppresses today's fire if skipped or the habit is already completed today.
 * - Skips fire times that fall inside quiet hours.
 */
fun nextReminderTriggerMillis(
    minuteOfDay: Int,
    daysMask: Int,
    enabled: Boolean,
    skippedDateKey: String,
    snoozedUntilMillis: Long,
    isCompletedToday: Boolean,
    quietHours: QuietHours,
    nowMillis: Long,
    zone: ZoneId
): Long? {
    val mask = daysMask and ALL_DAYS_MASK
    if (!enabled || mask == 0) return null
    val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zone)
    val today = nowZdt.toLocalDate()
    val todayKey = today.toString()

    if (snoozedUntilMillis > nowMillis && !isCompletedToday && skippedDateKey != todayKey) {
        val snoozeZdt = Instant.ofEpochMilli(snoozedUntilMillis).atZone(zone)
        if (!quietHours.inQuietHours(snoozeZdt.hour * 60 + snoozeZdt.minute)) {
            return snoozedUntilMillis
        }
    }

    val safeMinute = minuteOfDay.coerceIn(0, 1439)
    if (quietHours.inQuietHours(safeMinute)) return null

    val targetTime = LocalTime.of(safeMinute / 60, safeMinute % 60)
    for (offset in 0..7) {
        val date = today.plusDays(offset.toLong())
        if (!scheduledOn(mask, date)) continue
        if (offset == 0 && (isCompletedToday || skippedDateKey == todayKey)) continue
        val candidate = ZonedDateTime.of(date, targetTime, zone).toInstant().toEpochMilli()
        if (candidate > nowMillis) return candidate
    }
    return null
}

fun snoozeTargetMillis(nowMillis: Long, minutes: Int): Long =
    nowMillis + minutes.coerceIn(1, 240).toLong() * 60_000L

fun formatMinuteClock(minuteOfDay: Int): String {
    val m = minuteOfDay.coerceIn(0, 1439)
    return "%02d:%02d".format(m / 60, m % 60)
}
