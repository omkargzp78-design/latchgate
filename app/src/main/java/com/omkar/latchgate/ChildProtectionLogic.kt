package com.omkar.latchgate

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Arrays

enum class BlockReason(val label: String) {
    ALLOWED("Allowed"),
    CUSTOM_ALLOWLIST("Allowed by exception"),
    CUSTOM_BLOCKLIST("Custom blocked domain"),
    IMPORTED_DB("Imported blocklist"),
    ADULT_TLD("Restricted adult TLD"),
    BUILTIN_DB("Offline adult domain database")
}

data class DomainCheckResult(
    val normalizedHost: String?,
    val blocked: Boolean,
    val reason: BlockReason
)

private val ADULT_TLDS = setOf("xxx", "adult", "porn", "sex")
private val DOMAIN_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")
private val IPV4_REGEX = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")
private val PORT_REGEX = Regex(":\\d{1,5}$")
private val LGAB_MAGIC = byteArrayOf('L'.code.toByte(), 'G'.code.toByte(), 'A'.code.toByte(), 'B'.code.toByte())
private const val LGAB_VERSION: Short = 1
private const val LGAB_HEADER_SIZE = 16
private const val MAX_DB_ENTRIES = 2_000_000

val SAFE_DOMAIN_EXCLUSIONS = setOf(
    "localhost", "localdomain", "broadcasthost",
    "google.com", "youtube.com", "youtu.be", "wikipedia.org", "github.com",
    "android.com", "example.com", "whatsapp.com", "instagram.com", "facebook.com",
    "reddit.com", "x.com", "twitter.com", "tiktok.com", "snapchat.com",
    "apple.com", "microsoft.com", "duckduckgo.com", "brave.com", "mozilla.org"
)

/**
 * Supported browser address-bar view IDs. Only these targeted nodes are inspected
 * locally in memory when the user explicitly opts in to Child Protection.
 */
val browserUrlBars: Map<String, List<String>> = mapOf(
    "com.android.chrome" to listOf("url_bar"),
    "com.chrome.beta" to listOf("url_bar"),
    "com.chrome.dev" to listOf("url_bar"),
    "com.chrome.canary" to listOf("url_bar"),
    "com.brave.browser" to listOf("url_bar"),
    "com.microsoft.emmx" to listOf("url_bar"),
    "com.kiwibrowser.browser" to listOf("url_bar"),
    "com.vivaldi.browser" to listOf("url_bar"),
    "org.cromite.cromite" to listOf("url_bar"),
    "com.sec.android.app.sbrowser" to listOf("location_bar_edit_text", "location_bar"),
    "org.mozilla.firefox" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
    "org.mozilla.firefox_beta" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
    "org.mozilla.fenix" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
    "com.opera.browser" to listOf("url_field"),
    "com.opera.mini.native" to listOf("url_field"),
    "com.duckduckgo.mobile.android" to listOf("omnibarTextInput")
)

/**
 * Extracts and normalizes a bare hostname from a browser address-bar string.
 * Rejects search queries (containing whitespace), internal schemes, IPs, and invalid hosts.
 */
fun extractHostFromUrlBar(raw: String): String? {
    var s = raw.trim()
    if (s.isEmpty() || s.length > 512) return null
    if (s.any { it.isWhitespace() }) return null

    val schemeIdx = s.indexOf("://")
    if (schemeIdx >= 0) {
        val scheme = s.substring(0, schemeIdx).lowercase()
        if (scheme != "http" && scheme != "https") return null
        s = s.substring(schemeIdx + 3)
    } else if (s.contains(':') && !PORT_REGEX.containsMatchIn(s)) {
        // Non-http schemes such as about:blank, chrome://, file:, content:, data:
        return null
    }

    val cut = s.indexOfAny(charArrayOf('/', '?', '#'))
    if (cut >= 0) s = s.substring(0, cut)
    val atIdx = s.lastIndexOf('@')
    if (atIdx >= 0) s = s.substring(atIdx + 1)
    if (PORT_REGEX.containsMatchIn(s)) s = s.substringBeforeLast(':')

    s = s.trim().lowercase().trimEnd('.')
    if (s.startsWith("www.")) s = s.substring(4)
    if (s.isEmpty() || s.length > 253) return null
    if (s.startsWith("[") || IPV4_REGEX.matches(s)) return null
    if (!DOMAIN_REGEX.matches(s)) return null
    return s
}

/**
 * Returns the host and all valid parent suffixes containing at least one dot
 * (e.g., `sub.m.example.com` -> `["sub.m.example.com", "m.example.com", "example.com"]`).
 */
fun candidateDomainSuffixes(normalizedHost: String): List<String> {
    val parts = normalizedHost.split('.')
    if (parts.size < 2) return emptyList()
    val out = ArrayList<String>(parts.size - 1)
    for (i in 0 until parts.size - 1) {
        out.add(parts.subList(i, parts.size).joinToString("."))
    }
    return out
}

/**
 * Computes the signed big-endian 64-bit SHA-256 prefix matching `tools/build-adult-db.mjs`.
 */
fun hashDomain64(normalizedDomain: String): Long {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(normalizedDomain.toByteArray(Charsets.UTF_8))
    return ByteBuffer.wrap(digest, 0, 8).long
}

fun parseDomainCsv(raw: String): Set<String> {
    if (raw.isBlank()) return emptySet()
    val out = LinkedHashSet<String>()
    raw.split(',', ';', '\n', '\r', ' ', '\t').forEach { token ->
        extractHostFromUrlBar(token)?.let { out.add(it) }
    }
    return out
}

fun serializeDomainCsv(domains: Set<String>): String =
    domains.sorted().joinToString(",")

fun encodeHashDb(sortedHashes: LongArray): ByteArray {
    val buf = ByteBuffer.allocate(LGAB_HEADER_SIZE + sortedHashes.size * 8)
    buf.put(LGAB_MAGIC)
    buf.putShort(LGAB_VERSION)
    buf.putShort(0)
    buf.putInt(sortedHashes.size)
    buf.putInt(8)
    for (h in sortedHashes) buf.putLong(h)
    return buf.array()
}

fun decodeHashDb(bytes: ByteArray): LongArray {
    if (bytes.size < LGAB_HEADER_SIZE) return LongArray(0)
    for (i in LGAB_MAGIC.indices) {
        if (bytes[i] != LGAB_MAGIC[i]) return LongArray(0)
    }
    val buf = ByteBuffer.wrap(bytes)
    buf.position(4)
    val version = buf.short
    buf.short // reserved
    val count = buf.int
    val prefixBytes = buf.int
    if (version != LGAB_VERSION || prefixBytes != 8 || count < 0 || count > MAX_DB_ENTRIES) return LongArray(0)
    if (bytes.size != LGAB_HEADER_SIZE + count * 8) return LongArray(0)
    val out = LongArray(count)
    for (i in 0 until count) out[i] = buf.long
    return out
}

/**
 * Parses standard hosts-file lines (`0.0.0.0 domain` / `127.0.0.1 domain`) or plain one-domain-per-line text
 * into a sorted, deduplicated 64-bit SHA-256 hash array.
 */
fun parseHostsLines(lines: Sequence<String>, maxLines: Int = 500_000): LongArray {
    val seen = HashSet<Long>()
    var processed = 0
    for (raw in lines) {
        if (++processed > maxLines) break
        val clean = raw.substringBefore('#').trim()
        if (clean.isEmpty()) continue
        val parts = clean.split(Regex("\\s+"))
        val candidate = when {
            parts.size >= 2 && (parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1") -> parts[1]
            parts.size == 1 -> parts[0]
            else -> ""
        }
        val host = extractHostFromUrlBar(candidate) ?: continue
        if (host in SAFE_DOMAIN_EXCLUSIONS) continue
        seen.add(hashDomain64(host))
    }
    val arr = seen.toLongArray()
    Arrays.sort(arr)
    return arr
}

fun evaluateUrlBarDomain(
    rawUrlBar: String,
    builtinHashes: LongArray,
    importedHashes: LongArray,
    customBlocked: Set<String>,
    allowlist: Set<String>
): DomainCheckResult {
    val host = extractHostFromUrlBar(rawUrlBar) ?: return DomainCheckResult(null, false, BlockReason.ALLOWED)
    val suffixes = candidateDomainSuffixes(host)
    if (suffixes.any { it in allowlist }) {
        return DomainCheckResult(host, false, BlockReason.CUSTOM_ALLOWLIST)
    }
    if (suffixes.any { it in customBlocked }) {
        return DomainCheckResult(host, true, BlockReason.CUSTOM_BLOCKLIST)
    }
    if (importedHashes.isNotEmpty() && suffixes.any { Arrays.binarySearch(importedHashes, hashDomain64(it)) >= 0 }) {
        return DomainCheckResult(host, true, BlockReason.IMPORTED_DB)
    }
    val tld = host.substringAfterLast('.')
    if (tld in ADULT_TLDS) {
        return DomainCheckResult(host, true, BlockReason.ADULT_TLD)
    }
    if (builtinHashes.isNotEmpty() && suffixes.any { Arrays.binarySearch(builtinHashes, hashDomain64(it)) >= 0 }) {
        return DomainCheckResult(host, true, BlockReason.BUILTIN_DB)
    }
    return DomainCheckResult(host, false, BlockReason.ALLOWED)
}
