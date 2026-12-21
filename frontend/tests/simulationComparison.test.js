import assert from 'node:assert/strict'
import { test } from 'node:test'
import { buildComparisonRows } from '../src/components/simulationComparisonRows.js'
import { exampleReport } from '../src/simulator/tokyoExample.js'

test('저장 스냅샷처럼 비교 전 결과가 없으면 변경 후 값만 채운다', () => {
    const rows = buildComparisonRows(null, exampleReport)

    assert.equal(rows.length, 6)
    assert.ok(rows.every(row => row.before === null))
    assert.equal(rows[0].after, '양호')
    assert.equal(rows[1].after, exampleReport.minTempC.toFixed(1) + ' ~ ' + exampleReport.maxTempC.toFixed(1) + ' °C')
})

test('비교 전후 결과가 있으면 두 값을 모두 채운다', () => {
    const before = exampleReport.before
    const rows = buildComparisonRows(before, exampleReport)

    assert.equal(rows[0].before, '주의')
    assert.equal(rows[0].after, '양호')
    assert.equal(rows[1].before, before.minTempC.toFixed(1) + ' ~ ' + before.maxTempC.toFixed(1) + ' °C')
})
