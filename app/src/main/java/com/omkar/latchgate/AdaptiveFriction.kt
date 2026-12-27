package com.omkar.latchgate

enum class FrictionAction(val label: String) {
    WAIT_3S("3s speed bump"),
    SENTENCE_1("1 sentence"),
    SENTENCE_2("2 sentences"),
    REALITY_CHECK("Reality check")
}

data class AdaptiveThresholds(
    val waitMax: Int = 2,
    val oneSentenceMax: Int = 5,
    val twoSentenceMax: Int = 10,
    val cooldownMinutes: Int = 60,
    val cooldownStep: Int = 2,
    val cooldownEnabled: Boolean = true
) {
    fun normalized(): AdaptiveThresholds {
        val w = waitMax.coerceIn(0, 20)
        val s1 = maxOf(w, oneSentenceMax.coerceIn(w, 40))
        val s2 = maxOf(s1, twoSentenceMax.coerceIn(s1, 60))
        return copy(
            waitMax = w,
            oneSentenceMax = s1,
            twoSentenceMax = s2,
            cooldownMinutes = cooldownMinutes.coerceIn(15, 240),
            cooldownStep = cooldownStep.coerceIn(1, 5)
        )
    }

    fun serialize(): String {
        val n = normalized()
        return listOf(n.waitMax, n.oneSentenceMax, n.twoSentenceMax, n.cooldownMinutes, n.cooldownStep, if (n.cooldownEnabled) 1 else 0)
            .joinToString(",")
    }

    companion object {
        fun parse(raw: String): AdaptiveThresholds? {
            if (raw.isBlank()) return null
            val parts = raw.split(',')
            if (parts.size < 3) return null
            return try {
                AdaptiveThresholds(
                    waitMax = parts[0].toInt(),
                    oneSentenceMax = parts[1].toInt(),
                    twoSentenceMax = parts[2].toInt(),
                    cooldownMinutes = parts.getOrNull(3)?.toIntOrNull() ?: 60,
                    cooldownStep = parts.getOrNull(4)?.toIntOrNull() ?: 2,
                    cooldownEnabled = (parts.getOrNull(5) ?: "1") == "1"
                ).normalized()
            } catch (_: Exception) {
                null
            }
        }

        fun globalOrDefault(raw: String): AdaptiveThresholds = parse(raw) ?: AdaptiveThresholds()
    }
}

data class AttemptResult(
    val effectiveAttempt: Int,
    val rawDailyOpens: Int,
    val decayedBy: Int
)

/**
 * Computes both:
 * - effectiveAttempt: decayed smoothly after an intentional break (cooldownMinutes)
 * - rawDailyOpens: accurate daily total for honest Reality Check stats (never decayed)
 */
fun nextAdaptiveAttempt(
    previousEffective: Int,
    previousRawOpens: Int,
    lastVisitMillis: Long,
    sameDay: Boolean,
    nowMillis: Long,
    thresholds: AdaptiveThresholds
): AttemptResult {
    if (!sameDay || previousRawOpens <= 0) {
        return AttemptResult(effectiveAttempt = 1, rawDailyOpens = 1, decayedBy = 0)
    }
    val n = thresholds.normalized()
    var decayed = 0
    if (n.cooldownEnabled && lastVisitMillis > 0L && nowMillis > lastVisitMillis) {
        val elapsedMinutes = (nowMillis - lastVisitMillis) / 60_000L
        if (elapsedMinutes >= n.cooldownMinutes) {
            val intervals = (elapsedMinutes / n.cooldownMinutes).toInt().coerceAtLeast(1)
            decayed = minOf(previousEffective.coerceAtLeast(0), intervals * n.cooldownStep)
        }
    }
    val effective = (previousEffective - decayed).coerceAtLeast(0) + 1
    return AttemptResult(
        effectiveAttempt = effective,
        rawDailyOpens = previousRawOpens + 1,
        decayedBy = decayed
    )
}

fun resolveFriction(attempt: Int, thresholds: AdaptiveThresholds = AdaptiveThresholds()): FrictionAction {
    val n = thresholds.normalized()
    val a = attempt.coerceAtLeast(1)
    return when {
        a <= n.waitMax -> FrictionAction.WAIT_3S
        a <= n.oneSentenceMax -> FrictionAction.SENTENCE_1
        a <= n.twoSentenceMax -> FrictionAction.SENTENCE_2
        else -> FrictionAction.REALITY_CHECK
    }
}

fun requiredSentenceCount(action: FrictionAction): Int = when (action) {
    FrictionAction.SENTENCE_2 -> 2
    FrictionAction.SENTENCE_1, FrictionAction.REALITY_CHECK -> 1
    FrictionAction.WAIT_3S -> 0
}
