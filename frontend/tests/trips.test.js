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

function deferred() {
    let resolve
    let reject
    const promise = new Promise((done, fail) => {
        resolve = done
        reject = fail
    })
    return { promise, resolve, reject }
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

test('수정 응답보다 늦게 도착한 낮은 버전 상세를 버리고 최신 상세를 다시 읽는다', async t => {
    setActivePinia(createPinia())
    const view = useTrips()
    let row = { id: 1, version: 0, title: '이전 제목', createdAt: '2026-12-18T00:00:00' }
    const staleDetail = deferred()
    let detailCalls = 0
    t.mock.method(apiClient, 'get', async url => {
        if (url === '/my-trips') return response([row])
        detailCalls += 1
        return detailCalls === 1 ? staleDetail.promise : response(row)
    })
    t.mock.method(apiClient, 'patch', async (_, body) => {
        assert.equal(body.version, row.version)
        row = { ...row, title: body.title, version: row.version + 1 }
        return response(row)
    })
    const remove = t.mock.method(apiClient, 'delete', async () => {})

    await view.loadTrips()
    const pendingSelect = view.selectTrip(1)
    assert.equal(await view.rename(1, '새 제목'), true)
    staleDetail.resolve(response({ ...row, title: '이전 제목', version: 0 }))
    await pendingSelect

    assert.equal(detailCalls, 2)
    assert.equal(view.trips.value[0].title, '새 제목')
    assert.equal(view.trips.value[0].version, 1)
    assert.equal(view.selected.value.title, '새 제목')
    assert.equal(view.selected.value.version, 1)
    assert.equal(await view.rename(1, '다음 제목'), true)
    assert.equal(remove.mock.calls.length, 0)
    await view.remove(1)
    assert.equal(remove.mock.calls[0].arguments[1].params.version, 2)
})

test('재확인 필요 일정은 최신 조건으로 다시 계산해 스냅샷과 버전을 갱신한다', async t => {
    setActivePinia(createPinia())
    const view = useTrips()
    const request = { cityCode: 'TOKYO', mode: 'BRING_RETURN' }
    const personalization = { medicine: 'tirzepatide', opened: false, quantity: 3, cooler: 'ice' }
    const stale = {
        id: 3, title: '도쿄 일정', version: 0, createdAt: '2026-12-23T00:00:00',
        status: 'STALE', request, personalization, report: exampleReport,
    }
    t.mock.method(apiClient, 'get', async url => response(url === '/my-trips'
        ? [{ id: stale.id, title: stale.title, version: stale.version, createdAt: stale.createdAt }]
        : stale))
    const patch = t.mock.method(apiClient, 'patch', async () => response({
        ...stale, version: 1, status: 'CURRENT',
    }))

    await view.loadTrips()
    await view.selectTrip(stale.id)
    assert.equal(view.selected.value.status, 'STALE')

    assert.equal(await view.recheck(), true)
    assert.equal(patch.mock.calls[0].arguments[0], '/my-trips/3')
    assert.deepEqual(patch.mock.calls[0].arguments[1], {
        title: '도쿄 일정',
        request,
        version: 0,
        personalization,
    })
    assert.equal(view.selected.value.status, 'CURRENT')
    assert.equal(view.selected.value.version, 1)
    assert.equal(view.trips.value[0].version, 1)
    assert.match(view.notice.value, /최신 조건을 반영해 일정을 업데이트했어요/)
})

test('상세 조회 뒤 제목이 수정되면 이미 읽은 상세를 최신 내용으로 바꾼다', async t => {
    setActivePinia(createPinia())
    const view = useTrips()
    let row = { id: 2, version: 0, title: '처음 제목', createdAt: '2026-12-18T00:00:00' }
    t.mock.method(apiClient, 'get', async url => response(url === '/my-trips' ? [row] : row))
    t.mock.method(apiClient, 'patch', async (_, body) => {
        row = { ...row, title: body.title, version: row.version + 1 }
        return response(row)
    })

    await view.loadTrips()
    await view.selectTrip(2)
    await view.rename(2, '바뀐 제목')

    assert.equal(view.selected.value.title, '바뀐 제목')
    assert.equal(view.selected.value.version, 1)
    assert.equal(view.trips.value[0].title, '바뀐 제목')
})

test('다른 일정을 선택하면 늦게 도착한 이전 상세 응답을 무시한다', async t => {
    setActivePinia(createPinia())
    const view = useTrips()
    const rows = [
        { id: 1, version: 0, title: '첫 일정', createdAt: '2026-12-18T00:00:00' },
        { id: 2, version: 0, title: '둘째 일정', createdAt: '2026-12-18T00:00:00' },
    ]
    const firstDetail = deferred()
    t.mock.method(apiClient, 'get', async url => {
        if (url === '/my-trips') return response(rows)
        return url.endsWith('/1') ? firstDetail.promise : response(rows[1])
    })

    await view.loadTrips()
    const pendingFirst = view.selectTrip(1)
    await view.selectTrip(2)
    firstDetail.resolve(response(rows[0]))
    await pendingFirst

    assert.equal(view.selected.value.id, 2)
    assert.equal(view.selected.value.title, '둘째 일정')
})

test('삭제 뒤 늦게 도착한 상세 응답은 목록과 선택 상태를 되살리지 않는다', async t => {
    setActivePinia(createPinia())
    const view = useTrips()
    const row = { id: 4, version: 0, title: '삭제할 일정', createdAt: '2026-12-18T00:00:00' }
    const lateDetail = deferred()
    t.mock.method(apiClient, 'get', async url => response(url === '/my-trips' ? [row] : lateDetail.promise))
    t.mock.method(apiClient, 'delete', async () => {})

    await view.loadTrips()
    const pendingSelect = view.selectTrip(4)
    await view.remove(4)
    lateDetail.resolve(response(row))
    await pendingSelect

    assert.equal(view.selected.value, null)
    assert.equal(view.trips.value.length, 0)
})

test('인증이 필요하면 로그인 상태를 세우고 다음 조회를 시작하면 지운다', async t => {
    setActivePinia(createPinia())
    const view = useTrips()
    let attempts = 0
    t.mock.method(apiClient, 'get', async () => {
        attempts += 1
        if (attempts === 1) throw { response: { status: 401 } }
        return response([])
    })

    await view.loadTrips()
    assert.equal(view.needsLogin.value, true)
    assert.equal(view.error.value, '로그인 후 다시 시도해 주세요.')

    await view.loadTrips()
    assert.equal(view.needsLogin.value, false)
    assert.equal(view.error.value, '')
})
