import assert from 'node:assert/strict'
import test from 'node:test'
import { apiClient } from '../src/api/client.js'
import { hotplacesApi } from '../src/api/hotplaces.js'

test('핫플레이스 목록은 필터를 쿼리로 보내고 쓰기 요청에 JWT를 붙인다', async t => {
    const request = t.mock.method(apiClient, 'request', async config => config.method === 'DELETE'
        ? { status: 204 } : { status: 200, data: { data: [] } })
    assert.deepEqual(await hotplacesApi.list({ city: 'BUSAN', category: 'MEDICAL' }), [])
    assert.equal(request.mock.calls[0].arguments[0].url, '/hotplaces')
    assert.deepEqual(request.mock.calls[0].arguments[0].params, { city: 'BUSAN', category: 'MEDICAL' })
    await hotplacesApi.remove('token', 3)
    assert.equal(request.mock.calls[1].arguments[0].headers.Authorization, 'Bearer token')
    assert.equal(request.mock.calls[1].arguments[0].method, 'DELETE')
})
