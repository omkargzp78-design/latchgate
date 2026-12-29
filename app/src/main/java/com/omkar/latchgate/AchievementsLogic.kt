package com.omkar.latchgate

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val current: Int,
    val target: Int,
    val unlocked: Boolean
)

/**
 * Computes optional, calm, non-punitive milestone achievements strictly from real stored history.
 */
fun evaluateAchievements(
    completedFocusSessions: Int,
    totalFocusMinutes: Int,
    bestHabitStreak: Int,
    weeklyGoalMet: Boolean,
    screenTimeConsistent: Boolean
): List<Achievement> = listOf(
    Achievement(
        id = "first_focus",
        title = "First Quiet Step",
        description = "Complete your first focus session.",
        current = completedFocusSessions.coerceAtMost(1),
        target = 1,
        unlocked = completedFocusSessions >= 1
    ),
    Achievement(
        id = "focus_10h",
        title = "Ten Hours Planted",
        description = "Reach 10 total focus hours.",
        current = (totalFocusMinutes / 60).coerceAtMost(10),
        target = 10,
        unlocked = totalFocusMinutes >= 600
    ),
    Achievement(
        id = "focus_50h",
        title = "Deep Roots",
        description = "Reach 50 total focus hours.",
        current = (totalFocusMinutes / 60).coerceAtMost(50),
        target = 50,
        unlocked = totalFocusMinutes >= 3000
    ),
    Achievement(
        id = "focus_100h",
        title = "Quiet Mastery",
        description = "Reach 100 total focus hours.",
        current = (totalFocusMinutes / 60).coerceAtMost(100),
        target = 100,
        unlocked = totalFocusMinutes >= 6000
    ),
    Achievement(
        id = "habits_7d",
        title = "Steady Week",
        description = "Maintain 7 consistent scheduled days on any habit.",
        current = bestHabitStreak.coerceAtMost(7),
        target = 7,
        unlocked = bestHabitStreak >= 7
    ),
    Achievement(
        id = "first_weekly_goal",
        title = "Goal Fulfilled",
        description = "Complete a weekly study or focus goal.",
        current = if (weeklyGoalMet) 1 else 0,
        target = 1,
        unlocked = weeklyGoalMet
    ),
    Achievement(
        id = "screen_consistency",
        title = "Calmer Rhythm",
        description = "Lower your 7-day average screen time compared with the prior week.",
        current = if (screenTimeConsistent) 1 else 0,
        target = 1,
        unlocked = screenTimeConsistent
    )
)
