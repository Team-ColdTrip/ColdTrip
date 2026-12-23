import { apiClient } from './client.js'

async function request(path, options = {}) {
    try {
        const response = await apiClient.request({ url: `/place-reviews${path}`, timeout: 15000, ...options })
        if (response.status === 204) return null
        if (!response.data || !Object.hasOwn(response.data, 'data')) throw new Error('후기 응답을 확인할 수 없어요.')
        const result = response.data.data
        if ((options.method ?? 'GET') === 'GET') {
            const items = options.params?.page ? result?.items : result
            if (!Array.isArray(items)) throw new Error('후기 목록을 확인할 수 없어요.')
        }
        return result
    } catch (error) {
        throw Object.assign(new Error(error.response?.data?.message ?? (error.response || error.isAxiosError ? '후기를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.' : error.message)), { status: error.response?.status })
    }
}
const authorization = (token) => ({ Authorization: `Bearer ${token}` })
export const reviewsApi = {
    summaries: () => request('/summary'),
    places: () => request('/places'),
    list: (placeId) => request('', { params: { placeId } }),
    page: (placeId, page) => request('', { params: { placeId, page } }),
    create: (token, body) => request('', { method: 'POST', headers: authorization(token), data: body }),
    update: (token, id, body) => request(`/${id}`, { method: 'PATCH', headers: authorization(token), data: body }),
    remove: (token, id) => request(`/${id}`, { method: 'DELETE', headers: authorization(token) }),
}
