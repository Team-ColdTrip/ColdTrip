import { apiClient } from './client.js'

const PLACE_SEARCH_TIMEOUT_MS = 15_000
const PLACE_PHOTO_TIMEOUT_MS = 12_000

export async function searchPlaces(query, signal, onResults) {
    const config = { params: { q: query }, signal, timeout: PLACE_SEARCH_TIMEOUT_MS }
    const results = await Promise.allSettled(['/places', '/places/autocomplete'].map(async (path) => {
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
