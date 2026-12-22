import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { URL } from 'node:url'
import { simulationRequest } from '../src/explore/plan.js'

const read = path => readFileSync(new URL('../' + path, import.meta.url), 'utf8')

test('도시 변경은 프리셋 대신 빈 출발지·도착지와 빈 경유지 하나를 만든다', () => {
    const store = read('src/explore/useExplorePlan.js')
    assert.match(store, /this\.plan\.origin = null/)
    assert.match(store, /this\.plan\.destination = null/)
    assert.match(store, /waypoints = \[\{ id: \+\+this\.nextWaypointId, place: null, stayMinutes: 30 \}\]/)
    assert.doesNotMatch(store, /presetStops/)
})

test('빈 경유지 선택은 기존 슬롯을 채우고 추가 슬롯을 연속으로 만들 수 있다', () => {
    const route = read('src/explore/ExploreRoute.vue')
    assert.match(route, /function addWaypointSlot\(\)/)
    assert.match(route, /openCatalog\('stop', item\.id\)/)
    assert.match(route, /findIndex\(stop => stop\.id === targetWaypointId\.value\)/)
    assert.match(route, /waypoints\[index\]\.place = place/)
    assert.match(route, /map\(\(\{ place \}\) => place\)\.filter\(Boolean\)/)
    assert.match(route, /@click="addWaypointSlot"/)
    assert.match(route, /내 이동 순서 \(\{\{ routePlaces\.length \}\}\)/)
})
test('선택한 경유지의 순서와 체류 시간은 실제 계산 요청에도 보존한다', () => {
    const place = (title, lat, lng) => ({ title, lat, lng })
    const request = simulationRequest({
        cityCode: 'TOKYO', mode: 'BRING_RETURN',
        departureAt: '2026-12-22T08:00', recommendedArrival: '2026-12-22T11:00',
        checkInDeadline: '2026-12-22T12:00', flightAt: '2026-12-22T13:00',
        flightToHomeMinutes: 60, carriedMinutes: 0,
        conditions: { initialC: 5, lowerC: 2, upperC: 8, packC: 0, packMinutes: 240, halfMinutes: 60 },
        purchases: { totalUsd: 0, additionalJpy: 0 },
        origin: place('출발지', 35.68, 139.76), destination: place('도착지', 35.55, 139.78),
        waypoints: [
            { id: 1, place: place('경유지 A', 35.67, 139.77), stayMinutes: 30 },
            { id: 2, place: place('경유지 B', 35.66, 139.78), stayMinutes: 45 },
            { id: 3, place: place('경유지 C', 35.65, 139.79), stayMinutes: 60 },
        ],
        pickupId: null,
    })
    assert.deepEqual(request.route.itinerary.stops.map(stop => stop.title), ['경유지 A', '경유지 B', '경유지 C'])
    assert.deepEqual(request.route.itinerary.stops.map(stop => stop.stayMinutes), [30, 45, 60])
})
