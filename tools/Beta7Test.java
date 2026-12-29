import com.omkar.latchgate.*;
import java.time.*;
import java.util.*;

class Beta7Test {
    static void check(boolean yes, String msg) {
        if (!yes) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        // 1. Encrypted backup envelope (.latchgate) round-trip & failure modes
        String sample = "{\"formatVersion\":1,\"habits\":[{\"id\":1,\"title\":\"Read\"}]}";
        byte[] enc = BackupCrypto.INSTANCE.encrypt(sample, "correct-horse-42".toCharArray());
        check(enc.length > 40, "Encrypted blob larger than header");
        var ok = BackupCrypto.INSTANCE.decrypt(enc, "correct-horse-42".toCharArray());
        check(ok.getError() == null && sample.equals(ok.getPayloadUtf8()), "Backup decrypt round-trip");

        var wrongPw = BackupCrypto.INSTANCE.decrypt(enc, "wrong-password".toCharArray());
        check(wrongPw.getError() == BackupError.WRONG_PASSWORD_OR_CORRUPTED, "Wrong password rejected");

        byte[] badMagic = enc.clone();
        badMagic[0] = 'X';
        check(BackupCrypto.INSTANCE.decrypt(badMagic, "correct-horse-42".toCharArray()).getError() == BackupError.INVALID_FORMAT, "Bad magic rejected");

        byte[] badVer = enc.clone();
        badVer[4] = 99;
        check(BackupCrypto.INSTANCE.decrypt(badVer, "correct-horse-42".toCharArray()).getError() == BackupError.UNSUPPORTED_VERSION, "Unsupported version rejected");

        byte[] tamperedCt = enc.clone();
        tamperedCt[tamperedCt.length - 1] ^= 0x55;
        check(BackupCrypto.INSTANCE.decrypt(tamperedCt, "correct-horse-42".toCharArray()).getError() == BackupError.WRONG_PASSWORD_OR_CORRUPTED, "Tampered ciphertext rejected");

        byte[] tamperedIter = enc.clone();
        tamperedIter[8] ^= 0x01;
        check(BackupCrypto.INSTANCE.decrypt(tamperedIter, "correct-horse-42".toCharArray()).getError() != null, "Tampered header/AAD rejected");

        check(BackupCrypto.INSTANCE.decrypt(new byte[]{1, 2, 3}, "pw".toCharArray()).getError() == BackupError.INVALID_FORMAT, "Truncated header rejected");

        boolean shortRejected = false;
        try { BackupCrypto.INSTANCE.encrypt("{}", "abc".toCharArray()); }
        catch (IllegalArgumentException e) { shortRejected = true; }
        check(shortRejected, "Short password rejected");

        // 2. Multiple habit reward groups & retention helpers
        var mon = LocalDate.of(2026, 12, 28); // Monday
        var pAny = GroupLogicKt.evaluateGroupProgress(List.of(1L, 2L, 3L, 4L), Set.of(1L, 3L), 2, false, 127, mon);
        check(pAny.getDoneToday() == 2 && pAny.getRequiredCount() == 2 && pAny.getQualified(), "Any 2 of 4 qualified");
        var pNotYet = GroupLogicKt.evaluateGroupProgress(List.of(1L, 2L, 3L), Set.of(1L, 2L), 3, true, 127, mon);
        check(!pNotYet.getQualified() && pNotYet.getRequiredCount() == 3, "Complete all requires 3/3");
        var pOffDay = GroupLogicKt.evaluateGroupProgress(List.of(1L, 2L), Set.of(1L, 2L), 2, true, 96, mon); // Sat/Sun only
        check(!pOffDay.getQualified(), "Off-day group does not qualify");
        check(GroupLogicKt.groupRuleLabel(2, false, 4).equals("Any 2 of 4"), "Any X of Y label");
        check(GroupLogicKt.groupRuleLabel(2, true, 3).equals("Complete all 3"), "Complete-all label");
        check(GroupLogicKt.groupRewardKey(2L, "2026-12-28").equals("group/2/2026-12-28"), "Group reward key format");
        check(GroupLogicKt.legacyGroupRewardKey(1000L).equals("group/1000"), "Legacy group reward key");
        check(GroupLogicKt.retentionCutoffMillis(0, 10000L) == null, "Keep forever returns null cutoff");
        check(GroupLogicKt.retentionCutoffDateKey(7, mon).equals(mon.minusDays(7).toString()), "7d retention cutoff");

        // 3. Smart local habit reminders & overnight quiet hours
        var q = new QuietHours(true, 22 * 60, 7 * 60);
        check(q.inQuietHours(23 * 60) && q.inQuietHours(6 * 60 + 30) && !q.inQuietHours(12 * 60), "Overnight quiet hours");
        var qRt = QuietHours.Companion.parse(q.serialize());
        check(qRt.getEnabled() && qRt.getStartMinute() == 22 * 60 && qRt.getEndMinute() == 7 * 60, "QuietHours round-trip");
        var zone = ZoneId.of("UTC");
        long nowMs = ZonedDateTime.of(2026, 12, 28, 8, 0, 0, 0, zone).toInstant().toEpochMilli();
        // Scheduled 09:00 today (not done, not skipped)
        Long nextSame = ReminderLogicKt.nextReminderTriggerMillis(9 * 60, 127, true, "", 0L, false, new QuietHours(false, 0, 0), nowMs, zone);
        long expected9am = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, zone).toInstant().toEpochMilli();
        check(nextSame != null && nextSame == expected9am, "Reminder schedules today 09:00");
        // Completed today suppresses today and moves to tomorrow
        Long nextDone = ReminderLogicKt.nextReminderTriggerMillis(9 * 60, 127, true, "", 0L, true, new QuietHours(false, 0, 0), nowMs, zone);
        long expectedTom = ZonedDateTime.of(2026, 12, 29, 9, 0, 0, 0, zone).toInstant().toEpochMilli();
        check(nextDone != null && nextDone == expectedTom, "Completed habit suppresses today reminder");
        // Skipped today suppresses today
        Long nextSkip = ReminderLogicKt.nextReminderTriggerMillis(9 * 60, 127, true, "2026-12-28", 0L, false, new QuietHours(false, 0, 0), nowMs, zone);
        check(nextSkip != null && nextSkip == expectedTom, "Skipped date suppresses today reminder");
        // Disabled reminder returns null
        check(ReminderLogicKt.nextReminderTriggerMillis(9 * 60, 127, false, "", 0L, false, new QuietHours(false, 0, 0), nowMs, zone) == null, "Disabled reminder returns null");
        // Snooze takes priority when in the future
        long snoozeTarget = ReminderLogicKt.snoozeTargetMillis(nowMs, 30);
        Long nextSnooze = ReminderLogicKt.nextReminderTriggerMillis(9 * 60, 127, true, "", snoozeTarget, false, new QuietHours(false, 0, 0), nowMs, zone);
        check(nextSnooze != null && nextSnooze == snoozeTarget, "Future snooze wins");
        // Quiet hours skip 23:00 reminder
        Long nextQuiet = ReminderLogicKt.nextReminderTriggerMillis(23 * 60, 127, true, "", 0L, false, q, nowMs, zone);
        check(nextQuiet == null, "Reminder inside quiet hours skipped");
        check(ReminderLogicKt.formatMinuteClock(9 * 60 + 5).equals("09:05"), "Minute clock format");

        // 4. NFC UID hashing & debounce
        String h1 = NfcLogicKt.hashNfcTagId(new byte[]{1, 2, 3, 4});
        String h2 = NfcLogicKt.hashNfcTagId(new byte[]{1, 2, 3, 4});
        String h3 = NfcLogicKt.hashNfcTagId(new byte[]{1, 2, 3, 5});
        check(h1.length() == 32 && h1.equals(h2) && !h1.equals(h3), "NFC hash deterministic & distinct");
        check(NfcLogicKt.hashNfcTagId(new byte[0]).isEmpty(), "Empty UID yields empty hash");
        check(NfcLogicKt.shortTagLabel(h1).equals("Tag " + h1.substring(0, 8).toUpperCase(Locale.ROOT)), "Short tag label");
        check(!NfcLogicKt.shouldAcceptNfcScan(1000L, 2500L, 3000L), "Debounce rejects <3s repeat scan");
        check(NfcLogicKt.shouldAcceptNfcScan(1000L, 4500L, 3000L), "Debounce accepts >=3s scan");

        // 5. Weekly productivity report calculations & factual observations
        long evNow = ZonedDateTime.of(2026, 12, 28, 20, 0, 0, 0, zone).toInstant().toEpochMilli();
        long evPrev = ZonedDateTime.of(2026, 12, 20, 20, 0, 0, 0, zone).toInstant().toEpochMilli();
        var rep = WeeklyReportKt.buildWeeklyReport(
            mon, zone,
            List.of(new HabitConsistencyInput(127, Set.of(mon, mon.minusDays(1)))),
            List.of(
                new ReportHabitCompletion(1L, mon.toString()),
                new ReportHabitCompletion(1L, mon.minusDays(1).toString()),
                new ReportHabitCompletion(1L, mon.minusDays(8).toString())
            ),
            List.of(
                new ReportFocusItem(mon.toString(), 25, true, "POMODORO", 1),
                new ReportFocusItem(mon.toString(), 25, true, "POMODORO", 2),
                new ReportFocusItem(mon.toString(), 45, true, "QUICK", 1),
                new ReportFocusItem(mon.minusDays(8).toString(), 30, true, "QUICK", 1)
            ),
            List.of(
                new ReportLedgerItem(1, 15, evNow),
                new ReportLedgerItem(1, 30, evNow),
                new ReportLedgerItem(-1, 15, evNow)
            ),
            List.of(
                new ReportImpulseItem(EventType.SOCIAL_BAILED, evNow),
                new ReportImpulseItem(EventType.SOCIAL_BAILED, evNow),
                new ReportImpulseItem(EventType.SOCIAL_BAILED, evNow),
                new ReportImpulseItem(EventType.SOCIAL_OPENED, evNow),
                new ReportImpulseItem(EventType.SOCIAL_OPENED, evPrev),
                new ReportImpulseItem(EventType.SOCIAL_OPENED, evPrev),
                new ReportImpulseItem(EventType.SOCIAL_OPENED, evPrev),
                new ReportImpulseItem(EventType.SOCIAL_OPENED, evPrev)
            ),
            Map.of("com.instagram.android", 600_000L),
            3_600_000L, 4_000_000L
        );
        check(rep.getTotalFocusMinutes() == 95 && rep.getPrevFocusMinutes() == 30, "Report focus totals");
        check(rep.getCompletedPomodoroCycles() == 2, "2 Pomodoro rows = 2 cycles (not 1+2=3): " + rep.getCompletedPomodoroCycles());
        check(rep.getLongestFocusMinutes() == 45, "Longest completed focus");
        check(rep.getPassesEarned() == 2 && rep.getPassesSpent() == 1 && rep.getMinutesEarned() == 45 && rep.getMinutesSpent() == 15, "Ledger totals");
        check(rep.getGateBailouts() == 3, "Gate bailouts count");
        check(rep.getMostProductiveDay().equals(mon), "Most productive day is Monday");
        check(rep.getObservations().stream().anyMatch(s -> s.contains("1 more habit")), "Factual habit delta observation");
        check(rep.getObservations().stream().anyMatch(s -> s.contains("75%")), "Factual evening social delta observation");

        // Empty week produces zero fabricated observations
        var emptyRep = WeeklyReportKt.buildWeeklyReport(mon, zone, List.of(), List.of(), List.of(), List.of(), List.of(), Map.of(), null, null);
        check(emptyRep.getObservations().isEmpty() && emptyRep.getMostProductiveDay() == null, "No fabricated empty-week observations");

        System.out.println("All Phase 7 backup crypto, reward groups, reminders, NFC and weekly report checks passed.");
    }
}
