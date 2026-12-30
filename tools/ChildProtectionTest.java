import com.omkar.latchgate.*;
import java.nio.file.*;
import java.util.*;

class ChildProtectionTest {
    static void check(boolean yes, String msg) {
        if (!yes) throw new AssertionError(msg);
    }

    public static void main(String[] args) throws Exception {
        // 1. URL-bar host extraction & query rejection
        check("example.com".equals(ChildProtectionLogicKt.extractHostFromUrlBar("https://www.Example.COM/path?a=1#h")), "Full URL normalize");
        check("m.sub.example.org".equals(ChildProtectionLogicKt.extractHostFromUrlBar("m.sub.example.org:8443/page")), "Scheme-less host + port");
        check(ChildProtectionLogicKt.extractHostFromUrlBar("what is the weather today") == null, "Search query rejected");
        check(ChildProtectionLogicKt.extractHostFromUrlBar("chrome://settings") == null, "chrome:// rejected");
        check(ChildProtectionLogicKt.extractHostFromUrlBar("about:blank") == null, "about: rejected");
        check(ChildProtectionLogicKt.extractHostFromUrlBar("127.0.0.1") == null, "IPv4 rejected");
        check(ChildProtectionLogicKt.extractHostFromUrlBar("localhost") == null, "localhost rejected");

        // 2. Suffix candidate matching
        var suffixes = ChildProtectionLogicKt.candidateDomainSuffixes("a.b.example.com");
        check(suffixes.equals(List.of("a.b.example.com", "b.example.com", "example.com")), "Suffix list: " + suffixes);

        // 3. LGAB binary encode/decode + corruption rejection
        long[] synthetic = ChildProtectionLogicKt.parseHostsLines(
            kotlin.sequences.SequencesKt.sequenceOf(
                "# comment",
                "0.0.0.0 blocked-synth.example",
                "127.0.0.1 www.second-synth.example",
                "0.0.0.0 google.com", // mainstream safe exclusion must be skipped
                "plain-third.example"
            ),
            1000
        );
        check(synthetic.length == 3, "Expected 3 synthetic hashes (google.com excluded), got " + synthetic.length);
        byte[] encoded = ChildProtectionLogicKt.encodeHashDb(synthetic);
        long[] decoded = ChildProtectionLogicKt.decodeHashDb(encoded);
        check(Arrays.equals(synthetic, decoded), "LGAB round-trip exact match");
        check(ChildProtectionLogicKt.decodeHashDb(new byte[]{1, 2, 3}).length == 0, "Corrupt short LGAB rejected");
        byte[] badMagic = encoded.clone();
        badMagic[0] = 'X';
        check(ChildProtectionLogicKt.decodeHashDb(badMagic).length == 0, "Bad magic LGAB rejected");

        // 4. Policy precedence (allowlist > custom > imported > adult TLD > builtin)
        var rAllow = ChildProtectionLogicKt.evaluateUrlBarDomain(
            "https://sub.blocked-synth.example/x", new long[0], synthetic, Set.of(), Set.of("blocked-synth.example")
        );
        check(!rAllow.getBlocked() && rAllow.getReason() == BlockReason.CUSTOM_ALLOWLIST, "Allowlist wins over imported DB");

        var rImp = ChildProtectionLogicKt.evaluateUrlBarDomain(
            "https://sub.blocked-synth.example/x", new long[0], synthetic, Set.of(), Set.of()
        );
        check(rImp.getBlocked() && rImp.getReason() == BlockReason.IMPORTED_DB, "Subdomain matches imported DB");

        var rCustom = ChildProtectionLogicKt.evaluateUrlBarDomain(
            "https://custom-site.test/abc", new long[0], new long[0], Set.of("custom-site.test"), Set.of()
        );
        check(rCustom.getBlocked() && rCustom.getReason() == BlockReason.CUSTOM_BLOCKLIST, "Custom blocklist matches");

        var rTld = ChildProtectionLogicKt.evaluateUrlBarDomain(
            "https://sample.xxx/home", new long[0], new long[0], Set.of(), Set.of()
        );
        check(rTld.getBlocked() && rTld.getReason() == BlockReason.ADULT_TLD, "Adult TLD matches");

        var rSafe = ChildProtectionLogicKt.evaluateUrlBarDomain(
            "https://google.com/search?q=kotlin", synthetic, synthetic, Set.of(), Set.of()
        );
        check(!rSafe.getBlocked() && rSafe.getReason() == BlockReason.ALLOWED, "google.com allowed");

        // 5. Real bundled asset sanity check (LGAB v1 header, >50k hashes, mainstream sites NOT blocked)
        byte[] asset = Files.readAllBytes(Path.of("app/src/main/assets/adult_domains.bin"));
        long[] builtin = ChildProtectionLogicKt.decodeHashDb(asset);
        check(builtin.length >= 50_000, "Bundled adult_domains.bin expected >=50,000 hashes, got " + builtin.length);
        for (String safe : List.of("google.com", "youtube.com", "wikipedia.org", "github.com", "whatsapp.com", "android.com", "example.com")) {
            var res = ChildProtectionLogicKt.evaluateUrlBarDomain("https://" + safe, builtin, new long[0], Set.of(), Set.of());
            check(!res.getBlocked(), "Mainstream site unexpectedly blocked: " + safe);
        }

        // 6. Verify sorted order invariant
        for (int i = 1; i < builtin.length; i++) {
            check(builtin[i - 1] < builtin[i], "adult_domains.bin not strictly sorted at index " + i);
        }

        // 7. Browser URL-bar package registry & Timeline integration
        check(ChildProtectionLogicKt.getBrowserUrlBars().containsKey("com.android.chrome"), "Chrome supported");
        check(ChildProtectionLogicKt.getBrowserUrlBars().containsKey("org.mozilla.firefox"), "Firefox supported");
        var timeline = Phase9LogicKt.buildDayTimeline(
            List.of(), List.of(),
            List.of(new kotlin.Triple<>(5000L, EventType.ADULT_SITE_BLOCKED, "com.android.chrome"))
        );
        check(timeline.size() == 1 && timeline.get(0).getTitle().equals("Closed restricted site"), "Anonymous timeline label");

        System.out.println("All Child Protection checks passed (" + builtin.length + " bundled SHA-256 domain hashes verified).");
    }
}
