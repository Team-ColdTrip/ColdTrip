import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { effectScope, reactive, ref } from 'vue'
import { apiClient } from '../src/api/client.js'
import { requestBriefing } from '../src/api/briefings.js'
import { saveTrip } from '../src/api/trips.js'
import { createBusanRequest } from '../src/simulator/busanExample.js'
import { routeCoachExample } from '../src/simulator/routeCoachExample.js'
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
    return useRouteCoach({
        initialQuestion: routeCoachExample.question,
        city: routeCoachExample.city,
        planId: routeCoachExample.planId,
        planVersion: routeCoachExample.planVersion,
        replaceStopIndex: routeCoachExample.replaceStopIndex,
        ...options,
    })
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

test('입력을 바꾸면 대기 중인 이전 질문 응답을 무효화한다', async t => {
    const pending = deferred()
    let signal
    t.mock.method(apiClient, 'post', async (_, __, config) => {
        signal = config.signal
        return pending.promise
    })
    const coach = setup()
    const asking = coach.ask()

    coach.question.value = '도쿄에서 실내 장소를 찾고 싶어요'

    assert.equal(signal.aborted, true)
    assert.equal(coach.busy.value, false)
    pending.reject(new Error('aborted'))
    assert.equal(await asking, false)
    assert.equal(coach.briefing.value, null)
})

test('도시나 계획 버전이 바뀌면 대기 중인 응답을 무효화한다', async t => {
    const pending = deferred()
    const city = ref('BUSAN')
    const planVersion = ref(0)
    let signal
    t.mock.method(apiClient, 'post', async (_, __, config) => {
        signal = config.signal
        return pending.promise
    })
    const coach = setup({ city, planVersion })
    const asking = coach.ask()

    planVersion.value = 1

    assert.equal(signal.aborted, true)
    assert.equal(coach.busy.value, false)
    pending.reject(new Error('aborted'))
    assert.equal(await asking, false)
    city.value = 'TOKYO'
    assert.equal(coach.briefing.value, null)
})

test('화면을 떠나면 대기 중인 코치 요청을 취소한다', async t => {
    setActivePinia(createPinia())
    useAuthStore().accessToken = 'test-token'
    const pending = deferred()
    let signal
    t.mock.method(apiClient, 'post', async (_, __, config) => {
        signal = config.signal
        return pending.promise
    })
    const scope = effectScope()
    const coach = scope.run(() => useRouteCoach({
        initialQuestion: routeCoachExample.question,
        city: routeCoachExample.city,
        planId: routeCoachExample.planId,
        planVersion: routeCoachExample.planVersion,
        replaceStopIndex: routeCoachExample.replaceStopIndex,
    }))
    const asking = coach.ask()

    scope.stop()

    assert.equal(signal.aborted, true)
    assert.equal(coach.busy.value, false)
    pending.reject(new Error('aborted'))
    assert.equal(await asking, false)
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

test('적용에 실패하면 제안을 지우지 않고 이유를 보여준다', async t => {
    t.mock.method(apiClient, 'post', async () => response(briefing()))
    const coach = setup({ onApply: () => false })
    await coach.ask()

    assert.equal(coach.apply(), false)

    assert.notEqual(coach.briefing.value, null)
    assert.match(coach.error.value, /적용할 수 없/)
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
    assert.equal(view.beforeMinutes.value, 70)
    assert.equal(view.afterMinutes.value, 70)
    assert.deepEqual(view.report.value, result.comparison)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].location.latitude, 35.1666)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].location.longitude, 129.1372)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].placeId, 8)
    assert.equal(view.comparedRequest.value.before.itinerary.stops[1].location.latitude, 35.1587)
    assert.equal(view.comparedRequest.value.before.itinerary.stops[1].stayMinutes, 70)

    const post = t.mock.method(apiClient, 'post', async () => response({ id: 1 }))
    await saveTrip('부산 실내 대안', view.comparedRequest.value)
    const saved = post.mock.calls[0].arguments[1].request
    assert.deepEqual(saved.route, view.comparedRequest.value.route)
    assert.equal(saved.route.itinerary.stops[1].location.latitude, 35.1666)
    assert.equal(saved.before.itinerary.stops[1].stayMinutes, 70)
})

test('부산 체류를 35분으로 바꾼 예시 계획에는 70분 대안을 적용하지 않는다', () => {
    setActivePinia(createPinia())
    const view = useSimulator()
    view.loadBusanExample()
    view.stay.value = 35
    view.clearReport()

    assert.equal(view.applyAlternative(briefing()), false)
    assert.match(view.error.value, /70분/)
    assert.equal(view.report.value, null)
    assert.equal(view.comparedRequest.value, null)
})

test('실제 계획 대안은 서버가 비교한 원본과 교체 인덱스로 복사한다', () => {
    setActivePinia(createPinia())
    const view = useSimulator()
    const original = reactive(createBusanRequest(35, 35))
    const result = briefing()
    result.inputType = 'PLAN'
    result.candidates.push({
        placeId: 9, title: '두 번째 후보', latitude: 35.17, longitude: 129.13,
    })

    assert.equal(view.applyAlternative(result, {
        originalRequest: original,
        replaceStopIndex: 1,
        candidateId: 9,
    }), false)
    assert.equal(view.comparedRequest.value, null)
    assert.equal(view.applyAlternative(result, {
        originalRequest: original,
        replaceStopIndex: 1,
        candidateId: 8,
    }), true)

    assert.deepEqual(original.route.itinerary.stops[1].location, { latitude: 35.1587, longitude: 129.1604 })
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].stayMinutes, 35)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].placeId, 8)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].location.latitude, 35.1666)
    assert.equal(view.beforeMinutes.value, 35)
    assert.equal(view.afterMinutes.value, 35)
})

test('실제 계획 표시인데 원본이 없으면 적용하지 않는다', () => {
    setActivePinia(createPinia())
    const view = useSimulator()
    const result = briefing()
    result.inputType = 'PLAN'

    assert.equal(view.applyAlternative(result, { replaceStopIndex: 1 }), false)
    assert.match(view.error.value, /실제 계획 원본/)
})

test('부산 70분 비교 후에도 같은 원본에 대안을 적용한다', async t => {
    setActivePinia(createPinia())
    const view = useSimulator()
    t.mock.method(apiClient, 'post', async () => response(exampleReport))
    view.loadBusanExample()
    await view.compare()
    assert.equal(view.applyAlternative(briefing()), true)
    assert.equal(view.beforeMinutes.value, 70)
    assert.equal(view.afterMinutes.value, 70)
})

test('계산 중 대안을 적용하면 늦은 응답이 저장할 장소를 덮지 않는다', async t => {
    setActivePinia(createPinia())
    const view = useSimulator()
    const late = deferred()
    t.mock.method(apiClient, 'post', () => late.promise)
    view.loadBusanExample()
    const pending = view.compare()
    assert.equal(view.applyAlternative(briefing()), true)
    late.resolve(response(exampleReport))
    await pending
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].placeId, 8)
})

test('도시 전환과 화면 종료 후 이전 비교의 성공과 실패는 무시한다', async t => {
    setActivePinia(createPinia())
    const scope = effectScope()
    const view = scope.run(() => useSimulator())
    const calls = [deferred(), deferred(), deferred()]
    let index = 0
    const post = t.mock.method(apiClient, 'post', () => calls[index++].promise)
    const tokyo = view.compare()
    view.loadBusanExample()
    assert.equal(post.mock.calls[0].arguments[2].signal.aborted, true)
    const busan = view.compare()
    calls[0].resolve(response(exampleReport))
    await tokyo
    assert.equal(view.busy.value, true)
    assert.equal(view.comparedRequest.value, null)
    view.loadTokyoExample()
    calls[1].reject(new Error())
    await busan
    assert.equal(view.error.value, '')
    const last = view.compare()
    scope.stop()
    calls[2].resolve(response(exampleReport))
    await last
    assert.equal(view.comparedRequest.value, null)
    assert.equal(view.busy.value, false)
})
