package com.omkar.latchgate

enum class CategoryKind(val label: String) {
    PRODUCTIVE("Productive"),
    NEUTRAL("Neutral"),
    DISTRACTING("Distracting")
}

data class AppCategory(
    val id: String,
    val name: String,
    val kind: CategoryKind,
    val colorIndex: Int,
    val isCustom: Boolean = false
)

val builtInCategories = listOf(
    AppCategory("SOCIAL", "Social", CategoryKind.DISTRACTING, 4),
    AppCategory("ENTERTAINMENT", "Entertainment", CategoryKind.DISTRACTING, 3),
    AppCategory("PRODUCTIVITY", "Productivity", CategoryKind.PRODUCTIVE, 0),
    AppCategory("EDUCATION", "Education", CategoryKind.PRODUCTIVE, 1),
    AppCategory("COMMUNICATION", "Communication", CategoryKind.NEUTRAL, 5),
    AppCategory("GAMES", "Games", CategoryKind.DISTRACTING, 6),
    AppCategory("NONE", "Uncategorized", CategoryKind.NEUTRAL, 2)
)

private val entertainmentHints = setOf(
    "com.google.android.youtube", "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient",
    "in.startv.hotstar", "com.spotify.music", "com.disney.disneyplus", "tv.twitch.android.app"
)
private val communicationHints = setOf(
    "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thoughtcrime.securesms",
    "com.google.android.apps.messaging", "com.discord", "com.Slack"
)
private val educationHints = setOf(
    "com.duolingo", "org.khanacademy.android", "org.coursera.android", "com.google.android.apps.classroom"
)
private val productivityHints = setOf(
    "com.google.android.apps.docs", "com.google.android.keep", "com.google.android.calendar",
    "notion.id", "md.obsidian", "com.microsoft.office.word", "com.todoist"
)

fun allCategories(custom: List<AppCategory>): List<AppCategory> =
    builtInCategories.dropLast(1) + custom + builtInCategories.last()

fun categoryById(id: String, custom: List<AppCategory>): AppCategory =
    allCategories(custom).find { it.id == id } ?: builtInCategories.last()

/**
 * Non-destructive default category suggestion when a rule has no user-assigned category yet.
 */
fun effectiveCategoryId(pkg: String, savedCategory: String, isSocialTracked: Boolean): String {
    if (savedCategory.isNotBlank() && savedCategory != "NONE") return savedCategory
    val lower = pkg.lowercase()
    return when {
        isSocialTracked -> "SOCIAL"
        pkg in entertainmentHints -> "ENTERTAINMENT"
        pkg in communicationHints -> "COMMUNICATION"
        pkg in educationHints -> "EDUCATION"
        pkg in productivityHints -> "PRODUCTIVITY"
        lower.contains(".game") || lower.contains("games.") -> "GAMES"
        else -> "NONE"
    }
}

fun serializeCustomCategories(list: List<AppCategory>): String =
    list.joinToString("\n") { c ->
        val safeName = c.name.replace('|', ' ').replace('\n', ' ').trim().take(28)
        listOf(c.id, safeName, c.kind.name, c.colorIndex.coerceIn(0, 7)).joinToString("|")
    }

fun parseCustomCategories(raw: String): List<AppCategory> {
    if (raw.isBlank()) return emptyList()
    return raw.lineSequence().mapNotNull { line ->
        val p = line.split('|')
        if (p.size < 4) return@mapNotNull null
        val id = p[0].trim()
        val name = p[1].trim()
        if (!id.startsWith("CUSTOM:") || name.isBlank()) return@mapNotNull null
        val kind = try { CategoryKind.valueOf(p[2]) } catch (_: Exception) { CategoryKind.NEUTRAL }
        val color = p[3].toIntOrNull()?.coerceIn(0, 7) ?: 2
        AppCategory(id = id, name = name, kind = kind, colorIndex = color, isCustom = true)
    }.toList()
}

data class RuleSnapshot(
    val packageName: String,
    val effectiveCategoryId: String,
    val hasTierOverride: Boolean
)

data class BulkUpdateResult(
    val targetPackages: List<String>,
    val keptOverrides: Int
)

fun resolveBulkCategoryUpdate(
    categoryId: String,
    rules: List<RuleSnapshot>,
    includeOverrides: Boolean
): BulkUpdateResult {
    val matching = rules.filter { it.effectiveCategoryId == categoryId }
    val kept = if (includeOverrides) 0 else matching.count { it.hasTierOverride }
    val targets = matching.filter { includeOverrides || !it.hasTierOverride }.map { it.packageName }
    return BulkUpdateResult(targetPackages = targets, keptOverrides = kept)
}
