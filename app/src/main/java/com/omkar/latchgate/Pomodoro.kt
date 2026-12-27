package com.omkar.latchgate

enum class FocusPhase { IDLE, FOCUS, SHORT_BREAK, LONG_BREAK, COMPLETE }

data class PomodoroPreset(
    val label: String,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val totalCycles: Int
)

val pomodoroPresets = listOf(
    PomodoroPreset("25/5 Classic", 25, 5, 15, 4),
    PomodoroPreset("50/10 Deep", 50, 10, 20, 2),
    PomodoroPreset("90/20 Ultra", 90, 20, 30, 2),
    PomodoroPreset("15/3 Sprint", 15, 3, 10, 4)
)

fun pomodoroRewardMinutes(focusMinutes: Int): Int = when {
    focusMinutes >= 90 -> 45
    focusMinutes >= 45 -> 30
    focusMinutes >= 25 -> 15
    else -> 10
}

data class PomodoroState(
    val phase: FocusPhase = FocusPhase.IDLE,
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val totalCycles: Int = 4,
    val currentCycle: Int = 1,
    val phaseEndMillis: Long = 0L,
    val pausedRemainingMillis: Long = 0L,
    val completedFocusCycles: Int = 0,
    val sessionId: Long = 0L,
    val label: String = "Deep Focus",
    val startedAtMillis: Long = 0L,
    val autoShield: Boolean = false
) {
    // Preserve source/binary compatibility with Beta 5's 11-arg constructor used in Beta5Test.java.
    constructor(
        phase: FocusPhase,
        focusMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        totalCycles: Int,
        currentCycle: Int,
        phaseEndMillis: Long,
        pausedRemainingMillis: Long,
        completedFocusCycles: Int,
        sessionId: Long,
        label: String
    ) : this(
        phase, focusMinutes, shortBreakMinutes, longBreakMinutes, totalCycles,
        currentCycle, phaseEndMillis, pausedRemainingMillis, completedFocusCycles,
        sessionId, label, sessionId, false
    )

    val isActive: Boolean get() = phase == FocusPhase.FOCUS || phase == FocusPhase.SHORT_BREAK || phase == FocusPhase.LONG_BREAK
    val isPaused: Boolean get() = isActive && pausedRemainingMillis > 0L

    fun phaseDurationMinutes(): Int = when (phase) {
        FocusPhase.FOCUS -> focusMinutes
        FocusPhase.SHORT_BREAK -> shortBreakMinutes
        FocusPhase.LONG_BREAK -> longBreakMinutes
        else -> 0
    }

    fun totalPhaseMillis(): Long = phaseDurationMinutes() * 60_000L

    fun remainingMillis(now: Long): Long = when {
        !isActive -> 0L
        isPaused -> pausedRemainingMillis
        else -> (phaseEndMillis - now).coerceAtLeast(0L)
    }

    fun progress(now: Long): Float {
        val total = totalPhaseMillis()
        if (total <= 0L) return 0f
        return (1f - remainingMillis(now).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun rewardReason(): String = "pomodoro/$sessionId/$currentCycle"

    fun serialize(): String {
        val cleanLabel = label.replace('|', ' ').replace('\n', ' ').trim().take(48).ifBlank { "Deep Focus" }
        return listOf(
            phase.name, focusMinutes, shortBreakMinutes, longBreakMinutes, totalCycles,
            currentCycle, phaseEndMillis, pausedRemainingMillis, completedFocusCycles, sessionId,
            cleanLabel, startedAtMillis, if (autoShield) 1 else 0
        ).joinToString("|")
    }

    companion object {
        fun parse(raw: String): PomodoroState {
            if (raw.isBlank()) return PomodoroState()
            val p = raw.split('|')
            if (p.size < 10) return PomodoroState()
            return try {
                val sid = p[9].toLong().coerceAtLeast(0L)
                PomodoroState(
                    phase = FocusPhase.valueOf(p[0]),
                    focusMinutes = p[1].toInt().coerceIn(1, 180),
                    shortBreakMinutes = p[2].toInt().coerceIn(1, 60),
                    longBreakMinutes = p[3].toInt().coerceIn(1, 90),
                    totalCycles = p[4].toInt().coerceIn(1, 12),
                    currentCycle = p[5].toInt().coerceIn(1, 12),
                    phaseEndMillis = p[6].toLong().coerceAtLeast(0L),
                    pausedRemainingMillis = p[7].toLong().coerceAtLeast(0L),
                    completedFocusCycles = p[8].toInt().coerceAtLeast(0),
                    sessionId = sid,
                    label = p.getOrNull(10)?.take(48).orEmpty().ifBlank { "Deep Focus" },
                    startedAtMillis = p.getOrNull(11)?.toLongOrNull()?.coerceAtLeast(0L) ?: sid,
                    autoShield = (p.getOrNull(12) ?: "0") == "1"
                )
            } catch (_: Exception) {
                PomodoroState()
            }
        }
    }
}

data class PomodoroTransition(
    val state: PomodoroState,
    val awardReason: String? = null,
    val awardMinutes: Int = 0,
    val phaseFinished: FocusPhase? = null,
    val focusLengthCompleted: Int = 0,
    val finishedCycleNumber: Int = 0,
    val finishedPhaseStartMillis: Long = 0L
)

@JvmOverloads
fun startPomodoro(
    focusMinutes: Int,
    shortBreakMinutes: Int,
    longBreakMinutes: Int,
    totalCycles: Int,
    label: String,
    now: Long,
    autoShield: Boolean = false
): PomodoroState {
    val fm = focusMinutes.coerceIn(1, 180)
    return PomodoroState(
        phase = FocusPhase.FOCUS,
        focusMinutes = fm,
        shortBreakMinutes = shortBreakMinutes.coerceIn(1, 60),
        longBreakMinutes = longBreakMinutes.coerceIn(1, 90),
        totalCycles = totalCycles.coerceIn(1, 12),
        currentCycle = 1,
        phaseEndMillis = now + fm * 60_000L,
        pausedRemainingMillis = 0L,
        completedFocusCycles = 0,
        sessionId = now,
        label = label.trim().take(48).ifBlank { "Deep Focus" },
        startedAtMillis = now,
        autoShield = autoShield
    )
}

fun pausePomodoro(state: PomodoroState, now: Long): PomodoroState {
    if (!state.isActive || state.isPaused) return state
    val left = (state.phaseEndMillis - now).coerceAtLeast(1000L)
    return state.copy(phaseEndMillis = 0L, pausedRemainingMillis = left)
}

fun resumePomodoro(state: PomodoroState, now: Long): PomodoroState {
    if (!state.isPaused) return state
    return state.copy(phaseEndMillis = now + state.pausedRemainingMillis, pausedRemainingMillis = 0L)
}

fun skipPomodoroPhase(state: PomodoroState, now: Long): PomodoroTransition {
    if (!state.isActive) return PomodoroTransition(state)
    return when (state.phase) {
        FocusPhase.FOCUS -> {
            // Skipping focus never awards a pass.
            if (state.currentCycle >= state.totalCycles) {
                PomodoroTransition(
                    state.copy(phase = FocusPhase.COMPLETE, phaseEndMillis = 0L, pausedRemainingMillis = 0L),
                    phaseFinished = FocusPhase.FOCUS
                )
            } else {
                val end = now + state.shortBreakMinutes * 60_000L
                PomodoroTransition(
                    state.copy(phase = FocusPhase.SHORT_BREAK, phaseEndMillis = end, pausedRemainingMillis = 0L),
                    phaseFinished = FocusPhase.FOCUS
                )
            }
        }
        FocusPhase.SHORT_BREAK -> {
            val end = now + state.focusMinutes * 60_000L
            PomodoroTransition(
                state.copy(
                    phase = FocusPhase.FOCUS,
                    currentCycle = (state.currentCycle + 1).coerceAtMost(state.totalCycles),
                    phaseEndMillis = end,
                    pausedRemainingMillis = 0L,
                    startedAtMillis = now
                ),
                phaseFinished = FocusPhase.SHORT_BREAK
            )
        }
        FocusPhase.LONG_BREAK -> {
            PomodoroTransition(
                state.copy(phase = FocusPhase.COMPLETE, phaseEndMillis = 0L, pausedRemainingMillis = 0L),
                phaseFinished = FocusPhase.LONG_BREAK
            )
        }
        else -> PomodoroTransition(state)
    }
}

/**
 * Reconciles an elapsed Pomodoro phase honestly:
 * - Awards at most the single elapsed focus cycle using its idempotent reason key.
 * - Does not fabricate uncompleted subsequent focus cycles after long background gaps.
 */
fun reconcilePomodoro(state: PomodoroState, now: Long): PomodoroTransition {
    if (!state.isActive || state.isPaused || state.phaseEndMillis == 0L || now < state.phaseEndMillis) {
        return PomodoroTransition(state)
    }
    val overdue = now - state.phaseEndMillis
    return when (state.phase) {
        FocusPhase.FOCUS -> {
            val reason = state.rewardReason()
            val reward = pomodoroRewardMinutes(state.focusMinutes)
            val completed = state.completedFocusCycles + 1
            val isLast = state.currentCycle >= state.totalCycles
            val nextPhase = if (isLast) FocusPhase.LONG_BREAK else FocusPhase.SHORT_BREAK
            val breakMinutes = if (isLast) state.longBreakMinutes else state.shortBreakMinutes
            val nextState = if (overdue > 60_000L) {
                state.copy(
                    phase = nextPhase,
                    phaseEndMillis = 0L,
                    pausedRemainingMillis = breakMinutes * 60_000L,
                    completedFocusCycles = completed
                )
            } else {
                state.copy(
                    phase = nextPhase,
                    phaseEndMillis = now + breakMinutes * 60_000L,
                    pausedRemainingMillis = 0L,
                    completedFocusCycles = completed
                )
            }
            PomodoroTransition(
                state = nextState,
                awardReason = reason,
                awardMinutes = reward,
                phaseFinished = FocusPhase.FOCUS,
                focusLengthCompleted = state.focusMinutes,
                finishedCycleNumber = state.currentCycle,
                finishedPhaseStartMillis = if (state.startedAtMillis > 0L) state.startedAtMillis else state.sessionId
            )
        }
        FocusPhase.SHORT_BREAK -> {
            val nextCycle = (state.currentCycle + 1).coerceAtMost(state.totalCycles)
            val nextState = if (overdue > 60_000L) {
                state.copy(
                    phase = FocusPhase.FOCUS,
                    currentCycle = nextCycle,
                    phaseEndMillis = 0L,
                    pausedRemainingMillis = state.focusMinutes * 60_000L,
                    startedAtMillis = 0L
                )
            } else {
                state.copy(
                    phase = FocusPhase.FOCUS,
                    currentCycle = nextCycle,
                    phaseEndMillis = now + state.focusMinutes * 60_000L,
                    pausedRemainingMillis = 0L,
                    startedAtMillis = now
                )
            }
            PomodoroTransition(state = nextState, phaseFinished = FocusPhase.SHORT_BREAK)
        }
        FocusPhase.LONG_BREAK -> PomodoroTransition(
            state = state.copy(phase = FocusPhase.COMPLETE, phaseEndMillis = 0L, pausedRemainingMillis = 0L),
            phaseFinished = FocusPhase.LONG_BREAK
        )
        else -> PomodoroTransition(state)
    }
}
