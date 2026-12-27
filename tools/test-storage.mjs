import { DatabaseSync } from 'node:sqlite'
import { readFileSync } from 'node:fs'
import assert from 'node:assert/strict'

const read = path => readFileSync(new URL('../app/' + path, import.meta.url), 'utf8')
const { database } = JSON.parse(read('schemas/com.omkar.latchgate.GateDatabase/1.json'))
const kotlin = read('src/main/java/com/omkar/latchgate/Database.kt')
const db = new DatabaseSync(':memory:')
for (const entity of database.entities) {
    for (const item of [entity, ...(entity.indices ?? [])]) {
        db.exec(item.createSql.replaceAll('${TABLE_NAME}',entity.tableName))
    }
}
// Execute Room's actual DAO query strings against the exported schema.
const queries = new Map([...kotlin.matchAll(/@Query\("([^"]+)"\)\s+(?:suspend )?fun (\w+)/g)]
    .map(([,sql,name]) => [name,db.prepare(sql)]))
const scalar = name => Object.values(queries.get(name).get())[0]
assert.equal(database.entities.length,4)
assert.equal(scalar('minutes'),0)
assert.equal(queries.get('nextPass').get(),undefined)
const add = db.prepare('INSERT INTO token_ledger(deltaPasses,durationMinutes,reason,timestamp) VALUES(?,?,?,?)')
add.run(1,30,'focus',100)
add.run(1,10,'goal',101)
assert.equal(scalar('passes'),2)
assert.equal(scalar('minutes'),40)
assert.equal(scalar('nextPass'),10)
add.run(-1,10,'pass',102)
assert.equal(scalar('nextPass'),30)
assert.equal(scalar('minutes'),30)
add.run(-1,30,'pass',103)
assert.equal(queries.get('nextPass').get(),undefined)
assert.equal(scalar('passes'),0)
const goal = db.prepare("INSERT INTO habits(title,category,targetValue,currentValue,rewardMinutes,ruleGroupId,isCompletedToday,lastSyncedAt) VALUES('Book','MANUAL',1,1,15,1,1,?)")
goal.run(99)
goal.run(100)
assert.equal(queries.get('grouped').all({day:100}).length,1)
queries.get('reset').run({day:100})
assert.deepEqual(queries.get('habits').all().map(row=>row.currentValue),[0,1])
db.exec("INSERT INTO impulse_events(type,timestamp) VALUES('PHONE_UNLOCK',99),('SOCIAL_BAILED',100)")
assert.equal(queries.get('events').all({since:100}).length,1)
db.close()
console.log('Passed schema, ledger balance, mixed pass durations, group, midnight reset and event boundary checks.')
