package com.omkar.latchgate

import java.time.LocalDateTime

enum class SpaceAppMode(val label: String) {
    FREE("Free"),
    EDUCATIONAL("Educational use"),
    LIMIT_30("30 min limit"),
    SHIELDED("Shielded")
}

data class SpaceScheduleInput(
    val id: Long,
    val name: String,
    val iconKey: String,
    val colorIndex: Int,
    val focusMinutes: Int,
    val sentenceGateEnabled: Boolean,
    val scheduleEnabled: Boolean,
    val startMinute: Int,
    val endMinute: Int,
    val daysMask: Int,
    val appPolicies: String
)

fun parseAppPolicies(raw: String): Map<String, SpaceAppMode> {
    if (raw.isBlank()) return emptyMap()
    val out = LinkedHashMap<String, SpaceAppMode>()
    raw.split(';').forEach { entry ->
        val parts = entry.split('=', limit = 2)
        if (parts.size == 2 && parts[0].isNotBlank()) {
            val mode = runCatching { SpaceAppMode.valueOf(parts[1].trim()) }.getOrNull()
            if (mode != null) out[parts[0].trim()] = mode
        }
    }
    return out
}

fun serializeAppPolicies(policies: Map<String, SpaceAppMode>): String =
    policies.entries.sortedBy { it.key }.joinToString(";") { "${it.key.replace(';', '_')}=${it.value.name}" }

fun isSpaceScheduledAt(space: SpaceScheduleInput, dt: LocalDateTime): Boolean {
    if (!space.scheduleEnabled || space.startMinute == space.endMinute) return false
    val minute = dt.hour * 60 + dt.minute
    val overnight = space.startMinute > space.endMinute
    if (overnight) {
        if (minute >= space.startMinute) {
            return (space.daysMask and (1 shl (dt.dayOfWeek.value - 1))) != 0
        }
        if (minute < space.endMinute) {
            val origin = dt.minusDays(1)
            return (space.daysMask and (1 shl (origin.dayOfWeek.value - 1))) != 0
        }
        return false
    } else {
        if (minute !in space.startMinute until space.endMinute) return false
        return (space.daysMask and (1 shl (dt.dayOfWeek.value - 1))) != 0
    }
}

/**
 * Resolves the currently active Focus Space:
 * 1. Explicit manual override ID (if it still exists) wins immediately.
 * 2. Otherwise the first enabled scheduled space matching [nowDt].
 * 3. Otherwise null (regular per-app rules apply).
 */
fun resolveActiveSpace(
    spaces: List<SpaceScheduleInput>,
    manualOverrideId: Long,
    nowDt: LocalDateTime
): SpaceScheduleInput? {
    if (manualOverrideId > 0L) {
        spaces.find { it.id == manualOverrideId }?.let { return it }
    }
    return spaces.firstOrNull { isSpaceScheduledAt(it, nowDt) }
}

/**
 * Converts a Focus Space app mode to a LatchGate friction tier.
 * Never returns a hard lockout — Master Pause and emergency exclusions always win.
 */
fun effectiveTierForSpace(mode: SpaceAppMode, sentenceGateEnabled: Boolean): Tier = when (mode) {
    SpaceAppMode.FREE -> Tier.FREE
    SpaceAppMode.EDUCATIONAL -> Tier.SPEED_BUMP_3S
    SpaceAppMode.LIMIT_30 -> Tier.ADAPTIVE
    SpaceAppMode.SHIELDED -> if (sentenceGateEnabled) Tier.SENTENCE_ONLY else Tier.SPEED_BUMP_3S
}

fun shieldedCount(rawPolicies: String): Int =
    parseAppPolicies(rawPolicies).values.count { it != SpaceAppMode.FREE }

fun starterFocusSpaces(): List<SpaceScheduleInput> = listOf(
    SpaceScheduleInput(
        id = 0L,
        name = "Study Mode",
        iconKey = "book",
        colorIndex = 0,
        focusMinutes = 50,
        sentenceGateEnabled = true,
        scheduleEnabled = true,
        startMinute = 16 * 60, // 4 PM
        endMinute = 20 * 60,   // 8 PM
        daysMask = ALL_DAYS_MASK,
        appPolicies = serializeAppPolicies(
            mapOf(
                "com.instagram.android" to SpaceAppMode.SHIELDED,
                "com.google.android.youtube" to SpaceAppMode.EDUCATIONAL,
                "com.whatsapp" to SpaceAppMode.FREE
            )
        )
    ),
    SpaceScheduleInput(
        id = 0L,
        name = "Sleep Mode",
        iconKey = "moon",
        colorIndex = 2,
        focusMinutes = 0,
        sentenceGateEnabled = true,
        scheduleEnabled = true,
        startMinute = 23 * 60, // 11 PM
        endMinute = 7 * 60,    // 7 AM
        daysMask = ALL_DAYS_MASK,
        appPolicies = serializeAppPolicies(
            mapOf(
                "com.instagram.android" to SpaceAppMode.SHIELDED,
                "com.google.android.youtube" to SpaceAppMode.SHIELDED,
                "com.whatsapp" to SpaceAppMode.FREE
            )
        )
    ),
    SpaceScheduleInput(
        id = 0L,
        name = "Personal",
        iconKey = "heart",
        colorIndex = 1,
        focusMinutes = 25,
        sentenceGateEnabled = false,
        scheduleEnabled = false,
        startMinute = 18 * 60,
        endMinute = 22 * 60,
        daysMask = ALL_DAYS_MASK,
        appPolicies = serializeAppPolicies(
            mapOf(
                "com.instagram.android" to SpaceAppMode.LIMIT_30,
                "com.google.android.youtube" to SpaceAppMode.FREE,
                "com.whatsapp" to SpaceAppMode.FREE
            )
        )
    ),
    SpaceScheduleInput(
        id = 0L,
        name = "School",
        iconKey = "timer",
        colorIndex = 3,
        focusMinutes = 45,
        sentenceGateEnabled = true,
        scheduleEnabled = true,
        startMinute = 8 * 60,
        endMinute = 15 * 60,
        daysMask = WEEKDAYS_MASK,
        appPolicies = serializeAppPolicies(
            mapOf(
                "com.instagram.android" to SpaceAppMode.SHIELDED,
                "com.google.android.youtube" to SpaceAppMode.EDUCATIONAL,
                "com.whatsapp" to SpaceAppMode.FREE
            )
        )
    )
)
