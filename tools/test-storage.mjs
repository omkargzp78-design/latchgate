import { DatabaseSync } from 'node:sqlite'
import { existsSync, readFileSync } from 'node:fs'
import assert from 'node:assert/strict'

const read = path => readFileSync(new URL('../app/' + path, import.meta.url), 'utf8')
const v1 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/1.json')).database
const v2 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/2.json')).database
const v3 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/3.json')).database
const kotlin = read('src/main/java/com/omkar/latchgate/Database.kt')

function extractMigration(name) {
    const re = new RegExp(`val ${name}[\\s\\S]*?override fun migrate[\\s\\S]*?\\{([\\s\\S]*?)\\n    \\}`)
    const match = kotlin.match(re)
    assert.ok(match, `${name} not found in Database.kt`)
    return [...match[1].matchAll(/db\.execSQL\("([^"]+)"\)/g)].map(m => m[1])
}

const mig12 = extractMigration('MIGRATION_1_2')
const mig23 = extractMigration('MIGRATION_2_3')
const mig34 = extractMigration('MIGRATION_3_4')
assert.equal(mig12.length, 7)
assert.equal(mig23.length, 7)
assert.equal(mig34.length, 5)

function createFromSchema(schema) {
    const conn = new DatabaseSync(':memory:')
    for (const entity of schema.entities) {
        for (const item of [entity, ...(entity.indices ?? [])]) {
            conn.exec(item.createSql.replaceAll('${TABLE_NAME}', entity.tableName))
        }
    }
    return conn
}

function shape(conn, table) {
    return conn.prepare(`PRAGMA table_info(${table})`).all()
        .map(c => ({ name: c.name, type: c.type, notnull: c.notnull, dflt_value: c.dflt_value, pk: c.pk }))
}
function indexes(conn, table) {
    return conn.prepare(`PRAGMA index_list(${table})`).all()
        .filter(i => i.origin === 'c').map(i => i.name).sort()
}

// 1. Full v1 (Beta 4) -> v2 -> v3 -> v4 migration chain with legacy group 1 habits.
const db = createFromSchema(v1)
db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(1,'Reading','MANUAL',1,1,10,NULL,1,100),(2,'Walk','HEALTH',1,0,15,1,0,0),(3,'Journal','MANUAL',1,1,15,1,1,100)")
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(1,30,'focus',100),(1,10,'habit/1/100',101),(1,15,'group/100',102)")
db.exec("INSERT INTO app_rules(packageName,appName,frictionTier,isSocialTracked,activePassExpiresAt,wallExpiry,bootCount) VALUES('example.app','Example','SENTENCE_ONLY',1,0,0,-1)")
db.exec("INSERT INTO impulse_events(type,timestamp) VALUES('PHONE_UNLOCK',99),('SOCIAL_BAILED',100)")
for (const sql of [...mig12, ...mig23, ...mig34]) db.exec(sql)

assert.equal(db.prepare('SELECT COUNT(*) AS n FROM habit_completions').get().n, 0)
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM focus_sessions').get().n, 0)
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM habit_reminders').get().n, 0)
const legacyGroup = db.prepare('SELECT id,name,requiredCount,requireAll,rewardMinutes,daysMask FROM reward_groups WHERE id=1').get()
assert.deepEqual({ ...legacyGroup }, { id: 1, name: 'Daily group', requiredCount: 2, requireAll: 0, rewardMinutes: 15, daysMask: 127 })
assert.equal(db.prepare('SELECT nfcTagId FROM habits WHERE id=1').get().nfcTagId, '')

// 2. Direct v2 (Beta 5) -> v3 -> v4 and v3 (Beta 6) -> v4 match identically.
const allTables = ['habits', 'reward_groups', 'habit_reminders', 'habit_completions', 'focus_sessions', 'token_ledger', 'app_rules', 'impulse_events']
const dbFromV2 = createFromSchema(v2)
for (const sql of [...mig23, ...mig34]) dbFromV2.exec(sql)
for (const table of allTables) {
    assert.deepEqual(shape(db, table), shape(dbFromV2, table), `v1->v4 vs v2->v4 mismatch on ${table}`)
    assert.deepEqual(indexes(db, table), indexes(dbFromV2, table), `v2->v4 index mismatch on ${table}`)
}
// When no habit has ruleGroupId=1, reward_groups stays empty (zero fabricated groups).
assert.equal(dbFromV2.prepare('SELECT COUNT(*) AS n FROM reward_groups').get().n, 0)
dbFromV2.close()

const dbFromV3 = createFromSchema(v3)
dbFromV3.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt,iconKey,colorIndex,sortOrder,daysMask) VALUES(1,'Study','MANUAL',1,0,15,1,0,0,'book',0,0,127)")
for (const sql of mig34) dbFromV3.exec(sql)
for (const table of allTables) {
    assert.deepEqual(shape(db, table), shape(dbFromV3, table), `v1->v4 vs v3->v4 mismatch on ${table}`)
    assert.deepEqual(indexes(db, table), indexes(dbFromV3, table), `v3->v4 index mismatch on ${table}`)
}
assert.equal(dbFromV3.prepare('SELECT COUNT(*) AS n FROM reward_groups').get().n, 1)
dbFromV3.close()

// 3. Compare migrated v4 DB against Room-exported 4.json when present (generated on CI).
const v4Path = new URL('../app/schemas/com.omkar.latchgate.GateDatabase/4.json', import.meta.url)
if (existsSync(v4Path)) {
    const v4 = JSON.parse(readFileSync(v4Path, 'utf8')).database
    assert.equal(v4.version, 4)
    assert.equal(v4.entities.length, 8)
    const fresh = createFromSchema(v4)
    for (const entity of v4.entities) {
        assert.deepEqual(shape(db, entity.tableName), shape(fresh, entity.tableName), `4.json schema mismatch for ${entity.tableName}`)
        assert.deepEqual(indexes(db, entity.tableName), indexes(fresh, entity.tableName), `4.json index mismatch for ${entity.tableName}`)
    }
    fresh.close()
    console.log('Verified migrated v1->v2->v3->v4, v2->v3->v4 and v3->v4 match Room-exported 4.json exactly.')
}

// 4. Execute actual Room DAO @Query SQL against migrated v4 DB.
const queries = new Map([...kotlin.matchAll(/@Query\("([^"]+)"\)\s+(?:suspend )?fun (\w+)/g)]
    .map(([, sql, name]) => [name, db.prepare(sql)]))
const scalar = name => Object.values(queries.get(name).get())[0]

assert.equal(scalar('passes'), 3)
assert.equal(scalar('minutes'), 55)
assert.equal(scalar('nextPass'), 10)
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(-1,10,'pass',103)")
assert.equal(scalar('nextPass'), 15)
assert.equal(scalar('nextSortOrder'), 4)

// NFC tag lookup
queries.get('setNfcTag').run({ id: 1, tagHash: 'abcdef1234567890abcdef1234567890' })
assert.equal(queries.get('habitByNfcTag').get({ tagHash: 'abcdef1234567890abcdef1234567890' }).id, 1)
assert.equal(queries.get('habitByNfcTag').get({ tagHash: 'missing' }), undefined)

// Reminders CRUD
db.exec("INSERT INTO habit_reminders(habitId,minuteOfDay,daysMask,enabled,skippedDateKey,snoozedUntil) VALUES(1,540,127,1,'',0)")
assert.equal(queries.get('allReminders').all().length, 1)
queries.get('skipReminder').run({ id: 1, dateKey: '2026-12-28' })
queries.get('snoozeReminder').run({ id: 1, until: 999999 })
assert.equal(queries.get('reminderById').get({ id: 1 }).skippedDateKey, '2026-12-28')
assert.equal(queries.get('reminderById').get({ id: 1 }).snoozedUntil, 999999)
queries.get('removeRemindersForHabit').run({ habitId: 1 })
assert.equal(queries.get('allReminders').all().length, 0)

// Multiple reward groups detach check
db.exec("INSERT INTO reward_groups(id,name,iconKey,colorIndex,requiredCount,requireAll,rewardMinutes,daysMask) VALUES(2,'Fitness','run',3,2,1,20,31)")
assert.equal(queries.get('allRewardGroups').all().length, 2)
queries.get('detachGroup').run({ groupId: 1 })
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM habits WHERE ruleGroupId=1').get().n, 0)
queries.get('removeGroup').run({ id: 1 })
assert.equal(queries.get('allRewardGroups').all().length, 1)

// Retention pruning & selective clearing preserve token_ledger!
db.exec("INSERT INTO focus_sessions(sessionKey,label,mode,plannedMinutes,completedMinutes,cyclesCompleted,totalCycles,rewardMinutes,startedAt,endedAt,dateKey,completed) VALUES('f1','Old','QUICK',25,25,1,1,15,10,20,'2026-01-01',1),('f2','New','QUICK',25,25,1,1,15,100,200,'2026-12-28',1)")
assert.equal(scalar('countFocusSessions'), 2)
queries.get('pruneFocusBefore').run({ beforeDate: '2026-12-01' })
assert.equal(scalar('countFocusSessions'), 1)
assert.equal(scalar('countImpulses'), 2)
queries.get('pruneImpulsesBefore').run({ beforeMs: 100 })
assert.equal(scalar('countImpulses'), 1)
queries.get('clearAllImpulses').run()
queries.get('clearAllFocusSessions').run()
assert.equal(scalar('countImpulses'), 0)
assert.equal(scalar('countFocusSessions'), 0)
// Ledger balance & reward dedup intact after selective clearing!
assert.equal(scalar('passes'), 2)
assert.equal(Object.values(queries.get('rewarded').get({ reason: 'habit/1/100' }))[0], 1)

// Midnight reset & habit_completions clearing
db.exec("INSERT OR IGNORE INTO habit_completions(habitId,dateKey,completedAt) VALUES(1,'2026-12-27',1000),(1,'2026-12-28',2000)")
queries.get('clearHabitHistory').run({ habitId: 1 })
assert.equal(scalar('countCompletions'), 0)

db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(4,'Edge','MANUAL',1,0,15,NULL,1,50)")
queries.get('reset').run({ day: 100 })
const afterReset = db.prepare('SELECT id,currentValue,isCompletedToday FROM habits ORDER BY id').all().map(r => ({ ...r }))
assert.deepEqual(afterReset, [
    { id: 1, currentValue: 1, isCompletedToday: 1 },
    { id: 2, currentValue: 0, isCompletedToday: 0 },
    { id: 3, currentValue: 1, isCompletedToday: 1 },
    { id: 4, currentValue: 0, isCompletedToday: 0 }
])
db.close()
console.log('Passed Phase 7 v1->v2->v3->v4, v2->v3->v4, v3->v4 migration, groups, reminders, NFC, retention, selective clear and ledger preservation checks.')
