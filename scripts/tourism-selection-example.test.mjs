import assert from 'node:assert/strict'
import { test } from 'node:test'
import { assertRoutePlaces, selectRoutePlaces } from './tourism-selection-example.mjs'

const places = [
    { id: 'BUSAN-AIRPORT', cityCode: 'BUSAN', kind: 'AIRPORT', title: '김해국제공항' },
    { id: 'BUSAN-STAY-1', cityCode: 'BUSAN', kind: 'STAY', title: '호텔 A' },
    { id: 'BUSAN-STAY-2', cityCode: 'BUSAN', kind: 'STAY', title: '호텔 B' },
    { id: 'TOKYO-STAY', cityCode: 'TOKYO', kind: 'STAY', title: '도쿄 호텔' },
]

test('배열을 섞어도 안정 ID와 공항 유형으로 같은 장소를 고른다', () => {
    const selection = { cityCode: 'BUSAN', originId: 'BUSAN-STAY-1', pickupId: 'BUSAN-STAY-2', airportId: 'BUSAN-AIRPORT' }
    const original = assertRoutePlaces(selectRoutePlaces(places, selection))
    const reversed = assertRoutePlaces(selectRoutePlaces([...places].reverse(), selection))

    assert.equal(original.origin.id, 'BUSAN-STAY-1')
    assert.equal(original.pickup.id, 'BUSAN-STAY-2')
    assert.equal(original.airport.id, 'BUSAN-AIRPORT')
    assert.deepEqual(original, reversed)
})

test('ID를 생략하면 공항이 하나일 때만 유형으로 찾고 출발·수령지는 자동 지정하지 않는다', () => {
    const selection = selectRoutePlaces(places, { cityCode: 'BUSAN' })
    assert.equal(selection.airport.id, 'BUSAN-AIRPORT')
    assert.equal(selection.origin, null)
    assert.equal(selection.pickup, null)
    assert.throws(() => assertRoutePlaces(selection), /origin, pickup/)
})

test('다른 도시의 ID를 섞지 않는다', () => {
    const selection = selectRoutePlaces(places, { cityCode: 'BUSAN', originId: 'TOKYO-STAY', pickupId: 'BUSAN-STAY-1' })
    assert.equal(selection.origin, null)
    assert.equal(selection.pickup.id, 'BUSAN-STAY-1')
})
