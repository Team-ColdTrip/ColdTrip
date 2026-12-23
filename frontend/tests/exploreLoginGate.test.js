import assert from 'node:assert/strict'
import test from 'node:test'
import { clearExploreDraft, readExploreDraft, restoreExploreDraft, saveExploreDraft } from '../src/explore/exploreDraft.js'

function fakeStorage() {
    const values = new Map()
    return {
        getItem: key => values.get(key) ?? null,
        setItem: (key, value) => values.set(key, String(value)),
        removeItem: key => values.delete(key),
    }
}

const snapshot = {
    plan: {
        cityCode: 'TOKYO',
        origin: { title: '출발지' },
        destination: { title: '공항' },
        waypoints: [{ id: 1, place: { title: '경유지' }, stayMinutes: 60 }],
    },
    nextWaypointId: 1,
    automaticPickup: null,
}

test('로그인 전 여행 입력은 복원하고 화면은 항상 1단계에서 시작한다', () => {
    const storage = fakeStorage()
    assert.equal(saveExploreDraft(snapshot, storage), true)
    assert.deepEqual(readExploreDraft(storage), { ...snapshot, step: 5 })

    const draft = { step: 1, plan: {}, nextWaypointId: 0, automaticPickup: null }
    assert.equal(restoreExploreDraft(draft, storage), true)
    assert.equal(draft.step, 1)
    assert.equal(draft.plan.cityCode, 'TOKYO')
    assert.equal(draft.plan.waypoints.length, 1)

    clearExploreDraft(storage)
    assert.equal(readExploreDraft(storage), null)
})

test('저장된 초안이 없어도 이전에 사용한 5단계 상태를 초기화한다', () => {
    const draft = { step: 5, plan: {}, nextWaypointId: 0, automaticPickup: null }
    assert.equal(restoreExploreDraft(draft, fakeStorage()), false)
    assert.equal(draft.step, 1)
})
test('손상된 초안은 복원하지 않는다', () => {
    const storage = fakeStorage()
    storage.setItem('coldtrip.explorePendingReport', '{"plan":{"cityCode":"TOKYO"}}')
    assert.equal(readExploreDraft(storage), null)
    const draft = { step: 1, plan: {}, nextWaypointId: 0, automaticPickup: null }
    assert.equal(restoreExploreDraft(draft, storage), false)
    assert.equal(draft.step, 1)
})
