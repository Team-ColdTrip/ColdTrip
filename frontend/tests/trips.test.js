import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { apiClient } from '../src/api/client.js'
import { useTrips } from '../src/simulator/useTrips.js'
import { useSimulator } from '../src/simulator/useSimulator.js'
import { exampleReport } from '../src/simulator/tokyoExample.js'
import { saveTrip } from '../src/api/trips.js'

function response(data) {
    return { data: { data } }
}

test('예시를 제외하고 실제 비교에 성공한 입력만 저장한다', async t => {
    setActivePinia(createPinia())
    const view = useSimulator()
    assert.equal(view.comparedRequest.value, null)
    const post = t.mock.method(apiClient, 'post', async () => response(exampleReport))
    await view.compare()
    await saveTrip('도쿄', view.comparedRequest.value)
    const [url, body] = post.mock.calls[1].arguments
    assert.equal(url, '/my-trips')
    assert.deepEqual(body, { title: '도쿄', request: post.mock.calls[0].arguments[1] })
    view.clearReport()
    assert.equal(view.comparedRequest.value, null)
})

test('409 후 최신 버전으로 다시 조회하고 수정된 버전으로 삭제한다', async t => {
    setActivePinia(createPinia())
    const view = useTrips()
    let row = { id: 3, version: 0, title: '도쿄' }
    t.mock.method(apiClient, 'get', async url => response(url === '/my-trips' ? [row] : row))
    const patch = t.mock.method(apiClient, 'patch', async (_, body) => {
        if (body.version !== row.version) throw { response: { status: 409 } }
        return response({ ...row, title: body.title, version: row.version + 1 })
    })
    const remove = t.mock.method(apiClient, 'delete', async () => {})
    await view.loadTrips()
    await view.selectTrip(3)
    row = { ...row, version: 1 }
    assert.equal(await view.rename(3, '새 제목'), false)
    assert.equal(view.needsRefresh.value, true)
    await view.refresh()
    assert.equal(await view.rename(3, '새 제목'), true)
    assert.equal(patch.mock.calls[1].arguments[1].version, 1)
    await view.remove(3)
    assert.equal(remove.mock.calls[0].arguments[1].params.version, 2)
    assert.equal(view.selected.value, null)
    assert.equal(view.trips.value.length, 0)
})
