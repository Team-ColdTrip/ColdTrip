import { apiClient } from './client.js'

async function request(path = '', options = {}) {
    try {
        const response = await apiClient.request({ url: `/hotplaces${path}`, timeout: 15000, ...options })
        if (response.status === 204) return null
        if (!response.data || !Object.hasOwn(response.data, 'data')) throw new Error('핫플레이스 응답을 확인할 수 없어요.')
        return response.data.data
    } catch (error) {
        throw Object.assign(new Error(error.response?.data?.message ?? (error.response || error.isAxiosError
            ? '핫플레이스를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.' : error.message)), { status: error.response?.status })
    }
}
const headers = token => ({ Authorization: `Bearer ${token}` })
export const hotplacesApi = {
    list: (params = {}) => request('', { params }),
    find: id => request(`/${id}`),
    create: (token, data) => request('', { method: 'POST', headers: headers(token), data }),
    update: (token, id, data) => request(`/${id}`, { method: 'PATCH', headers: headers(token), data }),
    remove: (token, id) => request(`/${id}`, { method: 'DELETE', headers: headers(token) }),
}
