package com.omkar.latchgate

import androidx.room.*
import kotlinx.coroutines.flow.Flow

enum class Category { FOCUS_TIMER, GOOD_APP, HEALTH, DEV_CUSTOM, MANUAL }
enum class Tier { HABIT_AND_GATE, SENTENCE_ONLY, SPEED_BUMP_3S, FREE }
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
    val lastSyncedAt: Long = 0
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
    val bootCount: Int = -1
)

@Entity(tableName = "impulse_events", indices = [Index("timestamp")])
data class Impulse(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: EventType,
    val packageName: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface GateDao {
    @Query("SELECT * FROM habits ORDER BY id") fun habits(): Flow<List<Habit>>
    @Query("SELECT * FROM app_rules ORDER BY appName") fun rules(): Flow<List<Rule>>
    @Query("SELECT * FROM impulse_events WHERE timestamp >= :since ORDER BY timestamp")
    fun events(since: Long): Flow<List<Impulse>>
    @Query("SELECT COALESCE(SUM(deltaPasses),0) FROM token_ledger") fun passes(): Flow<Int>
    @Query("SELECT COALESCE(SUM(deltaPasses * durationMinutes),0) FROM token_ledger")
    fun minutes(): Flow<Int>
    @Query("SELECT * FROM habits WHERE id=:id") suspend fun byId(id: Long): Habit?
    @Query("SELECT * FROM app_rules WHERE packageName=:pkg") suspend fun rule(pkg: String): Rule?
    @Query("SELECT * FROM token_ledger ORDER BY timestamp DESC") fun ledger(): Flow<List<Entry>>
    @Query("SELECT EXISTS(SELECT 1 FROM token_ledger WHERE reason=:reason)") suspend fun rewarded(reason: String): Boolean
    @Query("DELETE FROM habits WHERE id=:id") suspend fun remove(id: Long)
    @Query("UPDATE habits SET currentValue=0, isCompletedToday=0 WHERE lastSyncedAt < :day AND currentValue>0")
    suspend fun reset(day: Long)
    @Query("SELECT * FROM habits WHERE ruleGroupId=1 AND isCompletedToday=1 AND lastSyncedAt>=:day")
    suspend fun grouped(day: Long): List<Habit>
    @Query("SELECT durationMinutes FROM token_ledger GROUP BY durationMinutes HAVING SUM(deltaPasses)>0 ORDER BY durationMinutes LIMIT 1")
    suspend fun nextPass(): Int?
    @Transaction
    suspend fun advance(id: Long, auto: Int?, day: Long): Boolean {
        val h = byId(id) ?: return false
        val previous = if (h.lastSyncedAt < day) 0 else h.currentValue
        val value = (auto ?: (previous + 1)).coerceIn(previous,h.targetValue)
        if (value == previous) return false
        val complete = value == h.targetValue
        save(h.copy(currentValue=value,isCompletedToday=complete,lastSyncedAt=System.currentTimeMillis()))
        if (complete) {
            if (h.ruleGroupId == null) award("habit/$id/$day",h.rewardMinutes)
            else if (grouped(day).size >= 2) award("group/$day",15)
        }
        return complete
    }
    @Transaction
    suspend fun award(reason: String, minutes: Int) {
        if (!rewarded(reason)) append(Entry(deltaPasses=1,durationMinutes=minutes,reason=reason))
    }
    @Transaction
    suspend fun enter(pkg: String, requested: Int?, boot: Int): Boolean {
        val r = rule(pkg) ?: return false
        val minutes = requested ?: nextPass() ?: return false
        if (requested == null) append(Entry(deltaPasses=-1,durationMinutes=minutes,reason="pass"))
        save(r.copy(activePassExpiresAt=android.os.SystemClock.elapsedRealtime()+minutes*60000L,
            wallExpiry=System.currentTimeMillis()+minutes*60000L, bootCount=boot))
        if (r.isSocialTracked) record(Impulse(type=EventType.SOCIAL_OPENED,packageName=pkg))
        return true
    }
    @Transaction
    suspend fun edit(id: Long, changes: Habit) {
        val current=byId(id) ?: return
        // An automatic update may have completed the goal while its editor was open.
        save(if(current.isCompletedToday) current.copy(title=changes.title)
            else current.copy(title=changes.title, targetValue=maxOf(current.currentValue+1,changes.targetValue),
                rewardMinutes=changes.rewardMinutes,ruleGroupId=changes.ruleGroupId))
    }
    @Upsert suspend fun save(habit: Habit)
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun ensure(rule: Rule)
    @Upsert suspend fun save(rule: Rule)
    @Insert suspend fun record(event: Impulse)
    @Insert suspend fun append(entry: Entry)
}

@Database(entities = [Habit::class, Entry::class, Rule::class, Impulse::class], version = 1)
abstract class GateDatabase : RoomDatabase() {
    abstract fun dao(): GateDao
}
