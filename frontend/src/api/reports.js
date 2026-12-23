import { apiClient } from './client.js'

const REPORT_TIMEOUT_MS = 12_000
const STATUSES = new Set(['OK', 'FALLBACK'])

function validAdvice(result) {
    return STATUSES.has(result?.status)
        && typeof result.diagnosis === 'string'
        && Array.isArray(result.sources)
        && Array.isArray(result.actions)
        && Array.isArray(result.checklist)
        && Array.isArray(result.gear?.options)
        && typeof result.gear?.recommendedId === 'string'
        && result.metrics !== null && typeof result.metrics === 'object'
}

function validAnswer(result) {
    return STATUSES.has(result?.status) && typeof result.answer === 'string' && Array.isArray(result.sources)
}

function authHeaders(accessToken) {
    return accessToken ? { Authorization: 'Bearer ' + accessToken } : {}
}

export async function requestReportAdvice(payload, accessToken, signal) {
    const response = await apiClient.post('/reports/advice', payload, {
        timeout: REPORT_TIMEOUT_MS,
        signal,
        headers: authHeaders(accessToken),
    })
    const advice = response.data?.data
    if (!validAdvice(advice)) {
        throw new Error('리포트 응답 형식을 확인할 수 없습니다.')
    }
    return advice
}

export async function requestReportAnswer(payload, accessToken, signal) {
    const response = await apiClient.post('/reports/questions', payload, {
        timeout: REPORT_TIMEOUT_MS,
        signal,
        headers: authHeaders(accessToken),
    })
    const answer = response.data?.data
    if (!validAnswer(answer)) {
        throw new Error('질문 응답 형식을 확인할 수 없습니다.')
    }
    return answer
}
