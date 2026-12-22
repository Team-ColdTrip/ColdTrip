import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { fileURLToPath, URL } from 'node:url'
import { createPinia, setActivePinia } from 'pinia'
import { createSSRApp, effectScope } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { createServer } from 'vite'
import { useExploreReport } from '../src/explore/useExploreReport.js'
import { validateStep } from '../src/explore/plan.js'
import { removeWaypoint } from '../src/explore/waypointActions.js'
import { useNews } from '../src/news/useNews.js'
import { useAuthStore } from '../src/stores/auth.js'
import { apiClient } from '../src/api/client.js'

let server
let useExplorePlan
let NewsList
let catalogFor
before(async () => {
    server = await createServer({
        root: fileURLToPath(new URL('..', import.meta.url)),
        server: { middlewareMode: true, watch: null, hmr: false, ws: false }, appType: 'custom',
    })
    ;({ useExplorePlan } = await server.ssrLoadModule('/src/explore/useExplorePlan.js'))
    ;({ default: NewsList } = await server.ssrLoadModule('/src/news/NewsList.vue'))
    ;({ catalogFor } = await server.ssrLoadModule('/src/explore/prototypeOptions.js'))
})
after(async () => server?.close())

function setup(t, simulate = async () => ({ airportMarginMin: 140 })) {
    setActivePinia(createPinia())
    const draft = useExplorePlan()
    draft.setCity('TOKYO')
    const [airport, origin, ...places] = catalogFor('TOKYO')
    draft.plan.origin = origin
    draft.plan.destination = airport
    draft.plan.waypoints = places.map((place, index) => ({
        id: ++draft.nextWaypointId, place, stayMinutes: index === 0 ? 60 : 30,
    }))
    const scope = effectScope()
    const calculation = scope.run(() => useExploreReport(() => draft.plan, simulate))
    t.after(() => scope.stop())
    return { draft, calculation, scope }
}

function deferred() {
    let resolve
    let reject
    const promise = new Promise((ok, fail) => { resolve = ok; reject = fail })
    return { promise, resolve, reject }
}

test('실제 store의 계산 입력 변경은 같은 단계에서도 기존 리포트를 지운다', async t => {
    const { draft, calculation } = setup(t)
    const edits = [
        p => { p.waypoints[0].stayMinutes = 75 },
        p => { p.waypoints.push({ id: 100, place: { ...p.origin }, stayMinutes: 10 }) },
        p => { p.waypoints.reverse() },
        p => { p.waypoints.splice(1, 1) },
        p => { p.waypoints[0].place.lat += 0.01 },
        p => { p.pickupId = p.waypoints[0].id },
        ...['departureAt', 'recommendedArrival', 'checkInDeadline', 'flightAt'].map(key => p => { p[key] = '2026-12-22T15:00' }),
        ...['flightToHomeMinutes', 'carriedMinutes', 'packMinutes', 'packC', 'halfMinutes', 'totalUsd', 'additionalJpy', 'quantity'].map(key => p => { p[key] += 1 }),
        p => { p.medicine = 'insulin' },
        p => { p.opened = true },
        p => { p.origin.lng += 0.01 },
        p => { p.destination = { ...p.destination, title: '다른 공항' } },
    ]
    for (const edit of edits) {
        assert.equal(await calculation.calculate('test-token'), true)
        assert.equal(calculation.report.value.airportMarginMin, 140)
        edit(draft.plan)
        assert.equal(calculation.report.value, null, edit.toString())
    }
    for (const edit of [() => draft.setCity('BUSAN'), () => draft.setMode('PICKUP_RETURN'), () => draft.setCooler('medical')]) {
        await calculation.calculate('test-token')
        edit()
        assert.equal(calculation.report.value, null)
    }
})

test('로그인 기본 보냉 키트는 사용자가 직접 바꾸지 않았을 때만 적용한다', () => {
    setActivePinia(createPinia())
    const draft = useExplorePlan()
    assert.equal(draft.plan.cooler, 'ice')
    assert.equal(draft.coolerTouched, false)
    assert.equal(draft.applyCoolerPreference('medical'), true)
    assert.equal(draft.plan.cooler, 'medical')
    assert.equal(draft.plan.packMinutes, 600)
    assert.equal(draft.plan.packC, 4)
    assert.equal(draft.plan.halfMinutes, 90)
    assert.equal(draft.coolerTouched, false)
    assert.equal(draft.applyCoolerPreference('unknown'), false)
    draft.setCooler('ice')
    assert.equal(draft.coolerTouched, true)
    assert.equal(draft.plan.cooler, 'ice')
})

test('입력 변경 후 이전 응답과 finally는 새 요청 상태를 덮지 않는다', async t => {
    const old = deferred()
    const current = deferred()
    const requests = []
    const { draft, calculation } = setup(t, request => {
        requests.push(request)
        return requests.length === 1 ? old.promise : current.promise
    })
    const first = calculation.calculate('test-token')
    assert.equal(await calculation.calculate('test-token'), false)
    draft.plan.waypoints[0].stayMinutes = 75
    assert.equal(calculation.busy.value, false)
    const second = calculation.calculate('test-token')
    assert.equal(requests[0].route.itinerary.stops[0].stayMinutes, 60)
    assert.equal(requests[1].route.itinerary.stops[0].stayMinutes, 75)
    old.resolve({ airportMarginMin: 140 })
    assert.equal(await first, false)
    assert.equal(calculation.report.value, null)
    assert.equal(calculation.busy.value, true)
    current.resolve({ airportMarginMin: 125 })
    assert.equal(await second, true)
    assert.equal(calculation.report.value.airportMarginMin, 125)
})

test('늦은 실패 응답과 화면 해제 후 성공 응답도 무시한다', async t => {
    const old = deferred()
    const current = deferred()
    let calls = 0
    const { draft, calculation, scope } = setup(t, () => ++calls === 1 ? old.promise : current.promise)
    const first = calculation.calculate('test-token')
    draft.plan.totalUsd = 50
    const second = calculation.calculate('test-token')
    current.resolve({ airportMarginMin: 125 })
    await second
    old.reject({ response: { status: 401 } })
    assert.equal(await first, false)
    assert.equal(calculation.needsLogin.value, false)
    assert.equal(calculation.failed.value, false)
    assert.equal(calculation.report.value.airportMarginMin, 125)
    const last = deferred()
    const another = scope.run(() => useExploreReport(() => draft.plan, () => last.promise))
    const pending = another.calculate('test-token')
    scope.stop()
    last.resolve({ airportMarginMin: 140 })
    assert.equal(await pending, false)
    assert.equal(another.report.value, null)
})

test('현재 요청의 인증 오류와 일반 오류를 구분하고 재계산할 수 있다', async t => {
    let status = 401
    const { calculation } = setup(t, async () => { throw { response: { status } } })
    assert.equal(await calculation.calculate(null), false)
    assert.equal(calculation.needsLogin.value, true)
    await calculation.calculate('test-token')
    assert.equal(calculation.needsLogin.value, true)
    status = 500
    await calculation.calculate('test-token')
    assert.equal(calculation.needsLogin.value, false)
    assert.equal(calculation.failed.value, true)
    assert.equal(calculation.busy.value, false)
})

test('수령 모드로 바꿔도 가상 수령지를 자동 추가하지 않는다', t => {
    const { draft } = setup(t)
    const original = JSON.stringify(draft.plan.waypoints)
    draft.setMode('PICKUP_RETURN')
    assert.equal(JSON.stringify(draft.plan.waypoints), original)
    assert.equal(draft.plan.pickupId, null)
    assert.match(validateStep(3, draft.plan), /받을 경유지/)
    draft.plan.pickupId = draft.plan.waypoints[0].id
    draft.setMode('BRING_RETURN')
    assert.equal(draft.plan.pickupId, null)
    assert.equal(JSON.stringify(draft.plan.waypoints), original)
})

test('사용자가 편집한 경유지는 수령 모드를 왕복해도 보존한다', t => {
    const { draft } = setup(t)
    draft.plan.waypoints[0].stayMinutes = 35
    draft.setMode('PICKUP_RETURN')
    draft.plan.pickupId = draft.plan.waypoints[0].id
    const before = JSON.stringify(draft.plan.waypoints)
    draft.setMode('BRING_RETURN')
    assert.equal(JSON.stringify(draft.plan.waypoints), before)
    draft.setMode('PICKUP_RETURN')
    assert.equal(JSON.stringify(draft.plan.waypoints), before)
    assert.equal(draft.plan.pickupId, null)
})

test('도시를 바꾸면 이전 수령지 선택을 지우고 가상 수령지를 추가하지 않는다', t => {
    const { draft } = setup(t)
    draft.setMode('PICKUP_RETURN')
    draft.plan.pickupId = draft.plan.waypoints[0].id
    draft.setCity('BUSAN')
    assert.equal(draft.plan.pickupId, null)
    assert.equal(draft.plan.origin, null)
    assert.equal(draft.plan.destination, null)
    assert.equal(draft.plan.waypoints.length, 1)
    assert.equal(draft.plan.waypoints[0].place, null)
    assert.match(validateStep(3, draft.plan), /받을 경유지/)
})

test('뉴스는 기본 전체 조회이며 여행 도시와 독립적으로 지역·전체를 선택한다', async t => {
    const { draft } = setup(t)
    useAuthStore().accessToken = 'test-token'
    const get = t.mock.method(apiClient, 'get', async () => ({ data: { data: [] } }))
    const news = useNews()
    await news.load()
    assert.deepEqual(get.mock.calls.at(-1).arguments[1].params, { limit: 5 })
    draft.setCity('BUSAN')
    assert.equal(news.cityCode.value, '')
    news.cityCode.value = 'PARIS'
    await news.load()
    draft.setCity('OSAKA')
    assert.equal(news.cityCode.value, 'PARIS')
    assert.deepEqual(get.mock.calls.at(-1).arguments[1].params, { limit: 5, cityCode: 'PARIS' })
    news.cityCode.value = ''
    await news.load()
    assert.deepEqual(get.mock.calls.at(-1).arguments[1].params, { limit: 5 })
    const html = await renderToString(createSSRApp(NewsList))
    assert.match(html, /소식 지역/)
    assert.match(html, /<option value=""[^>]*selected>전체<\/option>/)
    assert.match(html, /<option value="PARIS"[^>]*>파리<\/option>/)
})

test('수령지를 삭제하면 다른 경유지를 자동 지정하지 않는다', t => {
    const { draft } = setup(t)
    draft.setMode('PICKUP_RETURN')
    const pickupId = draft.plan.waypoints[0].id
    draft.plan.pickupId = pickupId
    const index = draft.plan.waypoints.findIndex(stop => stop.id === pickupId)

    assert.ok(removeWaypoint(draft.plan, index))
    assert.equal(draft.plan.pickupId, null)
    assert.equal(draft.plan.waypoints.some(stop => stop.id === pickupId), false)
    assert.match(validateStep(3, draft.plan), /받을 경유지/)
})
