import { apiClient } from './client.js'

export async function searchPlaces(query, signal, onResults) {
    const params = { q: query }
    const results = await Promise.allSettled(['/places', '/places/autocomplete'].map(async (path) => {
        const response = await apiClient.get(path, { params, signal })
        onResults(response.data.data)
    }))
    return { incomplete: results.some((result) => result.status === 'rejected') }
}
