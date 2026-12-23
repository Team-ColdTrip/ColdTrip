import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { apiClient } from '../src/api/client.js'
import { updateTrip } from '../src/api/trips.js'
import { createBusanRequest } from '../src/simulator/busanExample.js'
import { useSimulator } from '../src/simulator/useSimulator.js'
import { useAuthStore } from '../src/stores/auth.js'
import { exampleReport } from '../src/simulator/tokyoExample.js'

function response(data) {
    return { data: { data } }
}

function savedDetail() {
    return {
        id: 31,
        title: '내 부산 여행',
        version: 2,
        createdAt: '2026-12-21T09:00:00',
        // 저장 API 응답처럼 요청과 리포트 모두 비교 전 결과(before)가 null이다.
        request: { ...createBusanRequest(70, 80), before: null },
        report: { ...exampleReport, before: null },
        status: 'CURRENT',
    }
}

function briefing() {
    return {
        status: 'OK',
        candidates: [{ placeId: 8, title: '부산시립미술관', latitude: 35.1666, longitude: 129.1372 }],
        comparison: exampleReport,
        reason: '실내 장소로 바꾼 결과를 비교했어요.',
        sources: [],
        inputType: 'PLAN',
    }
}

test('저장한 계획을 불러와 실제 원본에 대안을 적용하고 버전과 함께 수정한다', async t => {
    setActivePinia(createPinia())
    useAuthStore().accessToken = 'test-token'
    const detail = savedDetail()
    const get = t.mock.method(apiClient, 'get', async () => response(detail))
    const view = useSimulator()

    assert.equal(await view.loadSavedPlan(31), true)

    const [url, config] = get.mock.calls[0].arguments
    assert.equal(url, '/my-trips/31')
    assert.equal(config.headers.Authorization, 'Bearer test-token')
    assert.deepEqual(view.savedPlan.value, {
        id: 31, title: '내 부산 여행', version: 2, request: detail.request,
    })
    assert.deepEqual(view.report.value, detail.report)
    assert.equal(view.stay.value, 70)
    assert.equal(view.beforeMinutes.value, 70)
    assert.equal(view.coachIndex.value, 1)
    assert.equal(view.canSave.value, false)

    assert.equal(view.applyAlternative(briefing(), {
        replaceStopIndex: view.coachIndex.value,
        originalRequest: view.savedPlan.value.request,
    }), true)
    assert.equal(view.canSave.value, true)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].location.latitude, 35.1666)
    assert.equal(view.comparedRequest.value.route.itinerary.stops[1].placeId, 8)
    assert.equal(view.comparedRequest.value.before.itinerary.stops[1].location.latitude, 35.1587)
    assert.equal(view.savedPlan.value.request.route.itinerary.stops[1].location.latitude, 35.1587)

    const patch = t.mock.method(apiClient, 'patch', async () => response({ ...detail, version: 3 }))
    await updateTrip(31, '내 부산 여행', view.comparedRequest.value, 2)
    const [patchUrl, body, patchConfig] = patch.mock.calls[0].arguments
    assert.equal(patchUrl, '/my-trips/31')
    assert.equal(body.title, '내 부산 여행')
    assert.equal(body.version, 2)
    assert.equal(body.request.route.itinerary.stops[1].location.latitude, 35.1666)
    assert.equal(body.request.route.itinerary.stops[1].placeId, 8)
    assert.equal(body.request.before.itinerary.stops[1].stayMinutes, 70)
    assert.equal(patchConfig.headers.Authorization, 'Bearer test-token')
})

test('저장한 계획의 체류 시간을 바꿔 다시 비교하면 그 원본으로 수정 요청을 만든다', async t => {
    setActivePinia(createPinia())
    const detail = savedDetail()
    t.mock.method(apiClient, 'get', async () => response(detail))
    const post = t.mock.method(apiClient, 'post', async () => response(exampleReport))
    const view = useSimulator()
    await view.loadSavedPlan(31)

    view.stay.value = 35
    view.clearReport()
    assert.equal(view.savedPlan.value.id, 31)
    await view.compare()

    const request = post.mock.calls[0].arguments[1]
    assert.equal(request.route.itinerary.stops[1].stayMinutes, 35)
    assert.equal(request.before.itinerary.stops[1].stayMinutes, 70)
    assert.equal(view.canSave.value, true)
    assert.equal(view.beforeMinutes.value, 70)
    assert.equal(view.afterMinutes.value, 35)
})

test('늦게 도착한 이전 계획 응답은 최근에 연 계획을 덮지 않는다', async t => {
    setActivePinia(createPinia())
    let finishFirst
    let finishSecond
    const first = new Promise(resolve => { finishFirst = resolve })
    const second = new Promise(resolve => { finishSecond = resolve })
    t.mock.method(apiClient, 'get', async url => (url === '/my-trips/31' ? first : second))
    const view = useSimulator()

    const firstLoad = view.loadSavedPlan(31)
    const secondLoad = view.loadSavedPlan(32)
    finishSecond(response({ ...savedDetail(), id: 32, title: '최근 계획' }))
    assert.equal(await secondLoad, true)
    finishFirst(response(savedDetail()))
    assert.equal(await firstLoad, false)

    assert.equal(view.savedPlan.value.id, 32)
    assert.equal(view.savedPlan.value.title, '최근 계획')
    assert.equal(view.loadingPlan.value, false)
})
