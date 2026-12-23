import { onScopeDispose, ref, watch } from 'vue'
import { simulationRequest } from './plan.js'
import { requestSimulation } from './simulation.js'

export function useExploreReport(planSource, simulate = requestSimulation) {
    const report = ref(null)
    const busy = ref(false)
    const failed = ref(false)
    const needsLogin = ref(false)
    let generation = 0

    function invalidate() {
        generation += 1
        report.value = null
        busy.value = false
        failed.value = false
        needsLogin.value = false
    }

    // 같은 단계에서 중첩된 입력을 바꿔도 이전 응답이 결과를 되살리지 못하게 한다.
    watch(planSource, invalidate, { deep: true, flush: 'sync' })
    onScopeDispose(invalidate)

    async function calculate(accessToken) {
        if (busy.value) return false
        invalidate()
        needsLogin.value = !accessToken
        if (needsLogin.value) return false
        const requestId = generation
        busy.value = true
        try {
            const result = await simulate(simulationRequest(planSource()), accessToken)
            if (requestId !== generation) return false
            report.value = result
            return true
        } catch (error) {
            if (requestId !== generation) return false
            needsLogin.value = [401, 403].includes(error.response?.status)
            failed.value = !needsLogin.value
            return false
        } finally {
            if (requestId === generation) busy.value = false
        }
    }

    return { report, busy, failed, needsLogin, invalidate, calculate }
}
