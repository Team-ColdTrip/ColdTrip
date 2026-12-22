import assert from 'node:assert/strict'
import { test } from 'node:test'
import { apiClient } from '../src/api/client.js'
import { reviewsApi } from '../src/api/reviews.js'

test('공개 후기 조회와 요약 요청에 로그인 토큰을 요구하지 않는다', async t => {
    const request = t.mock.method(apiClient, 'request', async () => ({ status: 200, data: { data: [] } }))
    assert.deepEqual(await reviewsApi.list('tyo-haneda'), [])
    assert.deepEqual(await reviewsApi.summaries(), [])
    assert.equal(request.mock.calls[0].arguments[0].url, '/place-reviews')
    assert.deepEqual(request.mock.calls[0].arguments[0].params, { placeId: 'tyo-haneda' })
    assert.equal(request.mock.calls[0].arguments[0].headers, undefined)
    assert.equal(request.mock.calls[1].arguments[0].url, '/place-reviews/summary')
})

test('공유 장소 목록은 로그인 없이 서버에서 조회한다', async t => {
    const request = t.mock.method(apiClient, 'request', async () => ({ status: 200, data: { data: [] } }))
    assert.deepEqual(await reviewsApi.places(), [])
    assert.equal(request.mock.calls[0].arguments[0].url, '/place-reviews/places')
    assert.equal(request.mock.calls[0].arguments[0].headers, undefined)
})

test('작성·수정·삭제 요청에 현재 JWT를 전달하고 204 응답을 처리한다', async t => {
    const request = t.mock.method(apiClient, 'request', async config => config.method === 'DELETE'
        ? { status: 204 } : { status: 200, data: { data: { id: 7, content: config.data.content } } })
    const body = { placeId: 'tyo-haneda', content: '후기' }
    assert.equal((await reviewsApi.create('test-token', body)).content, '후기')
    assert.equal((await reviewsApi.update('test-token', 7, { content: '수정' })).content, '수정')
    assert.equal(await reviewsApi.remove('test-token', 7), null)
    assert.deepEqual(request.mock.calls.map(call => call.arguments[0].method), ['POST', 'PATCH', 'DELETE'])
    for (const call of request.mock.calls) assert.equal(call.arguments[0].headers.Authorization, 'Bearer test-token')
})

test('잘못된 목록 응답을 빈 후기처럼 처리하지 않고 오류를 알린다', async t => {
    t.mock.method(apiClient, 'request', async () => ({ status: 200, data: { data: {} } }))
    await assert.rejects(reviewsApi.list('tyo-haneda'), /후기 목록/)
})

test('작성자 권한 오류와 상태 코드를 화면에 전달한다', async t => {
    t.mock.method(apiClient, 'request', async () => {
        throw { response: { status: 403, data: { message: '본인이 작성한 후기만 변경할 수 있어요.' } } }
    })
    await assert.rejects(reviewsApi.remove('other-token', 7), error => error.status === 403 && /본인/.test(error.message))
})
