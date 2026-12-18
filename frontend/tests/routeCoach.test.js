import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { apiClient } from '../src/api/client.js'
import { requestBriefing } from '../src/api/briefings.js'
import { saveTrip } from '../src/api/trips.js'
import { useAuthStore } from '../src/stores/auth.js'
import { useRouteCoach } from '../src/simulator/useRouteCoach.js'
import { useSimulator } from '../src/simulator/useSimulator.js'
import { exampleReport } from '../src/simulator/tokyoExample.js'

function response(data) {
    return { data: { data } }
}

function briefing(status = 'OK') {
    return {
        status,
        candidates: [{ placeId: 8, title: '부산시립미술관', latitude: 35.1666, longitude: 129.1372 }],
        comparison: exampleReport,
        reason: '실내 장소로 바꾼 결과를 비교했어요.',
        sources: [{
            id: 'cdc-vaccine-storage',
            title: 'CDC Vaccine Storage and Handling',
            url: 'https://www.cdc.gov/vaccines/hcp/storage-handling/index.html',
            verifiedOn: '2026-07-14',
            type: '보관',
            excerpt: '권장 온도와 기록을 확인한다.',
        }],
        inputType: 'FIXTURE',
    }
}

function deferred() {
    let resolve
    let reject
    const promise = new Promise((ok, fail) => { resolve = ok; reject = fail })
    return { promise, resolve, reject }
}

function setup(options = {}) {
    setActivePinia(createPinia())
    useAuthStore().accessToken = 'test-token'
    return useRouteCoach(options)
}

test('질문과 계획 버전을 Bearer 토큰과 함께 현재 경로로 보낸다', async t => {
    const results = briefing()
    const post = t.mock.method(apiClient, 'post', async () => response(results))
    const coach = setup()

    assert.equal(await coach.ask(), true)

    const [url, body, config] = post.mock.calls[0].arguments
    assert.equal(url, '/plans/9001/ai-briefings')
    assert.deepEqual(body, {
        question: '부산에서 야외 체류를 줄이고 싶어요',
        replaceStopIndex: 1,
        planVersion: 0,
    })
    assert.equal(config.headers.Authorization, 'Bearer test-token')
    assert.equal(typeof config.signal.aborted, 'boolean')
    assert.deepEqual(coach.briefing.value, results)
    assert.equal(coach.busy.value, false)
})

test('새 질문은 이전 요청을 취소하고 늦게 도착한 응답을 무시한다', async t => {
    const first = deferred()
    const second = deferred()
    let call = 0
    const signals = []
    t.mock.method(apiClient, 'post', async (_, __, config) => {
        signals.push(config.signal)
        return call++ === 0 ? first.promise : second.promise
    })
    const coach = setup()
    const firstRequest = coach.ask()
    const secondRequest = coach.ask()

    assert.equal(signals[0].aborted, true)
    const newest = briefing()
    newest.reason = '가장 최근 응답'
    second.resolve(response(newest))
    assert.equal(await secondRequest, true)
    first.resolve(response(briefing()))
    assert.equal(await firstRequest, false)
    assert.equal(coach.briefing.value.reason, '가장 최근 응답')
    assert.equal(coach.busy.value, false)
})

test('취소하면 진행 중인 요청과 표시 중인 대안을 지운다', async t => {
    const pending = deferred()
    let signal
    t.mock.method(apiClient, 'post', async (_, __, config) => {
        signal = config.signal
        return pending.promise
    })
    const coach = setup()
    const asking = coach.ask()
    coach.cancel()

    assert.equal(signal.aborted, true)
    pending.reject(new Error('aborted'))
    assert.equal(await asking, false)
    assert.equal(coach.briefing.value, null)
    assert.equal(coach.busy.value, false)
})

test('적용은 받은 대안을 부모에 넘기고, 버전 충돌은 다시 조회하도록 안내한다', async t => {
    const applied = []
    const result = briefing()
    const post = t.mock.method(apiClient, 'post', async () => response(result))
    const coach = setup({ onApply: value => applied.push(value) })
    assert.equal(coach.apply(), false)
    await coach.ask()
    assert.equal(coach.apply(), true)
    assert.deepEqual(applied, [result])
    assert.equal(coach.briefing.value, null)

    post.mock.mockImplementationOnce(async () => {
        throw { response: { status: 409 } }
    })
    await coach.ask()
    assert.match(coach.error.value, /바뀌/)
})

test('응답 형식이 깨진 브리핑은 화면 상태로 받지 않는다', async t => {
    t.mock.method(apiClient, 'post', async () => response({ status: 'OK', candidates: [] }))
    await assert.rejects(() => requestBriefing(9001, {}, 'token'), /형식/)
})

test('부산 대안을 적용하면 차트와 저장 요청이 같은 좌표를 사용한다', async t => {
    setActivePinia(createPinia())
    const view = useSimulator()
    view.loadBusanExample()
    const result = briefing()

    assert.equal(view.applyAlternative(result), true)
    assert.equal(view.scenario.value, 'BUSAN')
    assert.equal(view.stay.value, 70)
    assert.deepEqual(view.report.value, result.comparison)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].location.latitude, 35.1666)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].location.longitude, 129.1372)
    assert.equal(view.comparedRequest.value.before.itinerary.stops[1].location.latitude, 35.1587)

    const post = t.mock.method(apiClient, 'post', async () => response({ id: 1 }))
    await saveTrip('부산 실내 대안', view.comparedRequest.value)
    const saved = post.mock.calls[0].arguments[1].request
    assert.deepEqual(saved.route, view.comparedRequest.value.route)
    assert.equal(saved.route.itinerary.stops[1].location.latitude, 35.1666)
})
