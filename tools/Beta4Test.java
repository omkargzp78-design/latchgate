import com.omkar.latchgate.*;
import java.time.*;
import java.util.*;

class Beta4Test {
    static void check(boolean yes) {
        if (!yes) throw new AssertionError();
    }
    public static void main(String[] args) {
        var monday = LocalDate.of(2026,12,28);
        var night = new Routine("night", 1320, 360, 1, Tier.SENTENCE_ONLY, Set.of("app"), true);
        check(!night.active(monday.atTime(21,59)));
        check(night.active(monday.atTime(22,0)));
        check(night.active(monday.plusDays(1).atTime(5,59)));
        check(!night.active(monday.plusDays(1).atTime(6,0)));
        check(!night.active(monday.atTime(4,0)));
        var other = new Routine("other",1200,1380,127,Tier.FREE,Set.of("app"), true);
        var time = monday.atTime(22,30);
        check(RoutineKt.tierFor(List.of(night,other),"app",time)==Tier.SENTENCE_ONLY);
        check(RoutineKt.tierFor(List.of(other,night),"app",time)==Tier.FREE);
        check(RoutineKt.tierFor(List.of(night),"unlisted",time)==null);
        var stats = new UsageReport(monday, ZoneOffset.UTC);
        long midnight=monday.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
        stats.resume("a",midnight-60000);
        stats.resume("a",midnight-50000);
        stats.resume("b",midnight+60000);
        stats.pause("a",midnight+80000);
        stats.pause("b",midnight+3660000);
        check(stats.getDays()[5]==60000);
        check(stats.getDays()[6]==3660000);
        check(stats.getHours()[0]==3600000);
        check(stats.getHours()[1]==60000);
        check(stats.getApps().get("a").getOpens()==0);
        check(stats.getWeekApps().get("a").getOpens()==1);
        check(stats.getApps().get("b").getMillis()==3600000);
        System.out.println("Schedule priority, overnight boundaries, hourly usage and opens passed.");
    }
}
