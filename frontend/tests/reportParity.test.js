import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import { createPinia, setActivePinia } from 'pinia'
import { apiClient } from '../src/api/client.js'
import { useSimulator } from '../src/simulator/useSimulator.js'
import { exampleReport } from '../src/simulator/tokyoExample.js'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('시뮬레이터는 공통 리포트에 개인화·타임라인·편집 이벤트를 연결한다', () => {
    const simulator = read('src/views/SimulatorView.vue')
    const panel = read('src/components/ReportPanel.vue')
    assert.match(simulator, /:context="reportContext"/)
    assert.match(simulator, /:stops="reportStops"/)
    assert.match(simulator, /:editable="true"/)
    assert.match(simulator, /@scenario-change="changeScenario"/)
    assert.match(simulator, /@add-place="addPlace"/)
    assert.match(simulator, /:show-save="canSave" :save-request="comparedRequest" :saved-plan="savedPlan"/)
    assert.doesNotMatch(simulator, /import SaveTrip/)
    assert.ok(panel.indexOf('quickSaveTrip') > 0 && panel.indexOf('일정 저장') < panel.indexOf('조건 다시 고르기'),
        '일정 저장 버튼은 리포트 상단의 조건 다시 고르기 옆에 있어야 합니다')
    assert.doesNotMatch(panel, /<SaveTrip/)
    assert.doesNotMatch(simulator, /v-if="report && reportContext"/)
    assert.doesNotMatch(simulator, /SimulationComparison|체류 시간에 따른 온도 변화|변경 전후 비교/)
    assert.match(panel, /class="report-layout"/)
    assert.match(panel, /PlaceAddDialog/)
    assert.match(panel, /scenario-change/)
    assert.match(panel, /change-stay/)
    assert.match(panel, /\.report-main-column > \*, \.report-side-column > \*/)
    const travelCss = read('src/explore/travel-check.css')
    assert.doesNotMatch(travelCss, /\.travel-navigation\s*\{[^}]*border-block:/s)
})

test('what-if와 편집은 현재 요청을 유지한 채 Spring 재계산을 호출한다', async t => {
    setActivePinia(createPinia())
    const simulator = useSimulator()
    const post = t.mock.method(apiClient, 'post', async () => ({ data: { data: exampleReport } }))
    await simulator.compare()
    const current = simulator.comparedRequest.value
    current.modifiers = { flightDelayHours: 2, heatwaveDeltaC: 5, securityDelayMinutes: 40 }
    current.route.itinerary.stops[0].stayMinutes = 30

    assert.equal(await simulator.recalculateCurrent(), true)
    const request = post.mock.calls.at(-1).arguments[1]
    assert.deepEqual(request.modifiers, { flightDelayHours: 2, heatwaveDeltaC: 5, securityDelayMinutes: 40 })
    assert.equal(request.route.itinerary.stops[0].stayMinutes, 30)
})

test('저장 계획의 개인화는 별도 응답 필드로 복원된다', async t => {
    setActivePinia(createPinia())
    const request = {
        cityCode: 'TOKYO', mode: 'PICKUP_RETURN', departureAt: '2026-12-16T10:00:00',
        schedule: { recommendedArrival: '2026-12-16T11:00:00', checkInDeadline: '2026-12-16T12:00:00' },
        flightAt: '2026-12-16T13:00:00', flightToHomeMinutes: 60, carriedMinutes: 0,
        conditions: { initialC: 5, lowerC: 2, upperC: 8, packC: 5, packMinutes: 240, halfMinutes: 60 },
        purchases: { totalUsd: 0, additionalJpy: 0 },
        route: { pickupIndex: 0, itinerary: { start: { latitude: 1, longitude: 1 }, stops: [{ location: { latitude: 2, longitude: 2 }, stayMinutes: 10 }], airport: { latitude: 3, longitude: 3 } } },
        before: null,
    }
    const detail = {
        id: 31, title: '도쿄', version: 2, createdAt: '2026-12-21T09:00:00', request,
        report: exampleReport, status: 'CURRENT',
        personalization: { medicine: 'tirzepatide', opened: false, quantity: 3, cooler: 'medical' },
    }
    t.mock.method(apiClient, 'get', async () => ({ data: { data: detail } }))
    const simulator = useSimulator()
    assert.equal(await simulator.loadSavedPlan(31), true)
    assert.deepEqual(simulator.personalization.value, detail.personalization)
    assert.deepEqual(simulator.savedPlan.value, { id: 31, title: '도쿄', version: 2, request })
})
