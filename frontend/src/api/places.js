import { apiClient } from './client.js'

const PLACE_SEARCH_TIMEOUT_MS = 15_000
const PLACE_PHOTO_TIMEOUT_MS = 12_000

export async function searchPlaces(query, signal, onResults, contentType = null) {
    const domestic = { params: { q: query, ...(contentType ? { contentType } : {}) }, signal, timeout: PLACE_SEARCH_TIMEOUT_MS }
    const overseas = { params: { q: query }, signal, timeout: PLACE_SEARCH_TIMEOUT_MS }
    const results = await Promise.allSettled([
        ['/places', domestic],
        ['/places/autocomplete', overseas],
    ].map(async ([path, config]) => {
        const { data } = await apiClient.get(path, config)
        if (!Array.isArray(data?.data)) {
            throw new Error('Invalid place search response')
        }
        onResults(data.data, path === '/places/autocomplete')
    }))
    return { incomplete: results.some((result) => result.status === 'rejected') }
}

export async function loadPlacePhotos(places, signal) {
    const ids = [...new Set(places.filter((place) => place.source === 'GEOAPIFY')
        .map((place) => place.externalId).filter(Boolean))]
    if (!ids.length) return {}

    try {
        const { data } = await apiClient.get('/places/photos', {
            params: { placeIds: ids.join(',') },
            signal,
            timeout: PLACE_PHOTO_TIMEOUT_MS,
        })
        return data?.data ?? {}
    } catch {
        return {}
    }
}

export async function loadCityWeather(city, date, signal) {
    try {
        const { data } = await apiClient.get('/places/weather', {
            params: { city, date }, signal, timeout: PLACE_SEARCH_TIMEOUT_MS,
        })
        if (!data?.data || !Number.isFinite(data.data.temperatureCelsius)) throw new Error('Invalid weather response')
        return data.data
    } catch (error) {
        if (error.code === 'ERR_CANCELED' || error.name === 'CanceledError') throw error
        throw Object.assign(new Error('날씨를 불러오지 못했어요.'), { status: error.response?.status })
    }
}
