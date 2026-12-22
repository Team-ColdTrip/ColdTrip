import { apiClient } from '../api/client.js'

export async function requestSimulation(request, accessToken, signal) {
    const response = await apiClient.post('/simulations', request, {
        signal,
        timeout: 15000,
        headers: { Authorization: 'Bearer ' + accessToken },
    })
    const report = response.data?.data
    if (!Array.isArray(report?.samples) || !Number.isFinite(report.minTempC) || !Number.isFinite(report.maxTempC)) {
        throw new Error('시뮬레이션 리포트가 필요합니다.')
    }
    return report
}
