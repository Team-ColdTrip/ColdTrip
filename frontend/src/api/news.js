import { apiClient } from './client.js'

export async function listNews(cityCode, signal, limit = 5) {
    const params = { limit }
    if (cityCode) params.cityCode = cityCode
    const response = await apiClient.get('/news', {
        params,
        signal,
        timeout: 10_000,
    })
    if (!Array.isArray(response.data?.data)) {
        throw new Error('뉴스 응답 형식을 확인할 수 없습니다.')
    }
    return response.data.data
}
