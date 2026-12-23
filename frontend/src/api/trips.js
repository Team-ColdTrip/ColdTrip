import { apiClient } from './client.js'
import { useAuthStore } from '../stores/auth.js'

// 인증 토큰은 매 요청 시점의 Pinia 상태에서 읽는다. 로그인 전후에도 최신 토큰을 쓴다.
function requestConfig() {
    const token = useAuthStore().accessToken
    return {
        timeout: 20000,
        headers: token ? { Authorization: 'Bearer ' + token } : {},
    }
}

function dataOf(response) {
    return response.data?.data
}

export async function listTrips() {
    return dataOf(await apiClient.get('/my-trips', requestConfig()))
}

export async function getTrip(tripId) {
    return dataOf(await apiClient.get('/my-trips/' + tripId, requestConfig()))
}

export async function saveTrip(title, request, personalization = null) {
    const body = { title, request, ...(personalization ? { personalization } : {}) }
    const response = await apiClient.post('/my-trips', body, requestConfig())
    return dataOf(response)
}

export async function updateTrip(tripId, title, request, version, personalization = null) {
    const body = { title, request, version, ...(personalization ? { personalization } : {}) }
    const response = await apiClient.patch(`/my-trips/${tripId}`, body, requestConfig())
    return dataOf(response)
}

export async function renameTrip(tripId, title, version) {
    const response = await apiClient.patch('/my-trips/' + tripId, { title, version }, requestConfig())
    return dataOf(response)
}

export async function deleteTrip(tripId, version) {
    const config = requestConfig()
    await apiClient.delete('/my-trips/' + tripId, {
        ...config,
        params: { version },
    })
}
