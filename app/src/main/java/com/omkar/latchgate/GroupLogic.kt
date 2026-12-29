package com.omkar.latchgate

import java.time.LocalDate

data class GroupProgress(
    val doneToday: Int,
    val requiredCount: Int,
    val memberCount: Int,
    val scheduledToday: Boolean,
    val qualified: Boolean
)

/**
 * Evaluates a group's completion progress cleanly:
 * - Supports "Any X of Y" (`requireAll == false`) and "Complete all" (`requireAll == true`).
 * - Honors the group's weekday mask (`daysMask`).
 */
fun evaluateGroupProgress(
    memberIds: List<Long>,
    completedTodayIds: Set<Long>,
    requiredCount: Int,
    requireAll: Boolean,
    daysMask: Int,
    today: LocalDate
): GroupProgress {
    val scheduled = scheduledOn(daysMask, today)
    val total = memberIds.size
    if (total == 0) {
        return GroupProgress(0, if (requireAll) 0 else requiredCount.coerceAtLeast(1), 0, scheduled, false)
    }
    val done = memberIds.count { it in completedTodayIds }
    val target = if (requireAll) total else requiredCount.coerceIn(1, total)
    return GroupProgress(
        doneToday = done,
        requiredCount = target,
        memberCount = total,
        scheduledToday = scheduled,
        qualified = scheduled && done >= target
    )
}

fun groupRuleLabel(requiredCount: Int, requireAll: Boolean, memberCount: Int): String = when {
    memberCount <= 0 -> "No habits assigned yet"
    requireAll -> "Complete all $memberCount"
    else -> "Any ${requiredCount.coerceIn(1, memberCount)} of $memberCount"
}

/**
 * Canonical deduplication key for a reward group on a calendar day.
 * Also checks the legacy Beta 1-6 `"group/$dayMillis"` key when `groupId == 1L`
 * so users upgrading mid-day never receive duplicate rewards.
 */
fun groupRewardKey(groupId: Long, dateKey: String): String = "group/$groupId/$dateKey"
fun legacyGroupRewardKey(dayMillis: Long): String = "group/$dayMillis"

/** Data retention options in days (0 = keep forever). */
val retentionDayOptions = listOf(7, 30, 90, 180, 0)

fun retentionLabel(days: Int): String = if (days <= 0) "Keep forever" else "$days days"

fun retentionCutoffMillis(days: Int, nowMillis: Long): Long? {
    if (days <= 0) return null
    return (nowMillis - days.toLong() * 86_400_000L).coerceAtLeast(0L)
}

fun retentionCutoffDateKey(days: Int, today: LocalDate): String? {
    if (days <= 0) return null
    return today.minusDays(days.toLong()).toString()
}
