import assert from 'node:assert/strict'
import { test } from 'node:test'
import { selectChartTime, findNearestTime } from '../src/components/useChartCursor.js'
import { buildChart } from '../src/components/temperatureChart.js'

test('유효한 측정값이 없으면 빈 상태를 표시한다', () => {
    assert.equal(buildChart([], []), null)
    assert.equal(buildChart([{ elapsedMinutes: -1, temperatureC: 3 }], []), null)
})

test('측정값이 하나면 선 없이 점만 표시한다', () => {
    const chart = buildChart([{ elapsedMinutes: 0, temperatureC: 5 }], [])
    assert.equal(chart.currentPath, '')
    assert.ok(Number.isFinite(chart.currentPoints[0].x))
    assert.ok(Number.isFinite(chart.currentPoints[0].y))
})

test('전후 동선이 동일한 축을 쓰고 입력 순서가 보존된다', () => {
    const early = { elapsedMinutes: 5, temperatureC: 3 }
    const late = { elapsedMinutes: 70, temperatureC: 7 }
    const samples = [late, early]
    const chart = buildChart(samples, [early])
    assert.equal(samples[0], late)
    const [first, last] = chart.currentPoints
    assert.equal(first.x, chart.previousPoints[0].x)
    assert.equal(first.y, chart.previousPoints[0].y)
    assert.ok(first.x < last.x)
    assert.ok(first.y > last.y)
})

test('0, 2, 8도 경계와 더 긴 기존 동선의 마지막 지점을 표시한다', () => {
    const initial = { elapsedMinutes: 0, temperatureC: 5 }
    const end = { elapsedMinutes: 240, temperatureC: 7 }
    const chart = buildChart([initial], [initial, end])
    assert.deepEqual(chart.references.map(ref => ref.value), [8, 2, 0])
    const index = findNearestTime(chart, chart.frame.plotRight)
    const selection = selectChartTime(chart, index)
    assert.equal(selection.previous.temperatureC, 7)
    assert.equal(selection.current, null)
})

test('7분 동선은 가로축 끝이 10분으로 늘어나지 않고 7분에 맞춰진다', () => {
    const chart = buildChart([
        { elapsedMinutes: 0, temperatureC: 5 },
        { elapsedMinutes: 7, temperatureC: 4.9 },
    ], [])
    assert.equal(chart.xTicks.at(-1).label, '7분')
    assert.equal(chart.currentPoints.at(-1).x, chart.frame.plotRight)
})
