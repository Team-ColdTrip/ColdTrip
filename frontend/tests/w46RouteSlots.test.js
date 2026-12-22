import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { URL } from 'node:url'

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