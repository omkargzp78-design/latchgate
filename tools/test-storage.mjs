import { DatabaseSync } from 'node:sqlite'
import { existsSync, readFileSync } from 'node:fs'
import assert from 'node:assert/strict'

const read = path => readFileSync(new URL('../app/' + path, import.meta.url), 'utf8')
const v1 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/1.json')).database
const v2 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/2.json')).database
const v3 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/3.json')).database
const v4 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/4.json')).database
const v5 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/5.json')).database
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
const mig45 = extractMigration('MIGRATION_4_5')
const mig56 = extractMigration('MIGRATION_5_6')
assert.equal(mig12.length, 7)
assert.equal(mig23.length, 7)
assert.equal(mig34.length, 5)
assert.equal(mig45.length, 6)
assert.equal(mig56.length, 5)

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

const allTables = [
    'habits', 'reward_groups', 'habit_reminders', 'habit_completions',
    'focus_sessions', 'study_subjects', 'app_budgets', 'intentions_log',
    'focus_spaces', 'habit_chains', 'distraction_journal', 'daily_reflections',
    'token_ledger', 'app_rules', 'impulse_events'
]

// 1. Full v1 -> v2 -> v3 -> v4 -> v5 -> v6 migration chain
const db = createFromSchema(v1)
db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(1,'Reading','MANUAL',1,1,10,NULL,1,100),(2,'Walk','HEALTH',1,0,15,1,0,0),(3,'Journal','MANUAL',1,1,15,1,1,100)")
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(1,30,'focus',100),(1,10,'habit/1/100',101),(1,15,'group/100',102)")
db.exec("INSERT INTO app_rules(packageName,appName,frictionTier,isSocialTracked,activePassExpiresAt,wallExpiry,bootCount) VALUES('example.app','Example','SENTENCE_ONLY',1,0,0,-1)")
db.exec("INSERT INTO impulse_events(type,timestamp) VALUES('PHONE_UNLOCK',99),('SOCIAL_BAILED',100)")
for (const sql of [...mig12, ...mig23, ...mig34, ...mig45, ...mig56]) db.exec(sql)

// 2. Verify v2->v6, v3->v6, v4->v6, and v5->v6 produce identical schemas & indexes.
for (const [label, schema, migs] of [
    ['v2->v6', v2, [...mig23, ...mig34, ...mig45, ...mig56]],
    ['v3->v6', v3, [...mig34, ...mig45, ...mig56]],
    ['v4->v6', v4, [...mig45, ...mig56]],
    ['v5->v6', v5, mig56]
]) {
    const other = createFromSchema(schema)
    for (const sql of migs) other.exec(sql)
    for (const table of allTables) {
        assert.deepEqual(shape(db, table), shape(other, table), `${label} mismatch on ${table}`)
        assert.deepEqual(indexes(db, table), indexes(other, table), `${label} index mismatch on ${table}`)
    }
    other.close()
}

// 3. Compare migrated v6 DB against Room-exported 6.json when present (generated on CI).
const v6Path = new URL('../app/schemas/com.omkar.latchgate.GateDatabase/6.json', import.meta.url)
if (existsSync(v6Path)) {
    const v6 = JSON.parse(readFileSync(v6Path, 'utf8')).database
    assert.equal(v6.version, 6)
    assert.equal(v6.entities.length, 15)
    const fresh = createFromSchema(v6)
    for (const entity of v6.entities) {
        assert.deepEqual(shape(db, entity.tableName), shape(fresh, entity.tableName), `6.json schema mismatch for ${entity.tableName}`)
        assert.deepEqual(indexes(db, entity.tableName), indexes(fresh, entity.tableName), `6.json index mismatch for ${entity.tableName}`)
    }
    fresh.close()
    console.log('Verified migrated v1..v5 -> v6 match Room-exported 6.json exactly.')
}

// 4. Execute actual Room DAO @Query SQL against migrated v6 DB.
const queries = new Map([...kotlin.matchAll(/@Query\("([^"]+)"\)\s+(?:suspend )?fun (\w+)/g)]
    .map(([, sql, name]) => [name, db.prepare(sql)]))
const scalar = name => Object.values(queries.get(name).get())[0]

assert.equal(scalar('passes'), 3)
assert.equal(scalar('minutes'), 55)

// Focus Spaces CRUD
db.exec("INSERT INTO focus_spaces(id,name,iconKey,colorIndex,focusMinutes,sentenceGateEnabled,scheduleEnabled,startMinute,endMinute,daysMask,appPolicies,sortOrder) VALUES(1,'Study Mode','book',0,50,1,1,960,1200,127,'com.instagram.android=SHIELDED',0)")
assert.equal(queries.get('allFocusSpaces').all().length, 1)
queries.get('removeSpace').run({ id: 1 })
assert.equal(queries.get('allFocusSpaces').all().length, 0)

// Habit Chains CRUD
db.exec("INSERT INTO habit_chains(id,name,iconKey,colorIndex,habitIdsCsv,period) VALUES(1,'Morning','sun',0,'1,2','MORNING')")
assert.equal(queries.get('allHabitChains').all().length, 1)
queries.get('removeChain').run({ id: 1 })
assert.equal(queries.get('allHabitChains').all().length, 0)

// Distraction Journal CRUD
db.exec("INSERT INTO distraction_journal(id,text,sessionLabel,resolved,timestamp) VALUES(1,'Check email later','Study',0,1000)")
assert.equal(queries.get('allDistractions').all().length, 1)
queries.get('setDistractionResolved').run({ id: 1, resolved: 1 })
assert.equal(db.prepare('SELECT resolved FROM distraction_journal WHERE id=1').get().resolved, 1)
queries.get('clearDistractions').run()
assert.equal(queries.get('allDistractions').all().length, 0)

// Daily Reflections upsert
db.exec("INSERT OR REPLACE INTO daily_reflections(dateKey,wins,distractions,mood,updatedAt) VALUES('2026-12-29','Finished math','Social media',4,2000)")
assert.equal(queries.get('allReflections').all().length, 1)

db.close()
console.log('Passed Phase 9 v1..v5 -> v6 migration, Focus Spaces, Habit Chains, Distraction Journal and Reflections checks.')
