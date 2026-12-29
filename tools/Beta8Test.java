import com.omkar.latchgate.*;
import java.time.*;
import java.util.*;

class Beta8Test {
    static void check(boolean yes, String msg) {
        if (!yes) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        var today = LocalDate.of(2026, 12, 29);

        // 1. Smart Insights Engine
        int[] hours = new int[24];
        hours[21] = 8;
        hours[14] = 4;
        long[] screenDays = new long[]{3_600_000L, 3_600_000L, 3_600_000L, 3_600_000L, 3_600_000L, 3_600_000L, 7_200_000L};
        var focusByDay = new HashMap<LocalDate, Integer>();
        focusByDay.put(today, 40);
        focusByDay.put(today.minusDays(1), 25);
        focusByDay.put(today.minusDays(8), 20);
        var insights = SmartInsightsKt.computeSmartInsights(
            today, hours, screenDays, Map.of("com.instagram.android", 7), focusByDay, 80, 5
        );
        check(insights.getHasEnoughData(), "Insights hasEnoughData true");
        check(insights.getPeakHours().equals(List.of(21, 14)), "Peak hours sorted desc");
        check(insights.getScreenTrendPercent() != null && insights.getScreenTrendPercent() > 20, "Trend above 7d avg");
        check(insights.getFocusImproved(), "Focus improved vs prior week");
        check(!insights.getSuggestions().isEmpty(), "Actionable suggestions generated");

        var emptyIns = SmartInsightsKt.computeSmartInsights(
            today, new int[24], null, Map.of(), Map.of(), null, 5
        );
        check(!emptyIns.getHasEnoughData() && emptyIns.getPeakHours().isEmpty() && emptyIns.getScreenTrendPercent() == null, "Empty insights honest");

        // 2. Daily Focus Score & proportional reweighting
        var full = FocusScoreKt.computeDailyFocusScore(100, 100, 100, 100);
        check(full != null && full.getScore() == 100, "Full score = 100");
        var reweighted = FocusScoreKt.computeDailyFocusScore(100, 50, null, null);
        // Habits 30 + Focus 30 -> 50% / 50% => (100+50)/2 = 75
        check(reweighted != null && reweighted.getScore() == 75 && reweighted.getParts().size() == 2, "Reweighted score = 75");
        check(FocusScoreKt.computeDailyFocusScore(null, null, null, null) == null, "Null score when no data");

        var hist = FocusScoreKt.buildSevenDayScoreHistory(today, d -> d.equals(today) ? 80 : null, d -> null, d -> null, d -> null);
        check(hist.size() == 7 && hist.get(6).getScore() == 80 && hist.get(0).getScore() == null, "7d score history");

        // 3. Smart App Limits
        var mon = LocalDate.of(2026, 12, 28);
        var sat = LocalDate.of(2026, 12, 26);
        var wdEval = AppLimitsLogicKt.evaluateAppBudget(30, 60, 200, 25, 100, mon);
        check(wdEval.getDailyLimitMinutes() == 30 && wdEval.getStatus() == BudgetStatus.APPROACHING && wdEval.getDailyRemainingMinutes() == 5, "Weekday approaching budget");
        var weEval = AppLimitsLogicKt.evaluateAppBudget(30, 60, 200, 25, 100, sat);
        check(weEval.getDailyLimitMinutes() == 60 && weEval.getStatus() == BudgetStatus.OK, "Weekend OK budget");
        var overEval = AppLimitsLogicKt.evaluateAppBudget(30, 60, 200, 45, 220, mon);
        check(overEval.getStatus() == BudgetStatus.EXCEEDED && overEval.getAdherencePercent() == 50, "Exceeded adherence 50%");
        check(AppLimitsLogicKt.suggestDailyBudgetMinutes(List.of(10, 20)) == null, "Too few days returns null suggestion");
        var sug = AppLimitsLogicKt.suggestDailyBudgetMinutes(List.of(60, 60, 60, 60));
        check(sug != null && sug == 50, "Suggestion = 85% of 60m rounded to 5m = 50m: " + sug);

        // 4. Focus Garden (never dies!)
        var garden = FocusGardenLogicKt.buildFocusGarden(List.of(
            new GardenSessionInput(1L, "Sprint", "2026-12-27", 12, true),
            new GardenSessionInput(2L, "Deep", "2026-12-28", 50, true),
            new GardenSessionInput(3L, "Ultra", "2026-12-29", 95, true)
        ));
        check(garden.getPlants().size() == 3 && garden.getMatureCount() == 2, "Garden mature count = 2");
        check(garden.getUnlockedSpecies().contains(PlantSpecies.REDWOOD) && garden.getUnlockedSpecies().contains(PlantSpecies.BONSAI), "Garden species unlocked");
        check(FocusGardenLogicKt.stageForMinutes(5, false) == PlantStage.SEED, "Seed stage <10m");

        // 5. Bedtime Mode (overnight + wind-down + pure-Kotlin serialization)
        var bt = new BedtimeConfig(
            true, 30, true,
            List.of(
                new BedtimeDayRule(0, true, 22 * 60 + 30, 7 * 60),
                new BedtimeDayRule(1, true, 23 * 60, 7 * 60),
                new BedtimeDayRule(2, false, 23 * 60, 7 * 60),
                new BedtimeDayRule(3, false, 23 * 60, 7 * 60),
                new BedtimeDayRule(4, false, 23 * 60, 7 * 60),
                new BedtimeDayRule(5, false, 23 * 60, 7 * 60),
                new BedtimeDayRule(6, false, 23 * 60, 7 * 60)
            ),
            Set.of("com.instagram.android")
        );
        var rtBt = BedtimeConfig.Companion.parse(bt.serialize());
        check(rtBt.getEnabled() && rtBt.getRestrictedPackages().contains("com.instagram.android") && rtBt.getWindDownMinutes() == 30, "Bedtime round-trip");
        check(rtBt.isActiveAt(LocalDateTime.of(2026, 12, 28, 23, 0)), "Mon 23:00 active");
        check(rtBt.isActiveAt(LocalDateTime.of(2026, 12, 29, 6, 30)), "Tue 06:30 overnight tail active");
        check(!rtBt.isActiveAt(LocalDateTime.of(2026, 12, 29, 12, 0)), "Tue noon inactive");
        check(rtBt.isWindDownAt(LocalDateTime.of(2026, 12, 28, 22, 10)), "Mon 22:10 wind-down active");
        check(rtBt.shouldRestrict("com.instagram.android", LocalDateTime.of(2026, 12, 28, 23, 15)), "Restricted app active");

        // 6. Achievements
        var ach = AchievementsLogicKt.evaluateAchievements(1, 650, 7, true, true);
        check(ach.size() == 7, "7 achievements");
        check(ach.stream().filter(Achievement::getUnlocked).count() == 5, "5 unlocked (first, 10h, 7d, weekly, screen)");

        // 7. Custom Accent Hex parser
        check(AccentLogicKt.parseCustomAccentArgb("#22C55E") != null, "Valid custom hex");
        check(AccentLogicKt.parseCustomAccentArgb("bad") == null, "Invalid custom hex rejected");

        // 8. Backup format envelope round-trip (v2+ forward-compatible with current format version)
        byte[] v2Blob = BackupCrypto.INSTANCE.encrypt("{\"formatVersion\":2}", "pass123".toCharArray());
        var dec = BackupCrypto.INSTANCE.decrypt(v2Blob, "pass123".toCharArray());
        check(dec.getError() == null && dec.getFormatVersion() >= 2, "Backup v2+ round-trip");

        System.out.println("All Phase 8 insights, score, limits, garden, bedtime, achievements, theme and backup v2 checks passed.");
    }
}
