import { apiClient } from './client.js'

export async function searchPlaces(query, signal) {
    const params = { q: query }
    const results = await Promise.allSettled([
        apiClient.get('/places', { params, signal }),
        apiClient.get('/places/autocomplete', { params, signal }),
    ])
    return {
        places: results.flatMap((result) => result.status === 'fulfilled' ? result.value.data.data : []),
        incomplete: results.some((result) => result.status === 'rejected'),
    }
}
