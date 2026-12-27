package com.omkar.latchgate

import java.text.Normalizer

private val accents = Regex("(?<=\\p{IsLatin})\\p{M}+")
private val separator = Regex("[^\\p{L}\\p{N}\\p{M}]+")
private val camel = Regex("(?<=\\p{Ll})(?=\\p{Lu})")
private val aliases = mapOf(
    "com.google.android.youtube" to "yt",
    "com.instagram.android" to "ig",
    "com.whatsapp" to "wa",
    "com.facebook.katana" to "fb",
    "com.twitter" to "twitter"
)

private fun normalize(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFKD)
    .replace(accents, "").replace(separator, " ").trim()

// Prepare labels once per app inventory, not on each keystroke.
class AppSearch(targets: List<Target>) {
    private class Item(val target: Target) {
        val words = normalize(target.label.replace(camel, " ")).split(" ")
        val name = words.joinToString("")
        val initials = words.mapNotNull { it.firstOrNull() }.joinToString("")
        val alias = aliases[target.pkg]

        fun rank(q: String): Int = when {
            name == q -> 0
            alias == q -> 1
            name.startsWith(q) -> 2
            initials == q -> 3
            words.any { it.startsWith(q) } -> 4
            name.contains(q) -> 5
            q.length >= 3 && similarPrefix(name, q) -> 6
            q.length >= 3 && words.any { similarPrefix(it, q) } -> 7
            else -> -1
        }
    }

    private val items = targets.map(::Item)

    fun matches(query: String): List<Target> {
        val q = normalize(query).replace(" ", "")
        if (q.isEmpty()) return if (query.isBlank()) items.map { it.target } else emptyList()
        val groups = List(8) { mutableListOf<Target>() }
        for (item in items) {
            val rank = item.rank(q)
            if (rank >= 0) groups[rank].add(item.target)
        }
        return groups.flatten()
    }
}

// Accept one missing, extra, swapped or mistyped character in an unfinished word.
private fun similarPrefix(name: String, q: String): Boolean {
    if (name.length < q.length - 1) return false
    var i = 0
    while (i < minOf(name.length, q.length) && name[i] == q[i]) i++
    if (i == q.length) return true
    val tail = q.length - i - 1
    return name.regionMatches(i, q, i + 1, tail) ||
        name.regionMatches(i + 1, q, i + 1, tail) ||
        name.regionMatches(i + 1, q, i, tail + 1) ||
        (tail > 0 && name.getOrNull(i) == q[i + 1] && name.getOrNull(i + 1) == q[i] &&
            name.regionMatches(i + 2, q, i + 2, tail - 1))
}
