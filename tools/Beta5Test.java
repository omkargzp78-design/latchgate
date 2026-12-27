import com.omkar.latchgate.*;
import java.time.*;
import java.util.*;

class Beta5Test {
    static void check(boolean yes, String msg) {
        if (!yes) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        // 1. Weekday scheduling helpers
        var mon = LocalDate.of(2026, 12, 28); // Monday
        var sat = mon.plusDays(5);
        var sun = mon.plusDays(6);
        int mwf = (1 << 0) | (1 << 2) | (1 << 4);
        check(HabitStatsKt.scheduledOn(HabitStatsKt.ALL_DAYS_MASK, mon), "All days includes Mon");
        check(HabitStatsKt.scheduledOn(HabitStatsKt.WEEKDAYS_MASK, mon), "Weekdays includes Mon");
        check(!HabitStatsKt.scheduledOn(HabitStatsKt.WEEKDAYS_MASK, sat), "Weekdays excludes Sat");
        check(HabitStatsKt.scheduledOn(HabitStatsKt.WEEKENDS_MASK, sun), "Weekends includes Sun");
        check(!HabitStatsKt.scheduledOn(0, mon), "Zero mask schedules nothing");
        check(HabitStatsKt.formatDays(HabitStatsKt.ALL_DAYS_MASK).equals("Every day"), "Every day label");
        check(HabitStatsKt.formatDays(HabitStatsKt.WEEKDAYS_MASK).equals("Weekdays"), "Weekdays label");
        check(HabitStatsKt.formatDays(HabitStatsKt.WEEKENDS_MASK).equals("Weekends"), "Weekends label");
        check(HabitStatsKt.formatDays(mwf).equals("Mon Wed Fri"), "Custom days label");
        check(HabitStatsKt.parseDateKey("2026-12-28").equals(mon), "Parse ISO date");
        check(HabitStatsKt.parseDateKey("bad-date") == null, "Reject invalid date");

        // 2. Schedule-aware individual habit streaks
        // Mon/Wed/Fri completed on Wed & Fri; today is Mon (not done yet) -> streak stays alive at 2.
        var set1 = Set.of(mon.minusDays(5), mon.minusDays(3));
        var s1 = HabitStatsKt.computeHabitStreak(set1, mwf, mon);
        check(s1.getCurrent() == 2, "MWF streak should survive weekend: " + s1.getCurrent());
        check(s1.getBest() == 2, "Best MWF streak");
        check(s1.getTotal() == 2, "Total MWF completions");

        // Completing today (Mon) extends streak to 3.
        var set2 = Set.of(mon.minusDays(5), mon.minusDays(3), mon);
        var s2 = HabitStatsKt.computeHabitStreak(set2, mwf, mon);
        check(s2.getCurrent() == 3, "MWF streak extends to 3");
        check(s2.getRecentRatePercent() == 100, "100% rate when all scheduled days hit: " + s2.getRecentRatePercent());

        // Missing Friday breaks streak by Monday.
        var set3 = Set.of(mon.minusDays(5));
        var s3 = HabitStatsKt.computeHabitStreak(set3, mwf, mon);
        check(s3.getCurrent() == 0, "Missing scheduled Friday breaks streak");
        check(s3.getBest() == 1, "Best streak remains 1");

        // Zero daysMask never loops and returns zeros safely.
        var sZero = HabitStatsKt.computeHabitStreak(Set.of(mon), 0, mon);
        check(sZero.getCurrent() == 0 && sZero.getBest() == 0, "Zero mask safety");

        // Future dates ignored.
        var sFuture = HabitStatsKt.computeHabitStreak(Set.of(mon.plusDays(3)), HabitStatsKt.ALL_DAYS_MASK, mon);
        check(sFuture.getTotal() == 0 && sFuture.getCurrent() == 0, "Ignore future dates");

        // Global streak continuity.
        check(HabitStatsKt.computeGlobalStreak(Set.of(mon.minusDays(1), mon.minusDays(2)), mon) == 2, "Global streak alive before completing today");
        check(HabitStatsKt.computeGlobalStreak(Set.of(mon.minusDays(2)), mon) == 0, "Global streak resets after missed day");

        // 3. Contribution calendar grid & intensity levels
        check(HabitStatsKt.intensityLevel(0, 4, 4) == 0, "Level 0");
        check(HabitStatsKt.intensityLevel(1, 4, 4) == 1, "Level 1");
        check(HabitStatsKt.intensityLevel(2, 4, 4) == 2, "Level 2");
        check(HabitStatsKt.intensityLevel(3, 4, 4) == 3, "Level 3");
        check(HabitStatsKt.intensityLevel(4, 4, 4) == 4, "Level 4");
        check(HabitStatsKt.intensityLevel(1, 1, 1) == 4, "1/1 scheduled habit is full intensity");

        var counts = Map.of(mon, 2, mon.minusDays(7), 1);
        var grid = HabitStatsKt.buildContributionGrid(counts, d -> 2, mon, 16);
        check(grid.size() == 16, "16 weeks generated");
        var lastWeek = grid.get(15);
        check(lastWeek.getDays().size() == 7, "7 days per week");
        check(lastWeek.getDays().get(0).getDate().equals(mon), "Row 0 is Monday");
        check(lastWeek.getDays().get(0).getLevel() == 4, "2/2 today is level 4");
        check(lastWeek.getDays().get(1).getInFuture(), "Tomorrow is marked future");
        check(lastWeek.getDays().get(1).getCount() == 0, "Future count is 0");
        check(grid.get(14).getDays().get(0).getLevel() == 2, "1/2 last Monday is level 2");

        // 4. Pomodoro state machine & serialization
        check(PomodoroKt.pomodoroRewardMinutes(15) == 10, "15m reward");
        check(PomodoroKt.pomodoroRewardMinutes(25) == 15, "25m reward");
        check(PomodoroKt.pomodoroRewardMinutes(50) == 30, "50m reward");

        long t0 = 1_000_000_000L;
        var p = PomodoroKt.startPomodoro(25, 5, 15, 2, "Write|spec", t0);
        check(p.getPhase() == FocusPhase.FOCUS && p.isActive(), "Starts in FOCUS");
        check(p.getCurrentCycle() == 1 && p.getTotalCycles() == 2, "Cycle 1 of 2");
        var roundTrip = PomodoroState.Companion.parse(p.serialize());
        check(roundTrip.getPhase() == FocusPhase.FOCUS && roundTrip.getFocusMinutes() == 25, "Serialization phase & duration");
        check(roundTrip.getLabel().equals("Write spec"), "Pipe sanitized in label");
        check(PomodoroState.Companion.parse("corrupt").getPhase() == FocusPhase.IDLE, "Corrupt payload defaults IDLE");

        // Pause & resume preserves remaining time.
        var paused = PomodoroKt.pausePomodoro(p, t0 + 10 * 60_000L);
        check(paused.isPaused() && paused.remainingMillis(t0 + 15 * 60_000L) == 15 * 60_000L, "Pause freezes time");
        var resumed = PomodoroKt.resumePomodoro(paused, t0 + 20 * 60_000L);
        check(!resumed.isPaused() && resumed.getPhaseEndMillis() == t0 + 35 * 60_000L, "Resume shifts deadline");

        // Completing cycle 1 awards pass once and transitions to SHORT_BREAK.
        var tr1 = PomodoroKt.reconcilePomodoro(p, t0 + 25 * 60_000L + 5000L);
        check(tr1.getPhaseFinished() == FocusPhase.FOCUS, "Cycle 1 focus ended");
        check(tr1.getAwardMinutes() == 15 && ("pomodoro/" + t0 + "/1").equals(tr1.getAwardReason()), "Idempotent cycle 1 reward");
        check(tr1.getState().getPhase() == FocusPhase.SHORT_BREAK && tr1.getState().getCompletedFocusCycles() == 1, "Short break started");

        // Long overdue background gap pauses at start of break rather than fabricating skipped cycles.
        var overdue = PomodoroKt.reconcilePomodoro(p, t0 + 25 * 60_000L + 120_000L);
        check(overdue.getState().isPaused() && overdue.getState().getPhase() == FocusPhase.SHORT_BREAK, "Overdue gap pauses next break");
        check(overdue.getState().getCompletedFocusCycles() == 1, "Does not fabricate cycle 2");

        // Skipping focus never awards a pass.
        var skipped = PomodoroKt.skipPomodoroPhase(p, t0 + 60_000L);
        check(skipped.getAwardReason() == null && skipped.getAwardMinutes() == 0, "Skip focus gives no pass");
        check(skipped.getState().getPhase() == FocusPhase.SHORT_BREAK, "Skip focus advances to break");

        // Final cycle moves to LONG_BREAK then COMPLETE.
        var c2 = new PomodoroState(FocusPhase.FOCUS, 25, 5, 15, 2, 2, t0 + 1000L, 0L, 1, t0, "Write spec");
        var tr2 = PomodoroKt.reconcilePomodoro(c2, t0 + 2000L);
        check(tr2.getState().getPhase() == FocusPhase.LONG_BREAK && tr2.getState().getCompletedFocusCycles() == 2, "Final cycle triggers long break");
        var lb = new PomodoroState(FocusPhase.LONG_BREAK, 25, 5, 15, 2, 2, t0 + 3000L, 0L, 2, t0, "Write spec");
        var tr3 = PomodoroKt.reconcilePomodoro(lb, t0 + 4000L);
        check(tr3.getState().getPhase() == FocusPhase.COMPLETE && !tr3.getState().isActive(), "Long break completes session");

        System.out.println("All Beta 5 habit stats, calendar grid, weekday schedule and Pomodoro checks passed.");
    }
}
