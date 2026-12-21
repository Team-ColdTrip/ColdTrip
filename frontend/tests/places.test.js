import assert from 'node:assert/strict'
import test from 'node:test'
import { setImmediate } from 'node:timers/promises'
import { apiClient } from '../src/api/client.js'
import { loadPlacePhotos, searchPlaces } from '../src/api/places.js'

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
