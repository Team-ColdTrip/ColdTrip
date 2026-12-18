import { apiClient } from './client.js'

const BRIEFING_TIMEOUT_MS = 11_000
const STATUSES = new Set(['OK', 'NO_CANDIDATES', 'FALLBACK'])

function validReport(report) {
    return Array.isArray(report?.samples)
        && Number.isFinite(report.minTempC)
        && Number.isFinite(report.maxTempC)
}

function validBriefing(result) {
    return STATUSES.has(result?.status)
        && Array.isArray(result.candidates)
        && validReport(result.comparison)
        && typeof result.reason === 'string'
        && Array.isArray(result.sources)
}

export async function requestBriefing(planId, body, accessToken, signal) {
    const response = await apiClient.post('/plans/' + planId + '/ai-briefings', body, {
        timeout: BRIEFING_TIMEOUT_MS,
        signal,
        headers: accessToken ? { Authorization: 'Bearer ' + accessToken } : {},
    })
    const briefing = response.data?.data
    if (!validBriefing(briefing)) {
        throw new Error('브리핑 응답 형식을 확인할 수 없습니다.')
    }
    return briefing
}
