package com.omkar.latchgate

import org.json.JSONArray
import org.json.JSONObject

private val portablePrefKeys = setOf(
    "accent", "customAccentHex", "haptics", "reduced", "animIntensity", "compactLayout",
    "dotMatrix", "userName", "activeSpaceOverride", "onboardingGoals",
    "todayOrder", "showScore", "showStats", "showSpace", "showFocus", "showBriefing", "showGarden", "showHabits",
    "scoreEnabled", "dailyFocusGoalMin", "achievementsEnabled", "bedtime",
    "tone", "custom", "smart", "pill", "buzz", "intent", "adaptive", "realityTone", "realityCustom",
    "customCategories", "autoShieldFocus", "quietHours", "remindersEnabled",
    "retentionDays", "widgetPrivacy", "quickMinutes",
    "pomoFocus", "pomoShort", "pomoLong", "pomoCycles"
)

data class BackupSnapshot(
    val formatVersion: Int,
    val appVersion: String,
    val createdAt: Long,
    val includesImpulses: Boolean,
    val habits: List<Habit>,
    val groups: List<RewardGroup>,
    val reminders: List<HabitReminder>,
    val completions: List<HabitCompletion>,
    val focusSessions: List<FocusSession>,
    val ledger: List<Entry>,
    val rules: List<Rule>,
    val impulses: List<Impulse>,
    val subjects: List<StudySubject> = emptyList(),
    val budgets: List<AppBudget> = emptyList(),
    val intentions: List<IntentionEntry> = emptyList(),
    val spaces: List<FocusSpace> = emptyList(),
    val chains: List<HabitChain> = emptyList(),
    val journal: List<DistractionThought> = emptyList(),
    val reflections: List<DailyReflection> = emptyList(),
    val portableExtra: JSONObject,
    val paused: Boolean
)

suspend fun buildBackupJson(repo: Repository, prefs: Preferences, appVersion: String, includeImpulses: Boolean): String {
    val dao = repo.dao
    val habits = dao.allHabits()
    val groups = dao.allRewardGroups()
    val reminders = dao.allReminders()
    val completions = dao.allCompletions()
    val sessions = dao.allFocusSessions()
    val ledger = dao.allLedger()
    val rules = dao.allRules()
    val impulses = if (includeImpulses) dao.allImpulses() else emptyList()
    val subjects = dao.allStudySubjects()
    val budgets = dao.allAppBudgets()
    val intentions = if (includeImpulses) dao.allIntentions() else emptyList()
    val spaces = dao.allFocusSpaces()
    val chains = dao.allHabitChains()
    val journal = dao.allDistractions()
    val reflections = dao.allReflections()

    val sourceExtra = runCatching { JSONObject(prefs.extra) }.getOrDefault(JSONObject())
    val safeExtra = JSONObject()
    sourceExtra.keys().forEach { key ->
        if (key in portablePrefKeys || key.startsWith("routine/")) {
            safeExtra.put(key, sourceExtra.get(key))
        }
    }

    val root = JSONObject()
        .put("formatVersion", BACKUP_FORMAT_VERSION.toInt())
        .put("appVersion", appVersion)
        .put("createdAt", System.currentTimeMillis())
        .put("includesImpulses", includeImpulses)
        .put("paused", prefs.paused)
        .put("preferences", safeExtra)
        .put("groups", JSONArray().apply {
            groups.forEach { g ->
                put(JSONObject().put("id", g.id).put("name", g.name).put("iconKey", g.iconKey)
                    .put("colorIndex", g.colorIndex).put("requiredCount", g.requiredCount)
                    .put("requireAll", g.requireAll).put("rewardMinutes", g.rewardMinutes).put("daysMask", g.daysMask))
            }
        })
        .put("habits", JSONArray().apply {
            habits.forEach { h ->
                put(JSONObject().put("id", h.id).put("title", h.title).put("category", h.category.name)
                    .put("targetValue", h.targetValue).put("currentValue", h.currentValue)
                    .put("targetPackageName", h.targetPackageName ?: JSONObject.NULL)
                    .put("rewardMinutes", h.rewardMinutes)
                    .put("ruleGroupId", h.ruleGroupId ?: JSONObject.NULL)
                    .put("isCompletedToday", h.isCompletedToday).put("lastSyncedAt", h.lastSyncedAt)
                    .put("iconKey", h.iconKey).put("colorIndex", h.colorIndex)
                    .put("sortOrder", h.sortOrder).put("daysMask", h.daysMask).put("nfcTagId", h.nfcTagId))
            }
        })
        .put("reminders", JSONArray().apply {
            reminders.forEach { r ->
                put(JSONObject().put("id", r.id).put("habitId", r.habitId).put("minuteOfDay", r.minuteOfDay)
                    .put("daysMask", r.daysMask).put("enabled", r.enabled)
                    .put("skippedDateKey", r.skippedDateKey).put("snoozedUntil", r.snoozedUntil))
            }
        })
        .put("completions", JSONArray().apply {
            completions.forEach { c ->
                put(JSONObject().put("habitId", c.habitId).put("dateKey", c.dateKey).put("completedAt", c.completedAt))
            }
        })
        .put("focusSessions", JSONArray().apply {
            sessions.forEach { f ->
                put(JSONObject().put("id", f.id).put("sessionKey", f.sessionKey).put("label", f.label)
                    .put("mode", f.mode).put("plannedMinutes", f.plannedMinutes)
                    .put("completedMinutes", f.completedMinutes).put("cyclesCompleted", f.cyclesCompleted)
                    .put("totalCycles", f.totalCycles).put("rewardMinutes", f.rewardMinutes)
                    .put("startedAt", f.startedAt).put("endedAt", f.endedAt)
                    .put("dateKey", f.dateKey).put("completed", f.completed)
                    .put("subjectId", f.subjectId).put("note", f.note))
            }
        })
        .put("subjects", JSONArray().apply {
            subjects.forEach { s ->
                put(JSONObject().put("id", s.id).put("name", s.name).put("iconKey", s.iconKey)
                    .put("colorIndex", s.colorIndex).put("dailyGoalMinutes", s.dailyGoalMinutes)
                    .put("weeklyGoalMinutes", s.weeklyGoalMinutes).put("createdAt", s.createdAt))
            }
        })
        .put("appBudgets", JSONArray().apply {
            budgets.forEach { b ->
                put(JSONObject().put("packageName", b.packageName).put("dailyWeekdayMin", b.dailyWeekdayMin)
                    .put("dailyWeekendMin", b.dailyWeekendMin).put("weeklyMin", b.weeklyMin)
                    .put("remindEnabled", b.remindEnabled))
            }
        })
        .put("intentionsLog", JSONArray().apply {
            intentions.forEach { i ->
                put(JSONObject().put("id", i.id).put("packageName", i.packageName).put("appName", i.appName)
                    .put("reason", i.reason).put("plannedMinutes", i.plannedMinutes).put("timestamp", i.timestamp))
            }
        })
        .put("focusSpaces", JSONArray().apply {
            spaces.forEach { s ->
                put(JSONObject().put("id", s.id).put("name", s.name).put("iconKey", s.iconKey)
                    .put("colorIndex", s.colorIndex).put("focusMinutes", s.focusMinutes)
                    .put("sentenceGateEnabled", s.sentenceGateEnabled).put("scheduleEnabled", s.scheduleEnabled)
                    .put("startMinute", s.startMinute).put("endMinute", s.endMinute)
                    .put("daysMask", s.daysMask).put("appPolicies", s.appPolicies).put("sortOrder", s.sortOrder))
            }
        })
        .put("habitChains", JSONArray().apply {
            chains.forEach { c ->
                put(JSONObject().put("id", c.id).put("name", c.name).put("iconKey", c.iconKey)
                    .put("colorIndex", c.colorIndex).put("habitIdsCsv", c.habitIdsCsv).put("period", c.period))
            }
        })
        .put("distractionJournal", JSONArray().apply {
            journal.forEach { j ->
                put(JSONObject().put("id", j.id).put("text", j.text).put("sessionLabel", j.sessionLabel)
                    .put("resolved", j.resolved).put("timestamp", j.timestamp))
            }
        })
        .put("reflections", JSONArray().apply {
            reflections.forEach { r ->
                put(JSONObject().put("dateKey", r.dateKey).put("wins", r.wins)
                    .put("distractions", r.distractions).put("mood", r.mood).put("updatedAt", r.updatedAt))
            }
        })
        .put("ledger", JSONArray().apply {
            ledger.forEach { e ->
                put(JSONObject().put("id", e.id).put("deltaPasses", e.deltaPasses)
                    .put("durationMinutes", e.durationMinutes).put("reason", e.reason).put("timestamp", e.timestamp))
            }
        })
        .put("rules", JSONArray().apply {
            rules.forEach { r ->
                put(JSONObject().put("packageName", r.packageName).put("appName", r.appName)
                    .put("frictionTier", r.frictionTier.name).put("isSocialTracked", r.isSocialTracked)
                    .put("category", r.category).put("hasTierOverride", r.hasTierOverride)
                    .put("customAdaptive", r.customAdaptive))
            }
        })
        .put("impulses", JSONArray().apply {
            impulses.forEach { i ->
                put(JSONObject().put("id", i.id).put("type", i.type.name)
                    .put("packageName", i.packageName ?: JSONObject.NULL).put("timestamp", i.timestamp))
            }
        })
    return root.toString()
}

fun parseBackupJson(jsonText: String): BackupSnapshot {
    val root = JSONObject(jsonText)
    val formatVersion = root.getInt("formatVersion")
    require(formatVersion in 1..BACKUP_FORMAT_VERSION.toInt()) { "Unsupported backup version" }

    val groupsArr = root.optJSONArray("groups") ?: JSONArray()
    val groups = (0 until groupsArr.length()).map { idx ->
        val o = groupsArr.getJSONObject(idx)
        RewardGroup(
            id = o.getLong("id"), name = o.getString("name"),
            iconKey = o.optString("iconKey", "check"), colorIndex = o.optInt("colorIndex", 0),
            requiredCount = o.optInt("requiredCount", 2), requireAll = o.optInt("requireAll", 0),
            rewardMinutes = o.optInt("rewardMinutes", 15), daysMask = o.optInt("daysMask", 127)
        )
    }

    val habitsArr = root.optJSONArray("habits") ?: JSONArray()
    val habits = (0 until habitsArr.length()).map { idx ->
        val o = habitsArr.getJSONObject(idx)
        Habit(
            id = o.getLong("id"), title = o.getString("title"),
            category = Category.valueOf(o.getString("category")),
            targetValue = o.getInt("targetValue"), currentValue = o.optInt("currentValue", 0),
            targetPackageName = if (o.isNull("targetPackageName")) null else o.optString("targetPackageName"),
            rewardMinutes = o.optInt("rewardMinutes", 15),
            ruleGroupId = if (o.isNull("ruleGroupId")) null else o.optLong("ruleGroupId"),
            isCompletedToday = o.optBoolean("isCompletedToday", false),
            lastSyncedAt = o.optLong("lastSyncedAt", 0L),
            iconKey = o.optString("iconKey", "check"), colorIndex = o.optInt("colorIndex", 0),
            sortOrder = o.optInt("sortOrder", idx), daysMask = o.optInt("daysMask", 127),
            nfcTagId = o.optString("nfcTagId", "")
        )
    }

    val remArr = root.optJSONArray("reminders") ?: JSONArray()
    val reminders = (0 until remArr.length()).map { idx ->
        val o = remArr.getJSONObject(idx)
        HabitReminder(
            id = o.getLong("id"), habitId = o.getLong("habitId"),
            minuteOfDay = o.getInt("minuteOfDay"), daysMask = o.optInt("daysMask", 127),
            enabled = o.optInt("enabled", 1), skippedDateKey = o.optString("skippedDateKey", ""),
            snoozedUntil = o.optLong("snoozedUntil", 0L)
        )
    }

    val compArr = root.optJSONArray("completions") ?: JSONArray()
    val completions = (0 until compArr.length()).map { idx ->
        val o = compArr.getJSONObject(idx)
        HabitCompletion(o.getLong("habitId"), o.getString("dateKey"), o.getLong("completedAt"))
    }

    val focusArr = root.optJSONArray("focusSessions") ?: JSONArray()
    val focusSessions = (0 until focusArr.length()).map { idx ->
        val o = focusArr.getJSONObject(idx)
        FocusSession(
            id = o.getLong("id"), sessionKey = o.getString("sessionKey"),
            label = o.getString("label"), mode = o.getString("mode"),
            plannedMinutes = o.getInt("plannedMinutes"), completedMinutes = o.getInt("completedMinutes"),
            cyclesCompleted = o.optInt("cyclesCompleted", 1), totalCycles = o.optInt("totalCycles", 1),
            rewardMinutes = o.optInt("rewardMinutes", 0), startedAt = o.getLong("startedAt"),
            endedAt = o.getLong("endedAt"), dateKey = o.getString("dateKey"),
            completed = o.optBoolean("completed", true),
            subjectId = o.optLong("subjectId", 0L),
            note = o.optString("note", "")
        )
    }

    val subjectsArr = root.optJSONArray("subjects") ?: JSONArray()
    val subjects = (0 until subjectsArr.length()).map { idx ->
        val o = subjectsArr.getJSONObject(idx)
        StudySubject(
            id = o.getLong("id"), name = o.getString("name"),
            iconKey = o.optString("iconKey", "book"), colorIndex = o.optInt("colorIndex", 0),
            dailyGoalMinutes = o.optInt("dailyGoalMinutes", 30),
            weeklyGoalMinutes = o.optInt("weeklyGoalMinutes", 180),
            createdAt = o.optLong("createdAt", 0L)
        )
    }

    val budgetsArr = root.optJSONArray("appBudgets") ?: JSONArray()
    val budgets = (0 until budgetsArr.length()).map { idx ->
        val o = budgetsArr.getJSONObject(idx)
        AppBudget(
            packageName = o.getString("packageName"),
            dailyWeekdayMin = o.optInt("dailyWeekdayMin", 0),
            dailyWeekendMin = o.optInt("dailyWeekendMin", 0),
            weeklyMin = o.optInt("weeklyMin", 0),
            remindEnabled = o.optInt("remindEnabled", 1)
        )
    }

    val intentArr = root.optJSONArray("intentionsLog") ?: JSONArray()
    val intentions = (0 until intentArr.length()).map { idx ->
        val o = intentArr.getJSONObject(idx)
        IntentionEntry(
            id = o.getLong("id"), packageName = o.getString("packageName"),
            appName = o.getString("appName"), reason = o.getString("reason"),
            plannedMinutes = o.optInt("plannedMinutes", 0), timestamp = o.getLong("timestamp")
        )
    }

    val spacesArr = root.optJSONArray("focusSpaces") ?: JSONArray()
    val spaces = (0 until spacesArr.length()).map { idx ->
        val o = spacesArr.getJSONObject(idx)
        FocusSpace(
            id = o.getLong("id"), name = o.getString("name"),
            iconKey = o.optString("iconKey", "book"), colorIndex = o.optInt("colorIndex", 0),
            focusMinutes = o.optInt("focusMinutes", 50),
            sentenceGateEnabled = o.optInt("sentenceGateEnabled", 1),
            scheduleEnabled = o.optInt("scheduleEnabled", 0),
            startMinute = o.optInt("startMinute", 960), endMinute = o.optInt("endMinute", 1200),
            daysMask = o.optInt("daysMask", 127), appPolicies = o.optString("appPolicies", ""),
            sortOrder = o.optInt("sortOrder", idx)
        )
    }

    val chainsArr = root.optJSONArray("habitChains") ?: JSONArray()
    val chains = (0 until chainsArr.length()).map { idx ->
        val o = chainsArr.getJSONObject(idx)
        HabitChain(
            id = o.getLong("id"), name = o.getString("name"),
            iconKey = o.optString("iconKey", "sun"), colorIndex = o.optInt("colorIndex", 0),
            habitIdsCsv = o.optString("habitIdsCsv", ""), period = o.optString("period", "MORNING")
        )
    }

    val jArr = root.optJSONArray("distractionJournal") ?: JSONArray()
    val journal = (0 until jArr.length()).map { idx ->
        val o = jArr.getJSONObject(idx)
        DistractionThought(
            id = o.getLong("id"), text = o.getString("text"),
            sessionLabel = o.optString("sessionLabel", ""),
            resolved = o.optInt("resolved", 0), timestamp = o.getLong("timestamp")
        )
    }

    val rArr = root.optJSONArray("reflections") ?: JSONArray()
    val reflections = (0 until rArr.length()).map { idx ->
        val o = rArr.getJSONObject(idx)
        DailyReflection(
            dateKey = o.getString("dateKey"), wins = o.optString("wins", ""),
            distractions = o.optString("distractions", ""), mood = o.optInt("mood", 2),
            updatedAt = o.optLong("updatedAt", 0L)
        )
    }

    val ledgerArr = root.optJSONArray("ledger") ?: JSONArray()
    val ledger = (0 until ledgerArr.length()).map { idx ->
        val o = ledgerArr.getJSONObject(idx)
        Entry(
            id = o.getLong("id"), deltaPasses = o.getInt("deltaPasses"),
            durationMinutes = o.getInt("durationMinutes"), reason = o.getString("reason"),
            timestamp = o.getLong("timestamp")
        )
    }

    val rulesArr = root.optJSONArray("rules") ?: JSONArray()
    val rules = (0 until rulesArr.length()).map { idx ->
        val o = rulesArr.getJSONObject(idx)
        Rule(
            packageName = o.getString("packageName"), appName = o.getString("appName"),
            frictionTier = Tier.valueOf(o.getString("frictionTier")),
            isSocialTracked = o.optBoolean("isSocialTracked", false),
            activePassExpiresAt = 0L, wallExpiry = 0L, bootCount = -1,
            category = o.optString("category", "NONE"),
            hasTierOverride = o.optBoolean("hasTierOverride", false),
            customAdaptive = o.optString("customAdaptive", "")
        )
    }

    val impArr = root.optJSONArray("impulses") ?: JSONArray()
    val impulses = (0 until impArr.length()).map { idx ->
        val o = impArr.getJSONObject(idx)
        Impulse(
            id = o.getLong("id"), type = EventType.valueOf(o.getString("type")),
            packageName = if (o.isNull("packageName")) null else o.optString("packageName"),
            timestamp = o.getLong("timestamp")
        )
    }

    return BackupSnapshot(
        formatVersion = formatVersion,
        appVersion = root.optString("appVersion", "unknown"),
        createdAt = root.optLong("createdAt", 0L),
        includesImpulses = root.optBoolean("includesImpulses", false),
        habits = habits, groups = groups, reminders = reminders, completions = completions,
        focusSessions = focusSessions, ledger = ledger, rules = rules, impulses = impulses,
        subjects = subjects, budgets = budgets, intentions = intentions,
        spaces = spaces, chains = chains, journal = journal, reflections = reflections,
        portableExtra = root.optJSONObject("preferences") ?: JSONObject(),
        paused = root.optBoolean("paused", false)
    )
}
