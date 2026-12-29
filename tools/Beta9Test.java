import com.omkar.latchgate.*;
import java.time.*;
import java.util.*;

class Beta9Test {
    static void check(boolean yes, String msg) {
        if (!yes) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        // 1. Focus Spaces (Flagship!)
        var starters = FocusSpaceLogicKt.starterFocusSpaces();
        check(starters.size() == 4, "4 starter spaces");
        var study = starters.get(0);
        var sleep = starters.get(1);
        check(study.getName().equals("Study Mode") && study.getFocusMinutes() == 50, "Study 50m");
        check(FocusSpaceLogicKt.shieldedCount(study.getAppPolicies()) == 2, "Study shields IG+YT, keeps WhatsApp free");

        var rawPolicies = FocusSpaceLogicKt.serializeAppPolicies(Map.of(
            "com.instagram.android", SpaceAppMode.SHIELDED,
            "com.google.android.youtube", SpaceAppMode.EDUCATIONAL,
            "com.whatsapp", SpaceAppMode.FREE
        ));
        var parsed = FocusSpaceLogicKt.parseAppPolicies(rawPolicies);
        check(parsed.get("com.instagram.android") == SpaceAppMode.SHIELDED, "IG shielded round-trip");
        check(parsed.get("com.google.android.youtube") == SpaceAppMode.EDUCATIONAL, "YT edu round-trip");
        check(parsed.get("com.whatsapp") == SpaceAppMode.FREE, "WA free round-trip");

        // Study 4-8 PM schedule
        check(FocusSpaceLogicKt.isSpaceScheduledAt(study, LocalDateTime.of(2026, 12, 29, 17, 0)), "Study active at 5 PM");
        check(!FocusSpaceLogicKt.isSpaceScheduledAt(study, LocalDateTime.of(2026, 12, 29, 21, 0)), "Study off at 9 PM");
        // Sleep 11 PM-7 AM overnight
        check(FocusSpaceLogicKt.isSpaceScheduledAt(sleep, LocalDateTime.of(2026, 12, 29, 23, 30)), "Sleep active at 11:30 PM");
        check(FocusSpaceLogicKt.isSpaceScheduledAt(sleep, LocalDateTime.of(2026, 12, 30, 6, 15)), "Sleep active at 6:15 AM tail");
        check(!FocusSpaceLogicKt.isSpaceScheduledAt(sleep, LocalDateTime.of(2026, 12, 30, 12, 0)), "Sleep off at noon");

        // Manual override beats schedule
        var studyId = new SpaceScheduleInput(1L, "Study", "book", 0, 50, true, true, 16 * 60, 20 * 60, 127, "");
        var sleepId = new SpaceScheduleInput(2L, "Sleep", "moon", 2, 0, true, true, 23 * 60, 7 * 60, 127, "");
        var activeManual = FocusSpaceLogicKt.resolveActiveSpace(List.of(studyId, sleepId), 2L, LocalDateTime.of(2026, 12, 29, 17, 0));
        check(activeManual != null && activeManual.getId() == 2L, "Manual override wins over schedule");
        var activeSched = FocusSpaceLogicKt.resolveActiveSpace(List.of(studyId, sleepId), 0L, LocalDateTime.of(2026, 12, 29, 17, 0));
        check(activeSched != null && activeSched.getId() == 1L, "Schedule wins when no override");

        // Tier mapping
        check(FocusSpaceLogicKt.effectiveTierForSpace(SpaceAppMode.SHIELDED, true) == Tier.SENTENCE_ONLY, "Shielded + gate -> SENTENCE_ONLY");
        check(FocusSpaceLogicKt.effectiveTierForSpace(SpaceAppMode.SHIELDED, false) == Tier.SPEED_BUMP_3S, "Shielded without gate -> 3s bump");
        check(FocusSpaceLogicKt.effectiveTierForSpace(SpaceAppMode.EDUCATIONAL, true) == Tier.SPEED_BUMP_3S, "Educational -> 3s bump");
        check(FocusSpaceLogicKt.effectiveTierForSpace(SpaceAppMode.LIMIT_30, true) == Tier.ADAPTIVE, "Limit -> ADAPTIVE");
        check(FocusSpaceLogicKt.effectiveTierForSpace(SpaceAppMode.FREE, true) == Tier.FREE, "Free -> FREE");

        // 2. Morning Briefing, Timeline, Heatmap, Habit Chains, Monthly Wrapped
        var briefing = Phase9LogicKt.buildMorningBriefing(3, 50, 5, 2);
        check(briefing.getTodayHabitsRemaining() == 3 && briefing.getHeadline().contains("50m"), "Morning briefing");

        var timeline = Phase9LogicKt.buildDayTimeline(
            List.of(new kotlin.Triple<>(2000L, "Math", 50)),
            List.of(new kotlin.Pair<>(1000L, "Workout")),
            List.of(new kotlin.Triple<>(3000L, EventType.SOCIAL_BAILED, "Instagram"))
        );
        check(timeline.size() == 3 && timeline.get(0).getKind() == TimelineKind.GATE_BAILED, "Timeline sorted desc");

        var zone = ZoneId.of("UTC");
        var today = LocalDate.of(2026, 12, 29);
        long evTs = ZonedDateTime.of(2026, 12, 29, 21, 15, 0, 0, zone).toInstant().toEpochMilli();
        int[][] heat = Phase9LogicKt.buildAppLaunchHeatmap(List.of(new kotlin.Pair<>(evTs, EventType.SOCIAL_INTERCEPTED)), today, zone);
        check(heat[6][21] == 1, "Heatmap grid[6][21] = 1");

        var chain = Phase9LogicKt.evaluateHabitChain(List.of(1L, 2L, 3L), Set.of(1L, 2L));
        check(chain.getCompleted() == 2 && chain.getNextHabitId() == 3L && !chain.isComplete(), "Habit chain next step");
        check(Phase9LogicKt.parseIdCsv("1, 2,2, bad, 3").equals(List.of(1L, 2L, 3L)), "ID CSV parse dedup");

        var wrapped = Phase9LogicKt.buildMonthlyWrapped(today, Map.of(today, 120, today.minusDays(5), 60), 4, 20, 9, null);
        check(wrapped.getTotalFocusMinutes() == 180 && wrapped.getBestDayLabel() != null && !wrapped.getHighlights().isEmpty(), "Monthly wrapped");

        check(Phase9LogicKt.greetingForHour(8, "Omkar").equals("Good morning, Omkar"), "Greeting with name");
        check(Phase9LogicKt.greetingForHour(20, "").equals("Good evening"), "Greeting without name");
        check(Phase9LogicKt.formatMinutesCompact(155).equals("2h 35m"), "Compact minutes format");
        check(!Phase9LogicKt.generateBehavioralSuggestions(false, 2, 0, 3, 5).isEmpty(), "Behavioral suggestions non-empty");

        // 3. Backup format v3 round-trip
        byte[] blob = BackupCrypto.INSTANCE.encrypt("{\"formatVersion\":3}", "secret99".toCharArray());
        var dec = BackupCrypto.INSTANCE.decrypt(blob, "secret99".toCharArray());
        check(dec.getError() == null && dec.getFormatVersion() == 3, "Backup v3 round-trip");

        System.out.println("All Phase 9 Focus Spaces, Briefing, Timeline, Heatmap, Chains, Wrapped and Backup v3 checks passed.");
    }
}
