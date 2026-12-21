import { ref } from 'vue'
import { requestComparison } from '../api/simulations.js'
import { useAuthStore } from '../stores/auth.js'
import { createTokyoRequest, exampleReport } from './tokyoExample.js'

export function useSimulator() {
    const auth = useAuthStore()
    const stay = ref(10)
    const comparedRequest = ref(null)
    const report = ref(exampleReport)
    const busy = ref(false)
    const error = ref('')
    const example = ref(true)

    // 체류 시간이 바뀌면 이전 조건으로 받은 결과는 더 이상 유효하지 않다.
    function clearReport() {
        report.value = null
        comparedRequest.value = null
        error.value = ''
        example.value = false
    }

    async function compare() {
        if (busy.value) return
        clearReport()
        busy.value = true
        try {
            const request = createTokyoRequest(stay.value)
            report.value = await requestComparison(request, auth.accessToken)
            comparedRequest.value = request
        } catch (e) {
            const needsLogin = [401, 403].includes(e.response?.status)
            error.value = needsLogin
                ? '로그인 후 다시 비교해 주세요.'
                : '비교 결과를 가져오지 못했습니다. 잠시 후 다시 시도해 주세요.'
        } finally {
            busy.value = false
        }
    }

    return { stay, report, comparedRequest, busy, error, example, clearReport, compare }
}
