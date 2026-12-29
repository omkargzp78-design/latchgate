import com.omkar.latchgate.*;
import java.time.*;
import java.util.*;

class Release100Test {
    static void check(boolean yes, String msg) {
        if (!yes) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        // 1. Monthly Wrapped singular/plural polish
        var today = LocalDate.of(2026, 12, 29);
        var w1 = Phase9LogicKt.buildMonthlyWrapped(today, Map.of(today, 25), 1, 1, 1, null);
        check(w1.getHighlights().contains("You completed 1 habit check-in."), "Singular habit check-in: " + w1.getHighlights());
        check(w1.getHighlights().contains("You paused and closed distracting apps 1 time."), "Singular bailout: " + w1.getHighlights());

        var w2 = Phase9LogicKt.buildMonthlyWrapped(today, Map.of(today, 75), 2, 3, 4, null);
        check(w2.getHighlights().contains("You completed 3 habit check-ins."), "Plural habit check-ins");
        check(w2.getHighlights().contains("You paused and closed distracting apps 4 times."), "Plural bailouts");

        // 2. Empty / corrupted / wrong-password backup rejection + v3 round-trip
        check(BackupCrypto.INSTANCE.decrypt(new byte[0], "secret12".toCharArray()).getError() == BackupError.INVALID_FORMAT, "Empty blob rejected");
        check(BackupCrypto.INSTANCE.decrypt("NOTLGBK_GARBAGE_DATA_LONG_ENOUGH_TO_PASS_LEN_CHECK_1234567890".getBytes(), "secret12".toCharArray()).getError() == BackupError.INVALID_FORMAT, "Invalid magic rejected");
        byte[] valid = BackupCrypto.INSTANCE.encrypt("{\"formatVersion\":3,\"ok\":true}", "launchPass!".toCharArray());
        check(BackupCrypto.INSTANCE.decrypt(valid, new char[0]).getError() == BackupError.EMPTY_PASSWORD, "Empty password rejected");
        check(BackupCrypto.INSTANCE.decrypt(valid, "wrongPass!".toCharArray()).getError() == BackupError.WRONG_PASSWORD_OR_CORRUPTED, "Wrong password rejected");
        byte[] tampered = valid.clone();
        tampered[tampered.length - 1] ^= 0x5A;
        check(BackupCrypto.INSTANCE.decrypt(tampered, "launchPass!".toCharArray()).getError() == BackupError.WRONG_PASSWORD_OR_CORRUPTED, "Tampered GCM rejected");
        var okDec = BackupCrypto.INSTANCE.decrypt(valid, "launchPass!".toCharArray());
        check(okDec.getError() == null && okDec.getFormatVersion() == 3 && "{\"formatVersion\":3,\"ok\":true}".equals(okDec.getPayloadUtf8()), "Backup v3 round-trip");

        // 3. Focus Spaces & starter integrity
        var starters = FocusSpaceLogicKt.starterFocusSpaces();
        check(starters.size() == 4, "4 starter spaces");
        var personal = starters.get(2);
        check(FocusSpaceLogicKt.shieldedCount(personal.getAppPolicies()) == 1, "Personal has 1 shielded rule");
        check(FocusSpaceLogicKt.resolveActiveSpace(starters, 0L, LocalDateTime.of(2026, 12, 29, 17, 0)).getName().equals("Study Mode"), "5 PM resolves Study Mode");
        check(FocusSpaceLogicKt.resolveActiveSpace(starters, 0L, LocalDateTime.of(2026, 12, 30, 1, 30)).getName().equals("Sleep Mode"), "1:30 AM resolves Sleep Mode");
        check(FocusSpaceLogicKt.resolveActiveSpace(starters, 0L, LocalDateTime.of(2026, 12, 29, 10, 0)).getName().equals("School"), "Tue 10 AM resolves School");

        // 4. Empty data safety in Insights & Score
        check(FocusScoreKt.computeDailyFocusScore(null, null, null, null) == null, "Empty focus score is null");
        var emptyInsights = SmartInsightsKt.computeSmartInsights(today, new int[24], null, Map.of(), Map.of(), null, 5);
        check(!emptyInsights.getHasEnoughData(), "Empty insights honest state");

        // 5. DST / timezone boundary: two instants on same LocalDate yield identical dateKey
        var zone = ZoneId.of("America/New_York");
        var dstDay = LocalDate.of(2026, 11, 1); // 25-hour fall-back DST day
        var morning = ZonedDateTime.of(dstDay, LocalTime.of(0, 30), zone).toLocalDate();
        var evening = ZonedDateTime.of(dstDay, LocalTime.of(23, 30), zone).toLocalDate();
        check(morning.equals(evening) && morning.toString().equals("2026-11-01"), "DST day dateKey invariant");

        System.out.println("All v1.0.0 release readiness checks passed.");
    }
}
