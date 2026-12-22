import assert from 'node:assert/strict'
import test from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { hasCoordinates, maxTripMinutes, missingCoordinates, simulationRequest, validateCoolingConditions, validateStep } from '../src/explore/plan.js'
import { useExplorePlan } from '../src/explore/useExplorePlan.js'

const origin = { title: '숙소', lat: 35.1, lng: 129.1 }
const destination = { title: '공항', lat: 35.17, lng: 128.94 }
const first = { id: 7, place: { title: '박물관', lat: 35.12, lng: 129.08 }, stayMinutes: 45 }
const pickup = { id: 22, place: { title: '수령 장소', lat: 35.13, lng: 129.06 }, stayMinutes: 15 }
const plan = {
    cityCode: 'BUSAN', mode: 'PICKUP_RETURN', origin, destination, waypoints: [first, pickup], pickupId: 22,
    carriedMinutes: 25, departureAt: '2026-12-22T10:00', recommendedArrival: '2026-12-22T12:00',
    checkInDeadline: '2026-12-22T13:00', flightAt: '2026-12-22T14:00', flightToHomeMinutes: 60,
    packMinutes: 240, packC: 0, totalUsd: 0, additionalJpy: 0,
}

test('keeps edited stay times and resolves the pickup index after a waypoint is removed', () => {
    const initial = simulationRequest(plan)
    assert.equal(initial.route.pickupIndex, 1)
    assert.deepEqual(initial.route.itinerary.stops.map((stop) => stop.stayMinutes), [45, 15])
    assert.equal(initial.carriedMinutes, 0)

    const afterRemoval = { ...plan, waypoints: [pickup] }
    assert.equal(validateStep(3, afterRemoval), '')
    assert.equal(simulationRequest(afterRemoval).route.pickupIndex, 0)
    assert.match(validateStep(3, { ...plan, waypoints: [first] }), /약을 받을 경유지/)
})

test('sends carry duration without a pickup stop for bring mode', () => {
    const bringPlan = { ...plan, mode: 'BRING_RETURN', waypoints: [] }
    assert.equal(validateStep(2, bringPlan), '')
    const request = simulationRequest(bringPlan)
    assert.equal(request.carriedMinutes, 25)
    assert.equal(request.route.pickupIndex, null)
    assert.deepEqual(request.route.itinerary.stops, [])
})

test('keeps manual places in the plan and detects missing coordinates and invalid inputs before simulation', () => {
    const manual = { ...plan, origin: { title: '직접 입력', lat: null, lng: null } }
    assert.equal(validateStep(2, manual), '')
    assert.deepEqual(missingCoordinates(manual), ['직접 입력'])
    assert.match(validateStep(3, { ...plan, waypoints: [{ ...pickup, stayMinutes: 1.5 }] }), /정수/)
    assert.match(validateStep(4, { ...plan, flightAt: '2026-12-22T12:30' }), /순서/)
    assert.equal(validateStep(4, plan), '')
})


test('serializes custom cooling conditions and rejects invalid time and temperature', () => {
    const custom = { ...plan, cooler: 'custom', packMinutes: 137, packC: -2.5, halfMinutes: 60 }
    assert.equal(validateStep(4, custom), '')
    assert.deepEqual(simulationRequest(custom).conditions, {
        initialC: 5, lowerC: 2, upperC: 8, packMinutes: 137, packC: -2.5, halfMinutes: 60,
    })
    for (const packMinutes of [-1, 1.5, maxTripMinutes + 1, '']) {
        assert.match(validateCoolingConditions({ ...custom, packMinutes }), /유지 시간/)
    }
    for (const packC of ['', Infinity, NaN]) {
        assert.match(validateCoolingConditions({ ...custom, packC }), /냉매 온도/)
    }
    assert.equal(validateCoolingConditions({ ...custom, packMinutes: 0, packC: 0 }), '')
})

test('keeps custom coolant values when switching to and from a preset cooler', () => {
    setActivePinia(createPinia())
    const draft = useExplorePlan()
    draft.setCity('TOKYO')
    Object.assign(draft.plan, { cooler: 'ice', packMinutes: 240, packC: 0, halfMinutes: 60 })
    draft.setCooler('custom')
    draft.plan.packMinutes = 137
    draft.plan.packC = -2.5

    draft.setCooler('medical')
    assert.equal(draft.plan.packMinutes, 600)
    assert.equal(draft.plan.packC, 4)
    assert.equal(draft.plan.customPackMinutes, 137)
    assert.equal(draft.plan.customPackC, -2.5)

    draft.setCooler('custom')
    assert.equal(draft.plan.packMinutes, 137)
    assert.equal(draft.plan.packC, -2.5)
    assert.equal(draft.plan.halfMinutes, 60)
})

test('장소 좌표는 유한한 위도와 경도 범위 안에서만 선택할 수 있다', () => {
    assert.equal(hasCoordinates({ lat: 0, lng: 0 }), true)
    for (const point of [null, {}, { lat: null, lng: 0 }, { lat: 91, lng: 20 },
        { lat: -12, lng: -181 }, { lat: NaN, lng: 0 }, { lat: 0, lng: Infinity }]) {
        assert.equal(hasCoordinates(point), false)
    }
})

test('기본 구간은 항공 시각과 연착을 제외하고 기존 일정은 유지한다', () => {
    setActivePinia(createPinia())
    assert.equal(useExplorePlan().plan.includeFlight, false)
    const ground = { ...plan, includeFlight: false, flightAt: '', modifiers: { flightDelayHours: 2 } }
    assert.equal(validateStep(4, ground), '')
    assert.equal(simulationRequest(ground).schedule, null)
    assert.equal(simulationRequest(ground).flightToHomeMinutes, 0)
    assert.equal(simulationRequest(ground).modifiers.flightDelayHours, 0)
    assert.equal(simulationRequest(plan).flightAt, plan.flightAt)
})
