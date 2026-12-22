import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createPinia, setActivePinia } from 'pinia'
import { apiClient } from '../src/api/client.js'
import { useSimulator } from '../src/simulator/useSimulator.js'
import { createTokyoRequest, exampleReport } from '../src/simulator/tokyoExample.js'

function setup() {
    setActivePinia(createPinia())
    return useSimulator()
}

test('입력을 변경하면 기존 예시가 사라진다', () => {
    const simulator = setup()
    assert.equal(simulator.example.value, true)
    simulator.clearReport()
    assert.equal(simulator.report.value, null)
    assert.equal(simulator.example.value, false)
})

test('기존 60분과 입력값을 한 번만 전송하고 결과를 표시한다', async t => {
    const simulator = setup()
    simulator.stay.value = 25
    const post = t.mock.method(apiClient, 'post', async () => ({ data: { data: exampleReport } }))
    const pending = simulator.compare()
    assert.equal(simulator.busy.value, true)
    await simulator.compare()
    await pending

    assert.equal(post.mock.callCount(), 1)
    const [url, request] = post.mock.calls[0].arguments
    assert.equal(url, '/simulations')
    assert.equal(request.before.itinerary.stops[0].stayMinutes, 60)
    assert.equal(request.route.itinerary.stops[0].stayMinutes, 25)
    assert.deepEqual(simulator.report.value, exampleReport)
    assert.equal(simulator.busy.value, false)
    assert.equal(simulator.example.value, false)
})

test('로그인 오류 후 재시도하면 오류 안내가 사라진다', async t => {
    const simulator = setup()
    const post = t.mock.method(apiClient, 'post', async () => ({ data: { data: exampleReport } }))
    post.mock.mockImplementationOnce(async () => {
        throw Object.assign(new Error(), { response: { status: 401 } })
    })
    await simulator.compare()
    assert.match(simulator.error.value, /로그인/)
    assert.equal(simulator.busy.value, false)
    await simulator.compare()
    assert.equal(simulator.error.value, '')
    assert.ok(simulator.report.value)
})

test('온도 정보가 누락되면 깨진 표 대신 안내를 표시한다', async t => {
    const simulator = setup()
    const invalid = { ...exampleReport, before: { samples: [] } }
    t.mock.method(apiClient, 'post', async () => ({ data: { data: invalid } }))
    await simulator.compare()
    assert.equal(simulator.report.value, null)
    assert.match(simulator.error.value, /다시 시도/)
})


test('recalculates a single saved report with custom cooling and retains it on failure', async t => {
    const simulator = setup()
    const request = createTokyoRequest(25)
    delete request.before
    Object.assign(request.conditions, { packMinutes: 137, packC: -2.5, halfMinutes: 60 })
    const report = { ...exampleReport, before: null }
    t.mock.method(apiClient, 'get', async () => ({
        data: { data: { id: 1, request, report, personalization: { cooler: 'custom' } } },
    }))
    const post = t.mock.method(apiClient, 'post', async () => ({ data: { data: report } }))
    assert.equal(await simulator.loadSavedPlan(1), true)
    assert.equal(await simulator.recalculateCurrent(), true)
    assert.deepEqual(post.mock.calls[0].arguments[1].conditions, request.conditions)
    assert.equal(simulator.canSave.value, true)

    post.mock.mockImplementationOnce(async () => { throw new Error('offline') })
    assert.equal(await simulator.recalculateCurrent({ ...request, conditions: { ...request.conditions, packC: 1 } }), false)
    assert.equal(simulator.comparedRequest.value.conditions.packC, -2.5)
    assert.deepEqual(simulator.report.value, report)
})
