package com.omkar.latchgate

enum class RealityTone(val label: String) {
    GENTLE("Gentle"),
    DIRECT("Direct"),
    LIGHTHEARTED("Lighthearted"),
    CUSTOM("Custom")
}

data class RealityStats(
    val appName: String,
    val opensToday: Int,
    val minutesToday: Int?,
    val unlocksToday: Int,
    val shortFormToday: Int,
    val activeFocusMinutesLeft: Int?
)

/**
 * Generates calm, honest, non-humiliating reality checks strictly from real local statistics.
 * Never fabricates screen-time minutes when Usage access is unavailable (minutesToday == null).
 */
fun renderRealityCheck(
    tone: RealityTone,
    customTemplate: String,
    stats: RealityStats
): String {
    val opensWord = if (stats.opensToday == 1) "time" else "times"
    val app = stats.appName.ifBlank { "this app" }
    val minutesClause = when (val m = stats.minutesToday) {
        null -> null
        0 -> null
        1 -> "1 minute"
        else -> "$m minutes"
    }
    val focusClause = stats.activeFocusMinutesLeft?.takeIf { it > 0 }?.let {
        "Would you like to return to your focus session (${it}m left)?"
    }

    if (tone == RealityTone.CUSTOM && customTemplate.isNotBlank()) {
        val safeMinutes = minutesClause ?: "unavailable time"
        val safeFocus = focusClause ?: ""
        return customTemplate
            .replace("{app}", app)
            .replace("{opens}", stats.opensToday.toString())
            .replace("{minutes}", safeMinutes)
            .replace("{unlocks}", stats.unlocksToday.toString())
            .replace("{shorts}", stats.shortFormToday.toString())
            .replace("{focus}", safeFocus)
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    return when (tone) {
        RealityTone.DIRECT -> buildString {
            append("You have opened $app ${stats.opensToday} $opensWord today")
            if (minutesClause != null) append(" and spent $minutesClause here")
            append(".")
            if (focusClause != null) append(" $focusClause")
            else append(" Decide whether this visit is intentional.")
        }
        RealityTone.LIGHTHEARTED -> buildString {
            append("Visit #${stats.opensToday} to $app today")
            if (minutesClause != null) append(" ($minutesClause so far)")
            append(".")
            if (focusClause != null) append(" $focusClause")
            else append(" Quick intentional check, or head back to what you were doing?")
        }
        else -> buildString {
            append("You have opened $app ${stats.opensToday} $opensWord today.")
            if (minutesClause != null) append(" You have already spent $minutesClause here.")
            if (focusClause != null) append(" $focusClause")
            else append(" Take one breath before choosing whether to continue.")
        }
    }
}

fun renderGateSentence(
    toneIndex: Int,
    appName: String,
    unlocks: Int,
    shorts: Int,
    socials: Int,
    customTemplate: String,
    twoSentences: Boolean
): String {
    val live = "I have unlocked my phone $unlocks times today, tried short videos $shorts times, and tapped social apps $socials times, yet I am opening $appName anyway."
    val base = when (toneIndex) {
        1 -> "I am choosing to spend five minutes on $appName. I will stop when my time is up."
        2 -> "Apparently my thumb has plans for $appName again. This time I am choosing for myself."
        3 -> customTemplate.trim().ifBlank { live }
        else -> live
    }
    val extra = if (twoSentences) " I will put my phone down when this session ends." else ""
    return (base + extra).replace(Regex("\\s+"), " ").trim()
}
