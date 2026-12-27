import com.omkar.latchgate.AppSearch;
import com.omkar.latchgate.Target;
import java.util.List;

// Run with JDK 17 against the actual compiled Kotlin classes and Kotlin stdlib.
class SearchTest {
    static final List<Target> apps = List.of(
        new Target("example.tool", "Tip Calculator"),
        new Target("example.c", "Calculator"),
        new Target("example.cal", "Cal"),
        new Target("com.google.android.youtube", "YouTube"),
        new Target("com.instagram.android", "Instagram"),
        new Target("example.drive", "Google Drive"),
        new Target("example.cafe", "Café Notes"),
        new Target("example.indic", "समय"),
        new Target("example.t", "Calc Pro")
    );
    static final AppSearch index = new AppSearch(apps);
    static void first(String q, String expected) {
        var result = index.matches(q);
        if (result.isEmpty() || !result.get(0).getLabel().equals(expected))
            throw new AssertionError(q + " -> " + result);
    }
    public static void main(String[] args) {
        first("cal", "Cal");
        first("calcu", "Calculator");
        first("clac", "Calculator");
        first("calulator", "Calculator");
        first("callculator", "Calculator");
        first("calcilator", "Calculator");
        first("  You TUBE ", "YouTube");
        first("yt", "YouTube");
        first("IG", "Instagram");
        first("gd", "Google Drive");
        first("drive", "Google Drive");
        first("afé", "Café Notes");
        first("cafe-notes", "Café Notes");
        first("सम", "समय");
        if (!index.matches("  ").equals(apps) || !index.matches("zzzz").isEmpty()
                || !index.matches("!").isEmpty() || !index.matches("zx").isEmpty())
            throw new AssertionError("Empty query or false positive");
        System.out.println("All 18 search checks passed.");
    }
}
