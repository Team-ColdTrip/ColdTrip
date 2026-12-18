import { apiClient } from './client.js'

const PLACE_SEARCH_TIMEOUT_MS = 15_000

export async function searchPlaces(query, signal, onResults) {
    const config = { params: { q: query }, signal, timeout: PLACE_SEARCH_TIMEOUT_MS }
    const results = await Promise.allSettled(['/places', '/places/autocomplete'].map(async (path) => {
        const { data } = await apiClient.get(path, config)
        if (!Array.isArray(data?.data)) {
            throw new Error('Invalid place search response')
        }
        onResults(data.data)
    }))
    return { incomplete: results.some((result) => result.status === 'rejected') }
}
