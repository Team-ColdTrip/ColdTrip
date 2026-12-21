import assert from 'node:assert/strict'
import test from 'node:test'
import { missingCoordinates, simulationRequest, validateStep } from '../src/explore/plan.js'

const origin = { title: '숙소', lat: 35.1, lng: 129.1 }
const destination = { title: '공항', lat: 35.17, lng: 128.94 }
const first = { id: 7, place: { title: '박물관', lat: 35.12, lng: 129.08 }, stayMinutes: 45 }
const pickup = { id: 22, place: { title: '수령 장소', lat: 35.13, lng: 129.06 }, stayMinutes: 15 }
const plan = {
    cityCode: 'BUSAN', mode: 'PICKUP_RETURN', origin, destination, waypoints: [first, pickup], pickupId: 22,
    carriedMinutes: 25, departureAt: '2026-12-22T10:00', recommendedArrival: '2026-12-22T12:00',
    checkInDeadline: '2026-12-22T13:00', flightAt: '2026-12-22T14:00', flightToHomeMinutes: 60,
    packMinutes: 240, totalUsd: 0, additionalJpy: 0,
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
