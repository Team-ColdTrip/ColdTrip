import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { apiClient } from '../src/api/client.js'
import { reviewsApi } from '../src/api/reviews.js'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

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

test('장소 상세는 AI 종합평가 문구만 표시하고 반복 라벨과 근거 목록을 숨긴다', () => {
    const view = read('src/views/PlaceDetailView.vue')
    const css = read('src/reviews/reviews.css')

    assert.match(view, /\{\{ assessment\?\.headline \}\}/)
    assert.match(view, /\{\{ assessment\?\.summary \}\}/)
    assert.equal(view.includes('assessment?.evidence'), false)
    assert.equal(view.includes('AI 장소 종합 평가</p>'), false)
    assert.equal(view.includes('기본 안내 평가</p>'), false)
    assert.equal(view.includes('실제 이용 조건은 방문 전 해당 시설에 확인해 주세요.'), false)
    assert.equal(css.includes('.review-evidence'), false)
})

test('후기 작성 UI는 안내를 한 줄로 합치고 입력 영역을 간략하게 유지한다', () => {
    const view = read('src/views/PlaceDetailView.vue')
    const css = read('src/reviews/reviews.css')

    assert.equal(view.includes('직접 경험한 내용을 다른 여행자에게 들려주세요.'), false)
    assert.equal(view.includes('작성한 후기는 공개되며 외부 AI가 분류·요약해요.'), false)
    assert.match(view, /공개 후기 · AI 분류·요약 · 개인정보 제외/)
    assert.match(view, /class="sr-only">후기 내용/)
    assert.match(view, /rows="2"/)
    assert.match(css, /\.review-compose-form textarea\s*\{[^}]*min-height:\s*72px/s)
})
