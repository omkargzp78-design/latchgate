import com.omkar.latchgate.*;
import java.time.*;
import java.util.*;

class Beta6Test {
    static void check(boolean yes, String msg) {
        if (!yes) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        // 1. Adaptive Friction thresholds & cooldown decay
        var defaults = new AdaptiveThresholds();
        check(AdaptiveFrictionKt.resolveFriction(1, defaults) == FrictionAction.WAIT_3S, "Attempt 1 -> 3s bump");
        check(AdaptiveFrictionKt.resolveFriction(2, defaults) == FrictionAction.WAIT_3S, "Attempt 2 -> 3s bump");
        check(AdaptiveFrictionKt.resolveFriction(3, defaults) == FrictionAction.SENTENCE_1, "Attempt 3 -> 1 sentence");
        check(AdaptiveFrictionKt.resolveFriction(5, defaults) == FrictionAction.SENTENCE_1, "Attempt 5 -> 1 sentence");
        check(AdaptiveFrictionKt.resolveFriction(6, defaults) == FrictionAction.SENTENCE_2, "Attempt 6 -> 2 sentences");
        check(AdaptiveFrictionKt.resolveFriction(10, defaults) == FrictionAction.SENTENCE_2, "Attempt 10 -> 2 sentences");
        check(AdaptiveFrictionKt.resolveFriction(11, defaults) == FrictionAction.REALITY_CHECK, "Attempt 11 -> reality check");
        check(AdaptiveFrictionKt.requiredSentenceCount(FrictionAction.SENTENCE_2) == 2, "2 sentences count");
        check(AdaptiveFrictionKt.requiredSentenceCount(FrictionAction.WAIT_3S) == 0, "0 sentences for wait");

        // Serialization round-trip + invalid fallback
        var customTh = new AdaptiveThresholds(1, 3, 6, 45, 2, true);
        var parsedTh = AdaptiveThresholds.Companion.parse(customTh.serialize());
        check(parsedTh != null && parsedTh.getWaitMax() == 1 && parsedTh.getOneSentenceMax() == 3 && parsedTh.getTwoSentenceMax() == 6 && parsedTh.getCooldownMinutes() == 45, "Threshold round-trip");
        check(AdaptiveThresholds.Companion.parse("bad") == null, "Corrupt threshold ignored");

        // Cooldown decay lowers effective attempt while preserving raw daily opens.
        long t0 = 1_000_000_000L;
        var decayed = AdaptiveFrictionKt.nextAdaptiveAttempt(6, 6, t0, true, t0 + 90 * 60_000L, defaults);
        check(decayed.getDecayedBy() == 2 && decayed.getEffectiveAttempt() == 5, "90m break decays 6 -> 4+1=5: " + decayed);
        check(decayed.getRawDailyOpens() == 7, "Raw daily opens still honest: " + decayed.getRawDailyOpens());

        // Daily reset resets both counters.
        var reset = AdaptiveFrictionKt.nextAdaptiveAttempt(11, 14, t0, false, t0 + 60_000L, defaults);
        check(reset.getEffectiveAttempt() == 1 && reset.getRawDailyOpens() == 1, "New day resets counters");

        // 2. Personalized Reality Check (honest missing-stat handling & tones)
        var noUsage = new RealityStats("Instagram", 18, null, 20, 4, 15);
        var gentle = RealityCheckKt.renderRealityCheck(RealityTone.GENTLE, "", noUsage);
        check(gentle.contains("18 times") && !gentle.contains("0 minutes") && gentle.contains("15m left"), "Gentle omits missing minutes & shows focus: " + gentle);
        var withUsage = new RealityStats("Instagram", 1, 52, 10, 0, null);
        var direct = RealityCheckKt.renderRealityCheck(RealityTone.DIRECT, "", withUsage);
        check(direct.contains("1 time") && direct.contains("52 minutes"), "Direct singular time + minutes: " + direct);
        var customMsg = RealityCheckKt.renderRealityCheck(RealityTone.CUSTOM, "{app}: {opens} visits ({minutes})", withUsage);
        check(customMsg.equals("Instagram: 1 visits (52 minutes)"), "Custom template: " + customMsg);
        var twoSentence = RealityCheckKt.renderGateSentence(1, "Instagram", 0, 0, 0, "", true);
        check(twoSentence.contains("I will put my phone down when this session ends."), "2-sentence escalation text");

        // 3. App Categories & bulk override preservation
        var customCat = new AppCategory("CUSTOM:1", "Reading", CategoryKind.PRODUCTIVE, 0, true);
        var catRoundTrip = CategoriesKt.parseCustomCategories(CategoriesKt.serializeCustomCategories(List.of(customCat)));
        check(catRoundTrip.size() == 1 && catRoundTrip.get(0).getName().equals("Reading") && catRoundTrip.get(0).getKind() == CategoryKind.PRODUCTIVE, "Custom category round-trip");
        check(CategoriesKt.effectiveCategoryId("com.google.android.youtube", "NONE", false).equals("ENTERTAINMENT"), "Default YouTube -> Entertainment");
        check(CategoriesKt.effectiveCategoryId("com.google.android.youtube", "EDUCATION", false).equals("EDUCATION"), "Explicit category wins");
        check(CategoriesKt.effectiveCategoryId("com.instagram.android", "NONE", true).equals("SOCIAL"), "Social tracked -> Social");

        var rules = List.of(
            new RuleSnapshot("a", "SOCIAL", false),
            new RuleSnapshot("b", "SOCIAL", true),
            new RuleSnapshot("c", "GAMES", false)
        );
        var kept = CategoriesKt.resolveBulkCategoryUpdate("SOCIAL", rules, false);
        check(kept.getTargetPackages().equals(List.of("a")) && kept.getKeptOverrides() == 1, "Bulk rule keeps individual overrides");
        var force = CategoriesKt.resolveBulkCategoryUpdate("SOCIAL", rules, true);
        check(force.getTargetPackages().size() == 2 && force.getKeptOverrides() == 0, "Bulk force updates all");

        // 4. Advanced Insights math
        var split = InsightsStatsKt.computeCategorySplit(
            Map.of("prod", 3000L, "dist", 6000L, "neut", 1000L),
            pkg -> pkg.equals("prod") ? CategoryKind.PRODUCTIVE : pkg.equals("dist") ? CategoryKind.DISTRACTING : CategoryKind.NEUTRAL
        );
        check(split.getProductivePercent() == 30 && split.getDistractingPercent() == 60 && split.getNeutralPercent() == 10, "Category split percentages");

        var today = LocalDate.of(2026, 12, 28);
        var focusSummary = InsightsStatsKt.summarizeFocus(List.of(
            new FocusRecord(today.toString(), 45, true),
            new FocusRecord(today.minusDays(8).toString(), 30, true),
            new FocusRecord(today.minusDays(20).toString(), 20, false)
        ), today);
        check(focusSummary.getWeekMinutes() == 45 && focusSummary.getPrevWeekMinutes() == 30, "Weekly vs prior focus");
        check(focusSummary.getMonthMinutes() == 95 && focusSummary.getCompletedSessions() == 2 && focusSummary.getBestMinutes() == 45, "Monthly focus totals");
        check(InsightsStatsKt.percentDelta(45, 30) == 50 && InsightsStatsKt.formatDelta(50).equals("+50% vs prior"), "Delta calculation");
        check(InsightsStatsKt.percentDelta(45, 0) == null && InsightsStatsKt.formatDelta(null).equals("No prior baseline"), "No baseline delta");

        // 5. Pomodoro 1-180m upgrade & Beta 5 serialization compatibility
        check(PomodoroKt.pomodoroRewardMinutes(90) == 45, "90m+ ultra reward 45m");
        var ultra = PomodoroKt.startPomodoro(180, 10, 30, 2, "Book draft", t0, true);
        check(ultra.getFocusMinutes() == 180 && ultra.getAutoShield() && ultra.getStartedAtMillis() == t0, "180m + autoShield start");
        var rt = PomodoroState.Companion.parse(ultra.serialize());
        check(rt.getFocusMinutes() == 180 && rt.getAutoShield() && rt.getStartedAtMillis() == t0, "v6 Pomodoro round-trip");
        var legacy = PomodoroState.Companion.parse("FOCUS|25|5|15|4|1|50000|0|0|1000|Legacy");
        check(legacy.getPhase() == FocusPhase.FOCUS && legacy.getStartedAtMillis() == 1000L && !legacy.getAutoShield(), "Beta 5 Pomodoro backward compatibility");

        System.out.println("All Phase 6 adaptive friction, reality check, categories, insights and 180m Pomodoro checks passed.");
    }
}
