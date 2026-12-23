import { apiClient } from '../api/client.js'

async function request(url, options = {}) {
    let response
    try {
        response = await apiClient.request({ baseURL: '/api/auth', url, ...options })
    } catch (error) {
        const payload = error.response?.data
        const message = payload?.fieldErrors?.[0]?.message
            ?? payload?.message
            ?? (error.response ? '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
                : '서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요.')
        throw Object.assign(new Error(message), { status: error.response?.status ?? 0 })
    }
    if (response.status === 204) return null
    if (!response.data || !Object.hasOwn(response.data, 'data')) {
        throw new Error('서버 응답을 확인할 수 없어요. 잠시 후 다시 시도해 주세요.')
    }
    return response.data.data
}

async function socialPost(path, data) {
    const { headerName, token } = await request('/csrf')
    return request(path, { method: 'POST', data, headers: { [headerName]: token } })
}

function authenticated(path, method, token, data) {
    return request(path, { method, data, headers: { Authorization: `Bearer ${token}` } })
}

export const accountApi = {
    profile: (token) => authenticated('/me', 'GET', token),
    signup: (body) => request('/signup', { method: 'POST', data: body }),
    login: (body) => request('/login', { method: 'POST', data: body }),
    changePassword: (token, body) => authenticated('/me/password', 'PATCH', token, body),
    logout: (token) => authenticated('/logout', 'POST', token),
    update: (token, body) => authenticated('/me', 'PATCH', token, body),
    withdraw: (token) => authenticated('/me', 'DELETE', token),
    providers: () => request('/social/providers'),
    startSocial: (provider) => socialPost(`/social/${provider}/start`),
    exchangeSocial: (code) => socialPost('/social/exchange', { code }),
}
