package com.omkar.latchgate

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId

enum class Category { FOCUS_TIMER, GOOD_APP, HEALTH, DEV_CUSTOM, MANUAL }
// Always append new values to preserve existing persisted enum names and order.
enum class Tier { HABIT_AND_GATE, SENTENCE_ONLY, SPEED_BUMP_3S, FREE, ADAPTIVE }
enum class EventType { PHONE_UNLOCK, SHORT_FORM_BLOCKED, SOCIAL_INTERCEPTED, SOCIAL_BAILED, SOCIAL_OPENED }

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
    @ColumnInfo(defaultValue = "127") val daysMask: Int = 127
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
    val completed: Boolean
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

private fun localDateKey(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString()

@Dao
interface GateDao {
    @Query("SELECT * FROM habits ORDER BY sortOrder ASC, id ASC") fun habits(): Flow<List<Habit>>
    @Query("SELECT * FROM habits ORDER BY sortOrder ASC, id ASC") suspend fun allHabits(): List<Habit>
    @Query("SELECT * FROM app_rules ORDER BY appName") fun rules(): Flow<List<Rule>>
    @Query("SELECT * FROM app_rules ORDER BY appName") suspend fun allRules(): List<Rule>
    @Query("SELECT * FROM impulse_events WHERE timestamp >= :since ORDER BY timestamp")
    fun events(since: Long): Flow<List<Impulse>>
    @Query("SELECT COALESCE(SUM(deltaPasses),0) FROM token_ledger") fun passes(): Flow<Int>
    @Query("SELECT COALESCE(SUM(deltaPasses),0) FROM token_ledger") suspend fun passCount(): Int
    @Query("SELECT COALESCE(SUM(deltaPasses * durationMinutes),0) FROM token_ledger")
    fun minutes(): Flow<Int>
    @Query("SELECT COALESCE(SUM(deltaPasses * durationMinutes),0) FROM token_ledger")
    suspend fun minuteCount(): Int
    @Query("SELECT * FROM habits WHERE id=:id") suspend fun byId(id: Long): Habit?
    @Query("SELECT * FROM app_rules WHERE packageName=:pkg") suspend fun rule(pkg: String): Rule?
    @Query("SELECT * FROM token_ledger ORDER BY timestamp DESC") fun ledger(): Flow<List<Entry>>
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
    @Query("SELECT EXISTS(SELECT 1 FROM token_ledger WHERE reason=:reason)") suspend fun rewarded(reason: String): Boolean
    @Query("DELETE FROM habits WHERE id=:id") suspend fun remove(id: Long)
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
    @Query("SELECT durationMinutes FROM token_ledger GROUP BY durationMinutes HAVING SUM(deltaPasses)>0 ORDER BY durationMinutes LIMIT 1")
    suspend fun nextPass(): Int?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun recordCompletion(completion: HabitCompletion)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun recordFocusSession(session: FocusSession)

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
        save(h.copy(currentValue = value, isCompletedToday = complete, lastSyncedAt = now))
        if (complete) {
            recordCompletion(HabitCompletion(habitId = id, dateKey = localDateKey(day), completedAt = now))
            if (h.ruleGroupId == null) award("habit/$id/$day", h.rewardMinutes)
            else if (grouped(day).size >= 2) award("group/$day", 15)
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
        // Visual customization and weekday schedule do not alter today's settled reward.
        save(if (current.isCompletedToday) {
            current.copy(
                title = changes.title,
                iconKey = changes.iconKey,
                colorIndex = changes.colorIndex,
                daysMask = safeDays
            )
        } else {
            current.copy(
                title = changes.title,
                targetValue = maxOf(current.currentValue + 1, changes.targetValue),
                rewardMinutes = changes.rewardMinutes,
                ruleGroupId = changes.ruleGroupId,
                iconKey = changes.iconKey,
                colorIndex = changes.colorIndex,
                daysMask = safeDays
            )
        })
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

    @Insert suspend fun insertHabit(habit: Habit): Long
    @Upsert suspend fun save(habit: Habit)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun ensure(rule: Rule)
    @Upsert suspend fun save(rule: Rule)
    @Insert suspend fun record(event: Impulse)
    @Insert suspend fun append(entry: Entry)
}

@Database(
    entities = [Habit::class, HabitCompletion::class, FocusSession::class, Entry::class, Rule::class, Impulse::class],
    version = 3,
    exportSchema = true
)
abstract class GateDatabase : RoomDatabase() {
    abstract fun dao(): GateDao
}
