import assert from 'node:assert/strict'
import test from 'node:test'
import { setImmediate } from 'node:timers/promises'
import { apiClient } from '../src/api/client.js'
import { loadCityWeather, loadPlacePhotos, searchPlaces, searchNearbyPlaces } from '../src/api/places.js'

function mockProviders(context) {
    const previousAdapter = apiClient.defaults.adapter
    const requests = new Map()
    apiClient.defaults.adapter = (config) => new Promise((resolve, reject) => {
        requests.set(config.url, { config, resolve, reject })
    })
    context.after(() => { apiClient.defaults.adapter = previousAdapter })
    return requests
}

test('publishes the fast provider result while the other request is pending', async (context) => {
    const requests = mockProviders(context)
    const received = []
    const stations = [{ title: '부산역' }]
    let complete = false

    const search = searchPlaces('부산역', undefined, (places) => received.push(places)).then((result) => {
        complete = true
        return result
    })
    assert.equal(requests.get('/places').config.timeout, 15_000)
    assert.equal(requests.get('/places/autocomplete').config.timeout, 15_000)
    requests.get('/places').resolve({ data: { data: stations } })
    await setImmediate()

    assert.deepEqual(received, [stations])
    assert.equal(complete, false)

    requests.get('/places/autocomplete').reject(new Error('Request timed out'))
    assert.deepEqual(await search, { incomplete: true })
    assert.deepEqual(received, [stations])
})

test('discards a malformed response while keeping valid results', async (context) => {
    const requests = mockProviders(context)
    const received = []
    const landmarks = [{ title: '에펠탑' }]

    const search = searchPlaces('에펠탑', undefined, (places) => received.push(places))
    requests.get('/places').resolve({ data: { data: 'unexpected value' } })
    requests.get('/places/autocomplete').resolve({ data: { data: landmarks } })

    assert.deepEqual(await search, { incomplete: true })
    assert.deepEqual(received, [landmarks])
})

test('loads one photo batch per search results page and keeps failed lookups optional', async (context) => {
    const requests = mockProviders(context)
    const signal = new globalThis.AbortController().signal
    const photos = loadPlacePhotos([
        { source: 'GEOAPIFY', externalId: '51ab12' },
        { source: 'GEOAPIFY', externalId: '51ab34' },
        { source: 'GEOAPIFY', externalId: '51ab12' },
        { source: 'TOUR_API', externalId: '129' },
    ], signal)

    const request = requests.get('/places/photos')
    assert.deepEqual(request.config.params, { placeIds: '51ab12,51ab34' })
    assert.equal(request.config.signal, signal)
    request.reject(new Error('Commons lookup timed out'))
    assert.deepEqual(await photos, {})
    assert.deepEqual(await loadPlacePhotos([{ title: 'No OSM association' }], signal), {})
    assert.equal(requests.size, 1)
})

test('sends contentType only to domestic search and loads city weather', async (context) => {
    const requests = mockProviders(context)
    const search = searchPlaces('해운대', undefined, () => {}, 12)
    assert.deepEqual(requests.get('/places').config.params, { q: '해운대', contentType: 12 })
    assert.deepEqual(requests.get('/places/autocomplete').config.params, { q: '해운대' })
    requests.get('/places').resolve({ data: { data: [] } })
    requests.get('/places/autocomplete').resolve({ data: { data: [] } })
    assert.deepEqual(await search, { incomplete: false })

    const weather = loadCityWeather('TOKYO', '2026-12-22', undefined)
    assert.deepEqual(requests.get('/places/weather').config.params, { city: 'TOKYO', date: '2026-12-22' })
    requests.get('/places/weather').resolve({ data: { data: { temperatureCelsius: 12.4, degradedMode: false } } })
    assert.equal((await weather).temperatureCelsius, 12.4)
})
test('주변 장소 검색은 현재 동선 좌표와 장소 유형을 전달한다', async t => {
    const get = t.mock.method(apiClient, 'get', async () => ({ data: { data: [{ title: '약국' }] } }))
    const result = await searchNearbyPlaces({ lat: 35.68, lng: 139.76 }, 'MEDICAL', undefined)
    assert.equal(result[0].title, '약국')
    assert.equal(get.mock.calls[0].arguments[0], '/places/nearby')
    assert.deepEqual(get.mock.calls[0].arguments[1].params, { lat: 35.68, lng: 139.76, category: 'MEDICAL' })
})

test('국내 도시 검색은 지역을 좁힌 국내 검색과 Google Places를 함께 호출한다', async (context) => {
    const requests = mockProviders(context)
    const search = searchPlaces('해운대', undefined, () => {}, 12, null, 'BUSAN')
    assert.deepEqual([...requests.keys()].sort(), ['/places', '/places/autocomplete'])
    assert.deepEqual(requests.get('/places').config.params, { q: '해운대', city: 'BUSAN', contentType: 12 })
    assert.deepEqual(requests.get('/places/autocomplete').config.params, { q: '해운대' })
    requests.get('/places').resolve({ data: { data: [] } })
    requests.get('/places/autocomplete').resolve({ data: { data: [] } })
    assert.deepEqual(await search, { incomplete: false })
})

test('해외 도시 검색은 해외 엔드포인트만 호출한다', async (context) => {
    const requests = mockProviders(context)
    const search = searchPlaces('난바', undefined, () => {}, null, { lat: 34.69, lng: 135.5 }, 'OSAKA')
    assert.deepEqual([...requests.keys()], ['/places/autocomplete'])
    assert.deepEqual(requests.get('/places/autocomplete').config.params, { q: '난바', lat: 34.69, lng: 135.5 })
    requests.get('/places/autocomplete').resolve({ data: { data: [] } })
    assert.deepEqual(await search, { incomplete: false })
})
