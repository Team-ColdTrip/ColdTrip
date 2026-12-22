import assert from 'node:assert/strict'
import test from 'node:test'
import { apiClient } from '../src/api/client.js'
import { placeDetail, resolvePlace } from '../src/api/places.js'

test('장소 상세와 검색 결과 등록 요청을 공개 API로 보낸다', async t => {
    const request = t.mock.method(apiClient, 'request', async config => ({
        status: 200,
        data: { data: { placeId: config.method === 'POST' ? 'TOUR_API:123' : 'tyo-haneda', title: '장소' } },
    }))

    assert.equal((await placeDetail('tyo-haneda')).placeId, 'tyo-haneda')
    assert.equal((await resolvePlace({
        source: 'TOUR_API', externalId: '123', title: '해운대', kind: 'OUTDOOR',
        cityCode: 'BUSAN', address: '부산', lat: 35.1, lng: 129.1, photo: { url: 'https://example.com/a.jpg' },
    })).placeId, 'TOUR_API:123')

    const first = request.mock.calls[0].arguments[0]
    assert.equal(first.url, '/places/tyo-haneda')
    assert.equal(first.headers, undefined)
    const second = request.mock.calls[1].arguments[0]
    assert.equal(second.url, '/places/resolve')
    assert.equal(second.method, 'POST')
    assert.deepEqual(second.data, {
        source: 'TOUR_API', externalId: '123', title: '해운대', category: null, placeType: 'OUTDOOR',
        cityCode: 'BUSAN', address: '부산', lat: 35.1, lng: 129.1, imageUrl: 'https://example.com/a.jpg',
    })
})
