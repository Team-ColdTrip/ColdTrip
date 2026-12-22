import assert from 'node:assert/strict'
import test from 'node:test'

function storage() {
    const values = new Map()
    return {
        getItem: key => values.get(key) ?? null,
        setItem: (key, value) => values.set(key, value),
        removeItem: key => values.delete(key),
    }
}

globalThis.window = { sessionStorage: storage() }

const payload = {
    request: {
        cityCode: 'TOKYO', route: { itinerary: { stops: [{ stayMinutes: 45 }] } },
    },
    report: { verdict: 'SAFE', samples: [{ elapsedMinutes: 0, temperatureC: 5 }] },
    personalization: { medicine: 'tirzepatide', opened: false, quantity: 2, cooler: 'ice' },
}

test('현재 리포트는 탭 저장소에 쓰고 같은 내용을 읽는다', async () => {
    const { readCurrentReport, writeCurrentReport } = await import('../src/simulator/currentReport.js')
    const store = storage()
    assert.equal(writeCurrentReport(payload, store), true)
    assert.deepEqual(readCurrentReport(store), payload)
    assert.equal(writeCurrentReport({ report: null }, store), false)
    store.setItem('coldtrip.currentReport', '{broken')
    assert.equal(readCurrentReport(store), null)
})

test('현재 리포트는 실제 요청·결과·개인화로 시뮬레이터를 복원한다', async () => {
    const { createPinia, setActivePinia } = await import('pinia')
    setActivePinia(createPinia())
    const { writeCurrentReport } = await import('../src/simulator/currentReport.js')
    const { useSimulator } = await import('../src/simulator/useSimulator.js')
    writeCurrentReport(payload)
    const simulator = useSimulator()
    assert.equal(simulator.loadCurrentReport(), true)
    assert.deepEqual(simulator.report.value, payload.report)
    assert.equal(simulator.comparedRequest.value.cityCode, 'TOKYO')
    assert.equal(simulator.stay.value, 45)
    assert.deepEqual(simulator.personalization.value, payload.personalization)
    assert.equal(simulator.example.value, false)
})