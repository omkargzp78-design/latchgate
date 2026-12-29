import { DatabaseSync } from 'node:sqlite'
import { existsSync, readFileSync } from 'node:fs'
import assert from 'node:assert/strict'

const read = path => readFileSync(new URL('../app/' + path, import.meta.url), 'utf8')
const v1 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/1.json')).database
const v2 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/2.json')).database
const v3 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/3.json')).database
const v4 = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/4.json')).database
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
assert.equal(mig12.length, 7)
assert.equal(mig23.length, 7)
assert.equal(mig34.length, 5)
assert.equal(mig45.length, 6)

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
    'token_ledger', 'app_rules', 'impulse_events'
]

// 1. Full v1 -> v2 -> v3 -> v4 -> v5 migration chain
const db = createFromSchema(v1)
db.exec("INSERT INTO habits(id,title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES(1,'Reading','MANUAL',1,1,10,NULL,1,100),(2,'Walk','HEALTH',1,0,15,1,0,0),(3,'Journal','MANUAL',1,1,15,1,1,100)")
db.exec("INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(1,30,'focus',100),(1,10,'habit/1/100',101),(1,15,'group/100',102)")
db.exec("INSERT INTO app_rules(packageName,appName,frictionTier,isSocialTracked,activePassExpiresAt,wallExpiry,bootCount) VALUES('example.app','Example','SENTENCE_ONLY',1,0,0,-1)")
db.exec("INSERT INTO impulse_events(type,timestamp) VALUES('PHONE_UNLOCK',99),('SOCIAL_BAILED',100)")
for (const sql of [...mig12, ...mig23, ...mig34, ...mig45]) db.exec(sql)

assert.equal(db.prepare('SELECT COUNT(*) AS n FROM study_subjects').get().n, 0)
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM app_budgets').get().n, 0)
assert.equal(db.prepare('SELECT COUNT(*) AS n FROM intentions_log').get().n, 0)

// 2. Verify v2->v5, v3->v5, and v4->v5 produce identical schemas & indexes.
for (const [label, schema, migs] of [
    ['v2->v5', v2, [...mig23, ...mig34, ...mig45]],
    ['v3->v5', v3, [...mig34, ...mig45]],
    ['v4->v5', v4, mig45]
]) {
    const other = createFromSchema(schema)
    for (const sql of migs) other.exec(sql)
    for (const table of allTables) {
        assert.deepEqual(shape(db, table), shape(other, table), `${label} mismatch on ${table}`)
        assert.deepEqual(indexes(db, table), indexes(other, table), `${label} index mismatch on ${table}`)
    }
    other.close()
}

// 3. Compare migrated v5 DB against Room-exported 5.json when present (generated on CI).
const v5Path = new URL('../app/schemas/com.omkar.latchgate.GateDatabase/5.json', import.meta.url)
if (existsSync(v5Path)) {
    const v5 = JSON.parse(readFileSync(v5Path, 'utf8')).database
    assert.equal(v5.version, 5)
    assert.equal(v5.entities.length, 11)
    const fresh = createFromSchema(v5)
    for (const entity of v5.entities) {
        assert.deepEqual(shape(db, entity.tableName), shape(fresh, entity.tableName), `5.json schema mismatch for ${entity.tableName}`)
        assert.deepEqual(indexes(db, entity.tableName), indexes(fresh, entity.tableName), `5.json index mismatch for ${entity.tableName}`)
    }
    fresh.close()
    console.log('Verified migrated v1->v5, v2->v5, v3->v5 and v4->v5 match Room-exported 5.json exactly.')
}

// 4. Execute actual Room DAO @Query SQL against migrated v5 DB.
const queries = new Map([...kotlin.matchAll(/@Query\("([^"]+)"\)\s+(?:suspend )?fun (\w+)/g)]
    .map(([, sql, name]) => [name, db.prepare(sql)]))
const scalar = name => Object.values(queries.get(name).get())[0]

assert.equal(scalar('passes'), 3)
assert.equal(scalar('minutes'), 55)

// Study subjects & focus notes
db.exec("INSERT INTO study_subjects(id,name,iconKey,colorIndex,dailyGoalMinutes,weeklyGoalMinutes,createdAt) VALUES(1,'Algorithms','code',1,45,300,1000)")
assert.equal(queries.get('allStudySubjects').all().length, 1)
db.exec("INSERT INTO focus_sessions(sessionKey,label,mode,plannedMinutes,completedMinutes,cyclesCompleted,totalCycles,rewardMinutes,startedAt,endedAt,dateKey,completed,subjectId,note) VALUES('f1','Trees','POMODORO',25,25,1,4,15,10,20,'2026-12-29',1,1,'')")
queries.get('updateFocusNote').run({ id: 1, note: 'Reviewed AVL rotations' })
assert.equal(db.prepare('SELECT note FROM focus_sessions WHERE id=1').get().note, 'Reviewed AVL rotations')
queries.get('detachSubject').run({ subjectId: 1 })
assert.equal(db.prepare('SELECT subjectId FROM focus_sessions WHERE id=1').get().subjectId, 0)
queries.get('removeSubject').run({ id: 1 })
assert.equal(queries.get('allStudySubjects').all().length, 0)

// App budgets
db.exec("INSERT INTO app_budgets(packageName,dailyWeekdayMin,dailyWeekendMin,weeklyMin,remindEnabled) VALUES('com.instagram.android',30,45,200,1)")
assert.equal(queries.get('budgetFor').get({ pkg: 'com.instagram.android' }).dailyWeekdayMin, 30)
queries.get('removeBudget').run({ pkg: 'com.instagram.android' })
assert.equal(queries.get('allAppBudgets').all().length, 0)

// Intentions log
db.exec("INSERT INTO intentions_log(packageName,appName,reason,plannedMinutes,timestamp) VALUES('com.instagram.android','Instagram','Entertainment',10,500)")
assert.equal(scalar('countIntentions'), 1)
queries.get('pruneIntentionsBefore').run({ beforeMs: 1000 })
assert.equal(scalar('countIntentions'), 0)

db.close()
console.log('Passed Phase 8 v1->v5, v2->v5, v3->v5, v4->v5 migrations, subjects, notes, budgets and intentions checks.')
