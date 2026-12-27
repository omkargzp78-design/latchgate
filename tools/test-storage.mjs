import { DatabaseSync } from 'node:sqlite'
import { existsSync, readFileSync } from 'node:fs'
import assert from 'node:assert/strict'

const read = path => readFileSync(new URL('../app/' + path, import.meta.url), 'utf8')
const v1 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/1.json')).database
const v2 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/2.json')).database
const kotlin = read('src/main/java/com/omkar/latchgate/Database.kt')

function extractMigration(name) {
    const re = new RegExp(`val ${name}[\\s\\S]*?override fun migrate[\\s\\S]*?\\{([\\s\\S]*?)\\n    \\}`)
    const match = kotlin.match(re)
    assert.ok(match, `${name} not found in Database.kt`)
    return [...match[1].matchAll(/db\.execSQL\("([^"]+)"\)/g)].map(m => m[1])
}

const mig12 = extractMigration('MIGRATION_1_2')
const mig23 = extractMigration('MIGRATION_2_3')
assert.equal(mig12.length, 7)
assert.equal(mig23.length, 7)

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

// 1. Test full v1 (Beta 4) -> v2 -> v3 migration chain.
const db = createFromSchema(v1)
db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(1,'Reading','MANUAL',1,1,10,NULL,1,100),(2,'Walk','HEALTH',1,0,15,1,0,0),(3,'Journal','MANUAL',1,1,15,1,1,100)")
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(1,30,'focus',100),(1,10,'habit/1/100',101),(1,15,'group/100',102)")
db.exec("INSERT INTO app_rules(packageName,appName,frictionTier,isSocialTracked,activePassExpiresAt,wallExpiry,bootCount) VALUES('example.app','Example','SENTENCE_ONLY',1,0,0,-1)")
db.exec("INSERT INTO impulse_events(type,timestamp) VALUES('PHONE_UNLOCK',99),('SOCIAL_BAILED',100)")
for (const sql of [...mig12, ...mig23]) db.exec(sql)

// Verify zero fabricated history rows created by migrations.
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM habit_completions').get().n, 0)
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM focus_sessions').get().n, 0)
const migratedRule = db.prepare("SELECT packageName,frictionTier,category,hasTierOverride,customAdaptive FROM app_rules WHERE packageName='example.app'").get()
assert.equal(migratedRule.category, 'NONE')
assert.equal(migratedRule.hasTierOverride, 0)
assert.equal(migratedRule.customAdaptive, '')

// 2. Test direct v2 (Beta 5) -> v3 migration matches v1 -> v2 -> v3 schema identically.
const dbFromV2 = createFromSchema(v2)
dbFromV2.exec("INSERT INTO app_rules(packageName,appName,frictionTier,isSocialTracked,activePassExpiresAt,wallExpiry,bootCount) VALUES('com.instagram.android','Instagram','HABIT_AND_GATE',1,0,0,-1)")
for (const sql of mig23) dbFromV2.exec(sql)
for (const table of ['habits', 'habit_completions', 'focus_sessions', 'token_ledger', 'app_rules', 'impulse_events']) {
    assert.deepEqual(shape(db, table), shape(dbFromV2, table), `v1->v2->v3 vs v2->v3 mismatch on ${table}`)
    assert.deepEqual(indexes(db, table), indexes(dbFromV2, table), `index mismatch on ${table}`)
}
dbFromV2.close()

// 3. Compare migrated v3 DB against Room-exported 3.json when present (generated on CI).
const v3Path = new URL('../app/schemas/com.omkar.latchgate.GateDatabase/3.json', import.meta.url)
if (existsSync(v3Path)) {
    const v3 = JSON.parse(readFileSync(v3Path, 'utf8')).database
    assert.equal(v3.version, 3)
    assert.equal(v3.entities.length, 6)
    const fresh = createFromSchema(v3)
    for (const entity of v3.entities) {
        assert.deepEqual(shape(db, entity.tableName), shape(fresh, entity.tableName), `3.json schema mismatch for ${entity.tableName}`)
        assert.deepEqual(indexes(db, entity.tableName), indexes(fresh, entity.tableName), `3.json index mismatch for ${entity.tableName}`)
    }
    fresh.close()
    console.log('Verified migrated v1->v2->v3 and v2->v3 match Room-exported 3.json exactly.')
}

// 4. Execute actual Room DAO @Query SQL against migrated v3 DB.
const queries = new Map([...kotlin.matchAll(/@Query\("([^"]+)"\)\s+(?:suspend )?fun (\w+)/g)]
    .map(([, sql, name]) => [name, db.prepare(sql)]))
const scalar = name => Object.values(queries.get(name).get())[0]

assert.equal(scalar('passes'), 3)
assert.equal(scalar('minutes'), 55)
assert.equal(scalar('nextPass'), 10)
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(-1,10,'pass',103)")
assert.equal(scalar('nextPass'), 15)
assert.equal(scalar('nextSortOrder'), 4)

// Reorder check
queries.get('setSortOrder').run({ id: 3, sortOrder: 0 })
queries.get('setSortOrder').run({ id: 1, sortOrder: 1 })
queries.get('setSortOrder').run({ id: 2, sortOrder: 2 })
assert.deepEqual(queries.get('habits').all().map(r => r.id), [3, 1, 2])

// Focus session deduplication via unique sessionKey
db.exec("INSERT OR IGNORE INTO focus_sessions(sessionKey,label,mode,plannedMinutes,completedMinutes,cyclesCompleted,totalCycles,rewardMinutes,startedAt,endedAt,dateKey,completed) VALUES('pomodoro/100/1','Deep','POMODORO',25,25,1,4,15,100,200,'2026-12-28',1),('pomodoro/100/1','Deep','POMODORO',25,25,1,4,15,100,200,'2026-12-28',1),('focus/300','Quick','QUICK',45,45,1,1,30,250,300,'2026-12-28',1)")
assert.equal(queries.get('allFocusSessions').all().length, 2)
assert.equal(queries.get('focusSessionsSince').all({ sinceDate: '2026-12-28' }).length, 2)

// Bulk tier + clearCategory check
db.exec("INSERT INTO app_rules(packageName,appName,frictionTier,isSocialTracked,activePassExpiresAt,wallExpiry,bootCount,category,hasTierOverride,customAdaptive) VALUES('custom.app','Custom','FREE',0,0,0,-1,'CUSTOM:1',0,'')")
queries.get('setBulkTier').run({ pkg: 'custom.app', tier: 'ADAPTIVE' })
assert.equal(db.prepare("SELECT frictionTier FROM app_rules WHERE packageName='custom.app'").get().frictionTier, 'ADAPTIVE')
queries.get('clearCategory').run({ categoryId: 'CUSTOM:1' })
assert.equal(db.prepare("SELECT category FROM app_rules WHERE packageName='custom.app'").get().category, 'NONE')

// Completion idempotency & midnight reset checks
db.exec("INSERT OR IGNORE INTO habit_completions(habitId,dateKey,completedAt) VALUES(1,'2026-12-27',1000),(1,'2026-12-27',2000),(3,'2026-12-27',3000)")
assert.equal(queries.get('allCompletions').all().length, 2)
db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(4,'Edge','MANUAL',1,0,15,NULL,1,50)")
queries.get('reset').run({ day: 100 })
const afterReset = db.prepare('SELECT id,currentValue,isCompletedToday FROM habits ORDER BY id').all().map(r => ({ ...r }))
assert.deepEqual(afterReset, [
    { id: 1, currentValue: 1, isCompletedToday: 1 },
    { id: 2, currentValue: 0, isCompletedToday: 0 },
    { id: 3, currentValue: 1, isCompletedToday: 1 },
    { id: 4, currentValue: 0, isCompletedToday: 0 }
])
assert.equal(queries.get('events').all({ since: 100 }).length, 1)
db.close()
console.log('Passed Phase 6 v1->v2->v3 and v2->v3 migration, deduplication, bulk category, reorder, ledger, reset and event checks.')
