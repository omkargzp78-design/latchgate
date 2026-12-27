import { DatabaseSync } from 'node:sqlite'
import { existsSync, readFileSync } from 'node:fs'
import assert from 'node:assert/strict'

const read = path => readFileSync(new URL('../app/' + path, import.meta.url), 'utf8')
const v1 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/1.json')).database
const kotlin = read('src/main/java/com/omkar/latchgate/Database.kt')

// Build a real v1 (Beta 4) database and populate existing user data.
const db = new DatabaseSync(':memory:')
for (const entity of v1.entities) {
    for (const item of [entity, ...(entity.indices ?? [])]) {
        db.exec(item.createSql.replaceAll('${TABLE_NAME}', entity.tableName))
    }
}
db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(1,'Reading','MANUAL',1,1,10,NULL,1,100),(2,'Walk','HEALTH',1,0,15,1,0,0),(3,'Journal','MANUAL',1,1,15,1,1,100)")
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(1,30,'focus',100),(1,10,'habit/1/100',101),(1,15,'group/100',102)")
db.exec("INSERT INTO app_rules(packageName,appName,frictionTier,isSocialTracked,activePassExpiresAt,wallExpiry,bootCount) VALUES('example.app','Example','SENTENCE_ONLY',1,0,0,-1)")
db.exec("INSERT INTO impulse_events(type,timestamp) VALUES('PHONE_UNLOCK',99),('SOCIAL_BAILED',100)")

// Extract and execute the exact MIGRATION_1_2 SQL statements from Database.kt.
const migrationMatch = kotlin.match(/val MIGRATION_1_2[\s\S]*?override fun migrate[\s\S]*?\{([\s\S]*?)\n    \}/)
assert.ok(migrationMatch, 'MIGRATION_1_2 not found in Database.kt')
const statements = [...migrationMatch[1].matchAll(/db\.execSQL\("([^"]+)"\)/g)].map(m => m[1])
assert.equal(statements.length, 7)
for (const sql of statements) db.exec(sql)

// Verify all existing rows survived migration intact with exact defaults and ordering.
const migratedHabits = db.prepare('SELECT id,title,iconKey,colorIndex,sortOrder,daysMask,isCompletedToday,rewardMinutes,ruleGroupId FROM habits ORDER BY sortOrder ASC, id ASC').all()
assert.equal(migratedHabits.length, 3)
assert.deepEqual(migratedHabits.map(r => r.id), [1, 2, 3])
assert.deepEqual(migratedHabits.map(r => r.sortOrder), [1, 2, 3])
assert.deepEqual(migratedHabits.map(r => r.iconKey), ['check', 'check', 'check'])
assert.deepEqual(migratedHabits.map(r => r.colorIndex), [0, 0, 0])
assert.deepEqual(migratedHabits.map(r => r.daysMask), [127, 127, 127])
assert.equal(migratedHabits[0].rewardMinutes, 10)
assert.equal(migratedHabits[0].isCompletedToday, 1)
// Migration SQL itself must never fabricate habit_completions rows.
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM habit_completions').get().n, 0)

// Compare migrated schema table info against Room-exported 2.json when available (CI builds generate it).
const v2Path = new URL('../app/schemas/com.omkar.latchgate.GateDatabase/2.json', import.meta.url)
if (existsSync(v2Path)) {
    const v2 = JSON.parse(readFileSync(v2Path, 'utf8')).database
    assert.equal(v2.version, 2)
    assert.equal(v2.entities.length, 5)
    const fresh = new DatabaseSync(':memory:')
    for (const entity of v2.entities) {
        for (const item of [entity, ...(entity.indices ?? [])]) {
            fresh.exec(item.createSql.replaceAll('${TABLE_NAME}', entity.tableName))
        }
    }
    const shape = (conn, table) => conn.prepare(`PRAGMA table_info(${table})`).all()
        .map(c => ({ name: c.name, type: c.type, notnull: c.notnull, dflt_value: c.dflt_value, pk: c.pk }))
    for (const entity of v2.entities) {
        assert.deepEqual(shape(db, entity.tableName), shape(fresh, entity.tableName), `Schema mismatch for ${entity.tableName}`)
    }
    const indexes = (conn, table) => conn.prepare(`PRAGMA index_list(${table})`).all()
        .filter(i => i.origin === 'c').map(i => i.name).sort()
    for (const entity of v2.entities) {
        assert.deepEqual(indexes(db, entity.tableName), indexes(fresh, entity.tableName), `Index mismatch for ${entity.tableName}`)
    }
    fresh.close()
    console.log('Verified migrated v1->v2 PRAGMA table_info and indexes match Room-exported 2.json exactly.')
}

// Execute Room's actual DAO @Query strings against the migrated v2 database.
const queries = new Map([...kotlin.matchAll(/@Query\("([^"]+)"\)\s+(?:suspend )?fun (\w+)/g)]
    .map(([, sql, name]) => [name, db.prepare(sql)]))
const scalar = name => Object.values(queries.get(name).get())[0]

assert.equal(scalar('passes'), 3)
assert.equal(scalar('minutes'), 55)
assert.equal(scalar('nextPass'), 10)
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(-1,10,'pass',103)")
assert.equal(scalar('nextPass'), 15)
assert.equal(scalar('minutes'), 45)
assert.equal(scalar('nextSortOrder'), 4)

// Verify reorder query & sortOrder ordering.
queries.get('setSortOrder').run({ id: 3, sortOrder: 0 })
queries.get('setSortOrder').run({ id: 1, sortOrder: 1 })
queries.get('setSortOrder').run({ id: 2, sortOrder: 2 })
assert.deepEqual(queries.get('habits').all().map(r => r.id), [3, 1, 2])

// Verify habit_completions composite PK prevents duplicates.
db.exec("INSERT OR IGNORE INTO habit_completions(habitId,dateKey,completedAt) VALUES(1,'2026-12-27',1000),(1,'2026-12-27',2000),(3,'2026-12-27',3000),(1,'2026-12-26',900)")
assert.equal(queries.get('allCompletions').all().length, 3)
assert.equal(queries.get('completionsSince').all({ sinceDate: '2026-12-27' }).length, 2)

// Verify midnight reset clears both currentValue>0 and isCompletedToday=1 prior to dayStart.
db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(4,'Edge','MANUAL',1,0,15,NULL,1,50)")
assert.equal(queries.get('grouped').all({ day: 100 }).length, 1)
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
console.log('Passed Beta 5 v1->v2 migration, schema parity, reorder, completion idempotency, ledger, group, reset and event checks.')
