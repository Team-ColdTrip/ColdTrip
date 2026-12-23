import { apiClient } from './client.js'

function hasReportFields(result) {
    return Array.isArray(result?.samples)
        && Number.isFinite(result.minTempC)
        && Number.isFinite(result.maxTempC)
}

export async function requestComparison(request, accessToken, signal) {
    const response = await apiClient.post('/simulations', request, {
        signal,
        timeout: 15000,
        headers: accessToken ? { Authorization: 'Bearer ' + accessToken } : {},
    })

    // Axios의 data 안에 서버가 감싼 data가 한 번 더 있다.
    const report = response.data.data
    if (!hasReportFields(report) || !hasReportFields(report.before)) {
        throw new Error('변경 전후 리포트가 필요합니다.')
    }
    return report
}
