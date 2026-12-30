package com.omkar.latchgate

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class Category { FOCUS_TIMER, GOOD_APP, HEALTH, DEV_CUSTOM, MANUAL }
// Always append new values to preserve existing persisted enum names and order.
enum class Tier { HABIT_AND_GATE, SENTENCE_ONLY, SPEED_BUMP_3S, FREE, ADAPTIVE }
enum class EventType { PHONE_UNLOCK, SHORT_FORM_BLOCKED, SOCIAL_INTERCEPTED, SOCIAL_BAILED, SOCIAL_OPENED, ADULT_SITE_BLOCKED }

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: Category,
    val targetValue: Int,
    val currentValue: Int = 0,
    val targetPackageName: String? = null,
    val rewardMinutes: Int = 15,
    val ruleGroupId: Long? = null,
    val isCompletedToday: Boolean = false,
    val lastSyncedAt: Long = 0,
    @ColumnInfo(defaultValue = "'check'") val iconKey: String = "check",
    @ColumnInfo(defaultValue = "0") val colorIndex: Int = 0,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "127") val daysMask: Int = 127,
    @ColumnInfo(defaultValue = "''") val nfcTagId: String = ""
)

@Entity(tableName = "reward_groups")
data class RewardGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "'check'") val iconKey: String = "check",
    @ColumnInfo(defaultValue = "0") val colorIndex: Int = 0,
    @ColumnInfo(defaultValue = "2") val requiredCount: Int = 2,
    @ColumnInfo(defaultValue = "0") val requireAll: Int = 0,
    @ColumnInfo(defaultValue = "15") val rewardMinutes: Int = 15,
    @ColumnInfo(defaultValue = "127") val daysMask: Int = 127
)

@Entity(
    tableName = "habit_reminders",
    indices = [Index("habitId")]
)
data class HabitReminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val minuteOfDay: Int,
    @ColumnInfo(defaultValue = "127") val daysMask: Int = 127,
    @ColumnInfo(defaultValue = "1") val enabled: Int = 1,
    @ColumnInfo(defaultValue = "''") val skippedDateKey: String = "",
    @ColumnInfo(defaultValue = "0") val snoozedUntil: Long = 0
)

@Entity(
    tableName = "habit_completions",
    primaryKeys = ["habitId", "dateKey"],
    indices = [Index("dateKey")]
)
data class HabitCompletion(
    val habitId: Long,
    val dateKey: String,
    val completedAt: Long
)

@Entity(
    tableName = "focus_sessions",
    indices = [
        Index("startedAt"),
        Index("dateKey"),
        Index(value = ["sessionKey"], unique = true)
    ]
)
data class FocusSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionKey: String,
    val label: String,
    val mode: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val cyclesCompleted: Int,
    val totalCycles: Int,
    val rewardMinutes: Int,
    val startedAt: Long,
    val endedAt: Long,
    val dateKey: String,
    val completed: Boolean,
    @ColumnInfo(defaultValue = "0") val subjectId: Long = 0,
    @ColumnInfo(defaultValue = "''") val note: String = ""
)

@Entity(tableName = "study_subjects")
data class StudySubject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "'book'") val iconKey: String = "book",
    @ColumnInfo(defaultValue = "0") val colorIndex: Int = 0,
    @ColumnInfo(defaultValue = "30") val dailyGoalMinutes: Int = 30,
    @ColumnInfo(defaultValue = "180") val weeklyGoalMinutes: Int = 180,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0
)

@Entity(tableName = "app_budgets")
data class AppBudget(
    @PrimaryKey val packageName: String,
    @ColumnInfo(defaultValue = "0") val dailyWeekdayMin: Int = 0,
    @ColumnInfo(defaultValue = "0") val dailyWeekendMin: Int = 0,
    @ColumnInfo(defaultValue = "0") val weeklyMin: Int = 0,
    @ColumnInfo(defaultValue = "1") val remindEnabled: Int = 1
)

@Entity(tableName = "intentions_log", indices = [Index("timestamp")])
data class IntentionEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val reason: String,
    @ColumnInfo(defaultValue = "0") val plannedMinutes: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_spaces")
data class FocusSpace(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "'book'") val iconKey: String = "book",
    @ColumnInfo(defaultValue = "0") val colorIndex: Int = 0,
    @ColumnInfo(defaultValue = "50") val focusMinutes: Int = 50,
    @ColumnInfo(defaultValue = "1") val sentenceGateEnabled: Int = 1,
    @ColumnInfo(defaultValue = "0") val scheduleEnabled: Int = 0,
    @ColumnInfo(defaultValue = "960") val startMinute: Int = 960,
    @ColumnInfo(defaultValue = "1200") val endMinute: Int = 1200,
    @ColumnInfo(defaultValue = "127") val daysMask: Int = 127,
    @ColumnInfo(defaultValue = "''") val appPolicies: String = "",
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0
)

@Entity(tableName = "habit_chains")
data class HabitChain(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "'sun'") val iconKey: String = "sun",
    @ColumnInfo(defaultValue = "0") val colorIndex: Int = 0,
    @ColumnInfo(defaultValue = "''") val habitIdsCsv: String = "",
    @ColumnInfo(defaultValue = "'MORNING'") val period: String = "MORNING"
)

@Entity(tableName = "distraction_journal", indices = [Index("timestamp")])
data class DistractionThought(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @ColumnInfo(defaultValue = "''") val sessionLabel: String = "",
    @ColumnInfo(defaultValue = "0") val resolved: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_reflections")
data class DailyReflection(
    @PrimaryKey val dateKey: String,
    @ColumnInfo(defaultValue = "''") val wins: String = "",
    @ColumnInfo(defaultValue = "''") val distractions: String = "",
    @ColumnInfo(defaultValue = "2") val mood: Int = 2,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "token_ledger")
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deltaPasses: Int,
    val durationMinutes: Int,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

private val socialDefaults = setOf(
    "com.instagram.android", "com.reddit.frontpage", "com.twitter", "com.snapchat.android",
    "com.facebook.katana", "com.instagram.barcelona", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill"
)

@Entity(tableName = "app_rules")
data class Rule(
    @PrimaryKey val packageName: String,
    val appName: String,
    val frictionTier: Tier = Tier.FREE,
    val isSocialTracked: Boolean = packageName in socialDefaults,
    val activePassExpiresAt: Long = 0,
    val wallExpiry: Long = 0,
    val bootCount: Int = -1,
    @ColumnInfo(defaultValue = "'NONE'") val category: String = "NONE",
    @ColumnInfo(defaultValue = "0") val hasTierOverride: Boolean = false,
    @ColumnInfo(defaultValue = "''") val customAdaptive: String = ""
)

@Entity(tableName = "impulse_events", indices = [Index("timestamp")])
data class Impulse(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: EventType,
    val packageName: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `iconKey` TEXT NOT NULL DEFAULT 'check'")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `colorIndex` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `daysMask` INTEGER NOT NULL DEFAULT 127")
        db.execSQL("UPDATE `habits` SET `sortOrder` = `id`")
        db.execSQL("CREATE TABLE IF NOT EXISTS `habit_completions` (`habitId` INTEGER NOT NULL, `dateKey` TEXT NOT NULL, `completedAt` INTEGER NOT NULL, PRIMARY KEY(`habitId`, `dateKey`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_habit_completions_dateKey` ON `habit_completions` (`dateKey`)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `app_rules` ADD COLUMN `category` TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE `app_rules` ADD COLUMN `hasTierOverride` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `app_rules` ADD COLUMN `customAdaptive` TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionKey` TEXT NOT NULL, `label` TEXT NOT NULL, `mode` TEXT NOT NULL, `plannedMinutes` INTEGER NOT NULL, `completedMinutes` INTEGER NOT NULL, `cyclesCompleted` INTEGER NOT NULL, `totalCycles` INTEGER NOT NULL, `rewardMinutes` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER NOT NULL, `dateKey` TEXT NOT NULL, `completed` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_startedAt` ON `focus_sessions` (`startedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_dateKey` ON `focus_sessions` (`dateKey`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_focus_sessions_sessionKey` ON `focus_sessions` (`sessionKey`)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `nfcTagId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE TABLE IF NOT EXISTS `reward_groups` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `iconKey` TEXT NOT NULL DEFAULT 'check', `colorIndex` INTEGER NOT NULL DEFAULT 0, `requiredCount` INTEGER NOT NULL DEFAULT 2, `requireAll` INTEGER NOT NULL DEFAULT 0, `rewardMinutes` INTEGER NOT NULL DEFAULT 15, `daysMask` INTEGER NOT NULL DEFAULT 127)")
        db.execSQL("INSERT OR IGNORE INTO `reward_groups` (`id`, `name`, `iconKey`, `colorIndex`, `requiredCount`, `requireAll`, `rewardMinutes`, `daysMask`) SELECT 1, 'Daily group', 'check', 0, 2, 0, 15, 127 WHERE EXISTS (SELECT 1 FROM `habits` WHERE `ruleGroupId` = 1)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `habit_reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `minuteOfDay` INTEGER NOT NULL, `daysMask` INTEGER NOT NULL DEFAULT 127, `enabled` INTEGER NOT NULL DEFAULT 1, `skippedDateKey` TEXT NOT NULL DEFAULT '', `snoozedUntil` INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_habit_reminders_habitId` ON `habit_reminders` (`habitId`)")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `subjectId` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `note` TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE TABLE IF NOT EXISTS `study_subjects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `iconKey` TEXT NOT NULL DEFAULT 'book', `colorIndex` INTEGER NOT NULL DEFAULT 0, `dailyGoalMinutes` INTEGER NOT NULL DEFAULT 30, `weeklyGoalMinutes` INTEGER NOT NULL DEFAULT 180, `createdAt` INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `app_budgets` (`packageName` TEXT NOT NULL, `dailyWeekdayMin` INTEGER NOT NULL DEFAULT 0, `dailyWeekendMin` INTEGER NOT NULL DEFAULT 0, `weeklyMin` INTEGER NOT NULL DEFAULT 0, `remindEnabled` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`packageName`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `intentions_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `reason` TEXT NOT NULL, `plannedMinutes` INTEGER NOT NULL DEFAULT 0, `timestamp` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_intentions_log_timestamp` ON `intentions_log` (`timestamp`)")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `focus_spaces` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `iconKey` TEXT NOT NULL DEFAULT 'book', `colorIndex` INTEGER NOT NULL DEFAULT 0, `focusMinutes` INTEGER NOT NULL DEFAULT 50, `sentenceGateEnabled` INTEGER NOT NULL DEFAULT 1, `scheduleEnabled` INTEGER NOT NULL DEFAULT 0, `startMinute` INTEGER NOT NULL DEFAULT 960, `endMinute` INTEGER NOT NULL DEFAULT 1200, `daysMask` INTEGER NOT NULL DEFAULT 127, `appPolicies` TEXT NOT NULL DEFAULT '', `sortOrder` INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `habit_chains` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `iconKey` TEXT NOT NULL DEFAULT 'sun', `colorIndex` INTEGER NOT NULL DEFAULT 0, `habitIdsCsv` TEXT NOT NULL DEFAULT '', `period` TEXT NOT NULL DEFAULT 'MORNING')")
        db.execSQL("CREATE TABLE IF NOT EXISTS `distraction_journal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL, `sessionLabel` TEXT NOT NULL DEFAULT '', `resolved` INTEGER NOT NULL DEFAULT 0, `timestamp` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_distraction_journal_timestamp` ON `distraction_journal` (`timestamp`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `daily_reflections` (`dateKey` TEXT NOT NULL, `wins` TEXT NOT NULL DEFAULT '', `distractions` TEXT NOT NULL DEFAULT '', `mood` INTEGER NOT NULL DEFAULT 2, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`dateKey`))")
    }
}

private fun localDateKey(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString()

@Dao
interface GateDao {
    @Query("SELECT * FROM habits ORDER BY sortOrder ASC, id ASC") fun habits(): Flow<List<Habit>>
    @Query("SELECT * FROM habits ORDER BY sortOrder ASC, id ASC") suspend fun allHabits(): List<Habit>
    @Query("SELECT * FROM reward_groups ORDER BY id ASC") fun rewardGroups(): Flow<List<RewardGroup>>
    @Query("SELECT * FROM reward_groups ORDER BY id ASC") suspend fun allRewardGroups(): List<RewardGroup>
    @Query("SELECT * FROM reward_groups WHERE id=:id") suspend fun rewardGroup(id: Long): RewardGroup?
    @Query("SELECT * FROM habit_reminders ORDER BY minuteOfDay ASC, id ASC") fun reminders(): Flow<List<HabitReminder>>
    @Query("SELECT * FROM habit_reminders ORDER BY minuteOfDay ASC, id ASC") suspend fun allReminders(): List<HabitReminder>
    @Query("SELECT * FROM habit_reminders WHERE habitId=:habitId ORDER BY minuteOfDay ASC") suspend fun remindersForHabit(habitId: Long): List<HabitReminder>
    @Query("SELECT * FROM habit_reminders WHERE id=:id") suspend fun reminderById(id: Long): HabitReminder?
    @Query("SELECT * FROM app_rules ORDER BY appName") fun rules(): Flow<List<Rule>>
    @Query("SELECT * FROM app_rules ORDER BY appName") suspend fun allRules(): List<Rule>
    @Query("SELECT * FROM impulse_events WHERE timestamp >= :since ORDER BY timestamp")
    fun events(since: Long): Flow<List<Impulse>>
    @Query("SELECT * FROM impulse_events ORDER BY timestamp ASC") suspend fun allImpulses(): List<Impulse>
    @Query("SELECT COALESCE(SUM(deltaPasses),0) FROM token_ledger") fun passes(): Flow<Int>
    @Query("SELECT COALESCE(SUM(deltaPasses),0) FROM token_ledger") suspend fun passCount(): Int
    @Query("SELECT COALESCE(SUM(deltaPasses * durationMinutes),0) FROM token_ledger")
    fun minutes(): Flow<Int>
    @Query("SELECT COALESCE(SUM(deltaPasses * durationMinutes),0) FROM token_ledger")
    suspend fun minuteCount(): Int
    @Query("SELECT * FROM habits WHERE id=:id") suspend fun byId(id: Long): Habit?
    @Query("SELECT * FROM habits WHERE nfcTagId=:tagHash AND nfcTagId != '' LIMIT 1") suspend fun habitByNfcTag(tagHash: String): Habit?
    @Query("SELECT * FROM app_rules WHERE packageName=:pkg") suspend fun rule(pkg: String): Rule?
    @Query("SELECT * FROM token_ledger ORDER BY timestamp DESC") fun ledger(): Flow<List<Entry>>
    @Query("SELECT * FROM token_ledger ORDER BY timestamp ASC") suspend fun allLedger(): List<Entry>
    @Query("SELECT * FROM token_ledger WHERE deltaPasses > 0 ORDER BY timestamp DESC") suspend fun earnedLedger(): List<Entry>
    @Query("SELECT * FROM habit_completions WHERE dateKey >= :sinceDate ORDER BY dateKey ASC")
    fun completionsSince(sinceDate: String): Flow<List<HabitCompletion>>
    @Query("SELECT * FROM habit_completions WHERE dateKey >= :sinceDate ORDER BY dateKey ASC")
    suspend fun completionsSinceList(sinceDate: String): List<HabitCompletion>
    @Query("SELECT * FROM habit_completions ORDER BY dateKey ASC")
    suspend fun allCompletions(): List<HabitCompletion>
    @Query("SELECT * FROM focus_sessions WHERE dateKey >= :sinceDate ORDER BY endedAt DESC")
    fun focusSessionsSince(sinceDate: String): Flow<List<FocusSession>>
    @Query("SELECT * FROM focus_sessions ORDER BY endedAt DESC")
    suspend fun allFocusSessions(): List<FocusSession>
    @Query("UPDATE focus_sessions SET note=:note WHERE id=:id")
    suspend fun updateFocusNote(id: Long, note: String)
    @Query("SELECT * FROM study_subjects ORDER BY id ASC") fun studySubjects(): Flow<List<StudySubject>>
    @Query("SELECT * FROM study_subjects ORDER BY id ASC") suspend fun allStudySubjects(): List<StudySubject>
    @Upsert suspend fun saveSubject(subject: StudySubject): Long
    @Query("DELETE FROM study_subjects WHERE id=:id") suspend fun removeSubject(id: Long)
    @Query("UPDATE focus_sessions SET subjectId=0 WHERE subjectId=:subjectId") suspend fun detachSubject(subjectId: Long)
    @Query("SELECT * FROM app_budgets ORDER BY packageName ASC") fun appBudgets(): Flow<List<AppBudget>>
    @Query("SELECT * FROM app_budgets ORDER BY packageName ASC") suspend fun allAppBudgets(): List<AppBudget>
    @Query("SELECT * FROM app_budgets WHERE packageName=:pkg") suspend fun budgetFor(pkg: String): AppBudget?
    @Upsert suspend fun saveBudget(budget: AppBudget)
    @Query("DELETE FROM app_budgets WHERE packageName=:pkg") suspend fun removeBudget(pkg: String)
    @Query("SELECT * FROM intentions_log ORDER BY timestamp DESC") fun intentionsLog(): Flow<List<IntentionEntry>>
    @Query("SELECT * FROM intentions_log ORDER BY timestamp DESC") suspend fun allIntentions(): List<IntentionEntry>
    @Query("SELECT * FROM intentions_log WHERE timestamp >= :since ORDER BY timestamp DESC") fun intentionsSince(since: Long): Flow<List<IntentionEntry>>
    @Insert suspend fun recordIntention(entry: IntentionEntry): Long
    @Query("DELETE FROM intentions_log WHERE id=:id") suspend fun removeIntention(id: Long)
    @Query("DELETE FROM intentions_log") suspend fun clearAllIntentions()
    @Query("DELETE FROM intentions_log WHERE timestamp < :beforeMs") suspend fun pruneIntentionsBefore(beforeMs: Long): Int
    @Query("SELECT COUNT(*) FROM intentions_log") suspend fun countIntentions(): Int
    @Query("SELECT * FROM focus_spaces ORDER BY sortOrder ASC, id ASC") fun focusSpaces(): Flow<List<FocusSpace>>
    @Query("SELECT * FROM focus_spaces ORDER BY sortOrder ASC, id ASC") suspend fun allFocusSpaces(): List<FocusSpace>
    @Upsert suspend fun saveSpace(space: FocusSpace): Long
    @Query("DELETE FROM focus_spaces WHERE id=:id") suspend fun removeSpace(id: Long)
    @Query("SELECT * FROM habit_chains ORDER BY id ASC") fun habitChains(): Flow<List<HabitChain>>
    @Query("SELECT * FROM habit_chains ORDER BY id ASC") suspend fun allHabitChains(): List<HabitChain>
    @Upsert suspend fun saveChain(chain: HabitChain): Long
    @Query("DELETE FROM habit_chains WHERE id=:id") suspend fun removeChain(id: Long)
    @Query("SELECT * FROM distraction_journal ORDER BY timestamp DESC") fun distractionJournal(): Flow<List<DistractionThought>>
    @Query("SELECT * FROM distraction_journal ORDER BY timestamp DESC") suspend fun allDistractions(): List<DistractionThought>
    @Insert suspend fun addDistraction(thought: DistractionThought): Long
    @Query("UPDATE distraction_journal SET resolved=:resolved WHERE id=:id") suspend fun setDistractionResolved(id: Long, resolved: Int)
    @Query("DELETE FROM distraction_journal WHERE id=:id") suspend fun removeDistraction(id: Long)
    @Query("DELETE FROM distraction_journal") suspend fun clearDistractions()
    @Query("SELECT * FROM daily_reflections ORDER BY dateKey DESC") fun dailyReflections(): Flow<List<DailyReflection>>
    @Query("SELECT * FROM daily_reflections ORDER BY dateKey DESC") suspend fun allReflections(): List<DailyReflection>
    @Upsert suspend fun saveReflection(reflection: DailyReflection)
    @Query("SELECT EXISTS(SELECT 1 FROM token_ledger WHERE reason=:reason)") suspend fun rewarded(reason: String): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM habit_completions WHERE habitId=:habitId AND dateKey=:dateKey)")
    suspend fun completedOn(habitId: Long, dateKey: String): Boolean
    @Query("DELETE FROM habits WHERE id=:id") suspend fun remove(id: Long)
    @Query("DELETE FROM reward_groups WHERE id=:id") suspend fun removeGroup(id: Long)
    @Query("UPDATE habits SET ruleGroupId=NULL WHERE ruleGroupId=:groupId") suspend fun detachGroup(groupId: Long)
    @Query("DELETE FROM habit_reminders WHERE id=:id") suspend fun removeReminder(id: Long)
    @Query("DELETE FROM habit_reminders WHERE habitId=:habitId") suspend fun removeRemindersForHabit(habitId: Long)
    @Query("UPDATE habit_reminders SET skippedDateKey=:dateKey WHERE id=:id") suspend fun skipReminder(id: Long, dateKey: String)
    @Query("UPDATE habit_reminders SET snoozedUntil=:until WHERE id=:id") suspend fun snoozeReminder(id: Long, until: Long)
    @Query("UPDATE habits SET nfcTagId=:tagHash WHERE id=:id") suspend fun setNfcTag(id: Long, tagHash: String)
    @Query("UPDATE habits SET currentValue=0, isCompletedToday=0 WHERE lastSyncedAt < :day AND (currentValue>0 OR isCompletedToday=1)")
    suspend fun reset(day: Long)
    @Query("UPDATE habits SET sortOrder=:sortOrder WHERE id=:id")
    suspend fun setSortOrder(id: Long, sortOrder: Int)
    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM habits")
    suspend fun nextSortOrder(): Int
    @Query("UPDATE app_rules SET frictionTier=:tier, activePassExpiresAt=0, wallExpiry=0 WHERE packageName=:pkg")
    suspend fun setBulkTier(pkg: String, tier: Tier)
    @Query("UPDATE app_rules SET category='NONE' WHERE category=:categoryId")
    suspend fun clearCategory(categoryId: String)
    @Query("SELECT * FROM habits WHERE ruleGroupId=1 AND isCompletedToday=1 AND lastSyncedAt>=:day")
    suspend fun grouped(day: Long): List<Habit>
    @Query("SELECT * FROM habits WHERE ruleGroupId=:groupId")
    suspend fun groupMembers(groupId: Long): List<Habit>
    @Query("SELECT durationMinutes FROM token_ledger GROUP BY durationMinutes HAVING SUM(deltaPasses)>0 ORDER BY durationMinutes LIMIT 1")
    suspend fun nextPass(): Int?

    // Privacy dashboard counts & selective clearing (token_ledger is preserved for reward dedup & balances).
    @Query("SELECT COUNT(*) FROM impulse_events") suspend fun countImpulses(): Int
    @Query("SELECT COUNT(*) FROM focus_sessions") suspend fun countFocusSessions(): Int
    @Query("SELECT COUNT(*) FROM habit_completions") suspend fun countCompletions(): Int
    @Query("SELECT COUNT(*) FROM app_rules") suspend fun countRules(): Int
    @Query("DELETE FROM impulse_events WHERE timestamp < :beforeMs") suspend fun pruneImpulsesBefore(beforeMs: Long): Int
    @Query("DELETE FROM focus_sessions WHERE dateKey < :beforeDate") suspend fun pruneFocusBefore(beforeDate: String): Int
    @Query("DELETE FROM impulse_events") suspend fun clearAllImpulses()
    @Query("DELETE FROM focus_sessions") suspend fun clearAllFocusSessions()
    @Query("DELETE FROM habit_completions WHERE habitId=:habitId") suspend fun clearHabitHistory(habitId: Long)

    // Restore wipe helpers (only invoked inside atomic replaceAllData transaction).
    @Query("DELETE FROM habits") suspend fun wipeHabits()
    @Query("DELETE FROM reward_groups") suspend fun wipeGroups()
    @Query("DELETE FROM habit_reminders") suspend fun wipeReminders()
    @Query("DELETE FROM habit_completions") suspend fun wipeCompletions()
    @Query("DELETE FROM focus_sessions") suspend fun wipeFocusSessions()
    @Query("DELETE FROM token_ledger") suspend fun wipeLedger()
    @Query("DELETE FROM app_rules") suspend fun wipeRules()
    @Query("DELETE FROM impulse_events") suspend fun wipeImpulses()
    @Query("DELETE FROM study_subjects") suspend fun wipeSubjects()
    @Query("DELETE FROM app_budgets") suspend fun wipeBudgets()
    @Query("DELETE FROM intentions_log") suspend fun wipeIntentions()
    @Query("DELETE FROM focus_spaces") suspend fun wipeSpaces()
    @Query("DELETE FROM habit_chains") suspend fun wipeChains()
    @Query("DELETE FROM distraction_journal") suspend fun wipeJournal()
    @Query("DELETE FROM daily_reflections") suspend fun wipeReflections()

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun recordCompletion(completion: HabitCompletion)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun recordFocusSession(session: FocusSession)
    @Upsert suspend fun saveGroup(group: RewardGroup): Long
    @Upsert suspend fun saveReminder(reminder: HabitReminder): Long
    @Insert suspend fun insertHabit(habit: Habit): Long
    @Upsert suspend fun save(habit: Habit)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun ensure(rule: Rule)
    @Upsert suspend fun save(rule: Rule)
    @Insert suspend fun record(event: Impulse)
    @Insert suspend fun append(entry: Entry)
    @Insert suspend fun insertAllHabits(rows: List<Habit>)
    @Insert suspend fun insertAllGroups(rows: List<RewardGroup>)
    @Insert suspend fun insertAllReminders(rows: List<HabitReminder>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAllCompletions(rows: List<HabitCompletion>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAllFocusSessions(rows: List<FocusSession>)
    @Insert suspend fun insertAllLedger(rows: List<Entry>)
    @Insert suspend fun insertAllRules(rows: List<Rule>)
    @Insert suspend fun insertAllImpulses(rows: List<Impulse>)
    @Insert suspend fun insertAllSubjects(rows: List<StudySubject>)
    @Insert suspend fun insertAllBudgets(rows: List<AppBudget>)
    @Insert suspend fun insertAllIntentions(rows: List<IntentionEntry>)
    @Insert suspend fun insertAllSpaces(rows: List<FocusSpace>)
    @Insert suspend fun insertAllChains(rows: List<HabitChain>)
    @Insert suspend fun insertAllJournal(rows: List<DistractionThought>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllReflections(rows: List<DailyReflection>)

    @Transaction
    suspend fun deleteSubjectAndDetach(subjectId: Long) {
        detachSubject(subjectId)
        removeSubject(subjectId)
    }

    @Transaction
    suspend fun deleteGroupAndDetach(groupId: Long) {
        detachGroup(groupId)
        removeGroup(groupId)
    }

    @Transaction
    suspend fun setGroupMembers(groupId: Long, memberIds: Set<Long>) {
        allHabits().forEach { h ->
            when {
                h.id in memberIds && h.ruleGroupId != groupId -> save(h.copy(ruleGroupId = groupId))
                h.id !in memberIds && h.ruleGroupId == groupId -> save(h.copy(ruleGroupId = null))
            }
        }
    }

    @Transaction
    suspend fun deleteHabitAndReminders(habitId: Long) {
        removeRemindersForHabit(habitId)
        remove(habitId)
    }

    @Transaction
    suspend fun applyBulkCategoryTier(packages: List<String>, tier: Tier) {
        packages.forEach { setBulkTier(it, tier) }
    }

    @Transaction
    suspend fun create(habit: Habit): Long {
        val nextOrder = nextSortOrder()
        return insertHabit(habit.copy(sortOrder = nextOrder))
    }

    @Transaction
    suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setSortOrder(id, index) }
    }

    @Transaction
    suspend fun advance(id: Long, auto: Int?, day: Long): Boolean {
        val h = byId(id) ?: return false
        val previous = if (h.lastSyncedAt < day) 0 else h.currentValue
        val value = (auto ?: (previous + 1)).coerceIn(previous, h.targetValue)
        if (value == previous) return false
        val complete = value == h.targetValue
        val now = System.currentTimeMillis()
        val dateKey = localDateKey(day)
        val today = LocalDate.parse(dateKey)
        save(h.copy(currentValue = value, isCompletedToday = complete, lastSyncedAt = now))
        if (complete) {
            val alreadyDoneToday = completedOn(id, dateKey)
            recordCompletion(HabitCompletion(habitId = id, dateKey = dateKey, completedAt = now))
            val groupId = h.ruleGroupId
            if (groupId == null) {
                if (!alreadyDoneToday) award("habit/$id/$day", h.rewardMinutes)
            } else {
                val group = rewardGroup(groupId)
                val members = groupMembers(groupId)
                val completedIds = members.filter { it.isCompletedToday && it.lastSyncedAt >= day }.map { it.id }.toSet()
                val reqCount = group?.requiredCount ?: 2
                val reqAll = group?.requireAll == 1
                val mask = group?.daysMask ?: ALL_DAYS_MASK
                val reward = group?.rewardMinutes ?: 15
                val progress = evaluateGroupProgress(members.map { it.id }, completedIds, reqCount, reqAll, mask, today)
                if (progress.qualified) {
                    val key = groupRewardKey(groupId, dateKey)
                    val legacyHit = groupId == 1L && rewarded(legacyGroupRewardKey(day))
                    if (!legacyHit) award(key, reward)
                }
            }
        }
        return complete
    }

    @Transaction
    suspend fun award(reason: String, minutes: Int) {
        if (!rewarded(reason)) append(Entry(deltaPasses = 1, durationMinutes = minutes, reason = reason))
    }

    @Transaction
    suspend fun enter(pkg: String, requested: Int?, boot: Int): Boolean {
        val r = rule(pkg) ?: return false
        val minutes = requested ?: nextPass() ?: return false
        if (requested == null) append(Entry(deltaPasses = -1, durationMinutes = minutes, reason = "pass"))
        save(r.copy(activePassExpiresAt = android.os.SystemClock.elapsedRealtime() + minutes * 60000L,
            wallExpiry = System.currentTimeMillis() + minutes * 60000L, bootCount = boot))
        if (r.isSocialTracked) record(Impulse(type = EventType.SOCIAL_OPENED, packageName = pkg))
        return true
    }

    @Transaction
    suspend fun edit(id: Long, changes: Habit) {
        val current = byId(id) ?: return
        val safeDays = if ((changes.daysMask and 127) == 0) current.daysMask else (changes.daysMask and 127)
        save(if (current.isCompletedToday) {
            current.copy(
                title = changes.title,
                iconKey = changes.iconKey,
                colorIndex = changes.colorIndex,
                daysMask = safeDays,
                nfcTagId = changes.nfcTagId
            )
        } else {
            current.copy(
                title = changes.title,
                targetValue = maxOf(current.currentValue + 1, changes.targetValue),
                rewardMinutes = changes.rewardMinutes,
                ruleGroupId = changes.ruleGroupId,
                iconKey = changes.iconKey,
                colorIndex = changes.colorIndex,
                daysMask = safeDays,
                nfcTagId = changes.nfcTagId
            )
        })
    }

    /** Atomic full-database replacement with automatic SQLite rollback on any error. */
    @Transaction
    suspend fun replaceAllData(
        habits: List<Habit>,
        groups: List<RewardGroup>,
        reminders: List<HabitReminder>,
        completions: List<HabitCompletion>,
        focusSessions: List<FocusSession>,
        ledger: List<Entry>,
        rules: List<Rule>,
        impulses: List<Impulse>,
        subjects: List<StudySubject> = emptyList(),
        budgets: List<AppBudget> = emptyList(),
        intentions: List<IntentionEntry> = emptyList(),
        spaces: List<FocusSpace> = emptyList(),
        chains: List<HabitChain> = emptyList(),
        journal: List<DistractionThought> = emptyList(),
        reflections: List<DailyReflection> = emptyList()
    ) {
        wipeHabits()
        wipeGroups()
        wipeReminders()
        wipeCompletions()
        wipeFocusSessions()
        wipeLedger()
        wipeRules()
        wipeImpulses()
        wipeSubjects()
        wipeBudgets()
        wipeIntentions()
        wipeSpaces()
        wipeChains()
        wipeJournal()
        wipeReflections()
        if (groups.isNotEmpty()) insertAllGroups(groups)
        if (habits.isNotEmpty()) insertAllHabits(habits)
        if (reminders.isNotEmpty()) insertAllReminders(reminders)
        if (completions.isNotEmpty()) insertAllCompletions(completions)
        if (subjects.isNotEmpty()) insertAllSubjects(subjects)
        if (focusSessions.isNotEmpty()) insertAllFocusSessions(focusSessions)
        if (ledger.isNotEmpty()) insertAllLedger(ledger)
        if (rules.isNotEmpty()) insertAllRules(rules)
        if (impulses.isNotEmpty()) insertAllImpulses(impulses)
        if (budgets.isNotEmpty()) insertAllBudgets(budgets)
        if (intentions.isNotEmpty()) insertAllIntentions(intentions)
        if (spaces.isNotEmpty()) insertAllSpaces(spaces)
        if (chains.isNotEmpty()) insertAllChains(chains)
        if (journal.isNotEmpty()) insertAllJournal(journal)
        if (reflections.isNotEmpty()) insertAllReflections(reflections)
    }

    @Transaction
    suspend fun backfillVerifiedCompletions() {
        val zone = ZoneId.systemDefault()
        allHabits().forEach { h ->
            if (h.isCompletedToday && h.lastSyncedAt > 0L) {
                val dateKey = Instant.ofEpochMilli(h.lastSyncedAt).atZone(zone).toLocalDate().toString()
                recordCompletion(HabitCompletion(habitId = h.id, dateKey = dateKey, completedAt = h.lastSyncedAt))
            }
        }
        earnedLedger().forEach { entry ->
            if (!entry.reason.startsWith("habit/")) return@forEach
            val parts = entry.reason.split('/')
            val habitId = parts.getOrNull(1)?.toLongOrNull() ?: return@forEach
            val dayMillis = parts.getOrNull(2)?.toLongOrNull() ?: return@forEach
            if (habitId <= 0L || dayMillis <= 0L) return@forEach
            val dateKey = Instant.ofEpochMilli(dayMillis).atZone(zone).toLocalDate().toString()
            recordCompletion(HabitCompletion(habitId = habitId, dateKey = dateKey, completedAt = entry.timestamp))
        }
    }
}

@Database(
    entities = [
        Habit::class, RewardGroup::class, HabitReminder::class, HabitCompletion::class,
        FocusSession::class, StudySubject::class, AppBudget::class, IntentionEntry::class,
        FocusSpace::class, HabitChain::class, DistractionThought::class, DailyReflection::class,
        Entry::class, Rule::class, Impulse::class
    ],
    version = 6,
    exportSchema = true
)
abstract class GateDatabase : RoomDatabase() {
    abstract fun dao(): GateDao
}
