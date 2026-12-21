import { apiClient } from './client.js'
import { useAuthStore } from '../stores/auth.js'

export async function listNews(cityCode, signal, limit = 5) {
    const token = useAuthStore().accessToken
    if (!token) {
        throw Object.assign(new Error('로그인이 필요합니다.'), { response: { status: 401 } })
    }
    const params = { limit }
    if (cityCode) params.cityCode = cityCode
    const response = await apiClient.get('/news', {
        params,
        signal,
        timeout: 10_000,
        headers: { Authorization: 'Bearer ' + token },
    })
    if (!Array.isArray(response.data?.data)) {
        throw new Error('뉴스 응답 형식을 확인할 수 없습니다.')
    }
    return response.data.data
}
