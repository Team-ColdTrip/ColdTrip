import { ref } from 'vue'
import { requestComparison } from '../api/simulations.js'
import { useAuthStore } from '../stores/auth.js'
import { createBusanRequest } from './busanExample.js'
import { createTokyoRequest, exampleReport } from './tokyoExample.js'

export function useSimulator() {
    const auth = useAuthStore()
    const stay = ref(10)
    const comparedRequest = ref(null)
    const report = ref(exampleReport)
    const busy = ref(false)
    const error = ref('')
    const example = ref(true)
    const scenario = ref('TOKYO')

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
            const request = scenario.value === 'BUSAN'
                ? createBusanRequest(stay.value)
                : createTokyoRequest(stay.value)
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

    function loadTokyoExample() {
        scenario.value = 'TOKYO'
        stay.value = 10
        report.value = exampleReport
        comparedRequest.value = null
        error.value = ''
        example.value = true
    }

    function loadBusanExample() {
        scenario.value = 'BUSAN'
        stay.value = 70
        clearReport()
    }

    // S02 고정 계획과 같은 70분 요청을 복사하고 후보 좌표만 바꾼다.
    function applyAlternative(briefing) {
        const candidate = briefing?.candidates?.[0]
        if (!candidate || !briefing.comparison?.before) return false
        const original = createBusanRequest(70)
        const route = structuredClone(original.route)
        route.itinerary.stops[1].location = {
            latitude: candidate.latitude,
            longitude: candidate.longitude,
        }
        comparedRequest.value = {
            ...original,
            before: structuredClone(original.route),
            route,
        }
        report.value = briefing.comparison
        stay.value = 70
        scenario.value = 'BUSAN'
        example.value = false
        error.value = ''
        return true
    }

    return { stay, report, comparedRequest, busy, error, example, scenario, clearReport,
        compare, loadTokyoExample, loadBusanExample, applyAlternative }
}
