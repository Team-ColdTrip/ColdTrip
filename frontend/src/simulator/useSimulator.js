import { computed, ref } from 'vue'
import { requestComparison } from '../api/simulations.js'
import { useAuthStore } from '../stores/auth.js'
import { createBusanRequest } from './busanExample.js'
import { createTokyoRequest, exampleReport } from './tokyoExample.js'

const BUSAN_TARGET_INDEX = 1
const BUSAN_FIXTURE_STAY_MINUTES = 70

function stopStay(request, routeKey, stopIndex) {
    return request?.[routeKey]?.itinerary?.stops?.[stopIndex]?.stayMinutes
}

function validCandidate(candidate) {
    return Number.isFinite(candidate?.latitude)
        && candidate.latitude >= -90 && candidate.latitude <= 90
        && Number.isFinite(candidate?.longitude)
        && candidate.longitude >= -180 && candidate.longitude <= 180
}

export function useSimulator() {
    const auth = useAuthStore()
    const stay = ref(10)
    const comparedRequest = ref(null)
    const report = ref(exampleReport)
    const busy = ref(false)
    const error = ref('')
    const example = ref(true)
    const fixturePlan = ref(false)
    const scenario = ref('TOKYO')

    function clearReport() {
        report.value = null
        comparedRequest.value = null
        error.value = ''
        example.value = false
        fixturePlan.value = false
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
        } catch (failure) {
            const needsLogin = [401, 403].includes(failure.response?.status)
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
        fixturePlan.value = false
    }

    function loadBusanExample() {
        scenario.value = 'BUSAN'
        stay.value = BUSAN_FIXTURE_STAY_MINUTES
        report.value = null
        comparedRequest.value = null
        error.value = ''
        example.value = true
        fixturePlan.value = true
    }

    const targetStopIndex = computed(() => scenario.value === 'BUSAN' ? BUSAN_TARGET_INDEX : 0)
    const beforeMinutes = computed(() => stopStay(
        comparedRequest.value, 'before', targetStopIndex.value) ?? (scenario.value === 'BUSAN' ? 80 : 60))
    const afterMinutes = computed(() => stopStay(
        comparedRequest.value, 'route', targetStopIndex.value) ?? stay.value)

    function reject(message) {
        error.value = message
        return false
    }

    /**
     * 브리핑이 비교한 계획 종류를 확인한 뒤 원본 동선을 복사해 선택한 경유지만 바꾼다.
     * 실제 계획은 originalRequest가 있어야 하며 fixture 번호를 실제 계획처럼 쓰지 않는다.
     */
    function applyAlternative(briefing, context = {}) {
        const candidates = Array.isArray(briefing?.candidates) ? briefing.candidates : []
        const candidate = context.candidateId == null
            ? candidates[0]
            : candidates.find(item => item.placeId === context.candidateId)
        if (!candidate || !briefing?.comparison?.before || !validCandidate(candidate)) {
            return reject('적용할 수 있는 대안 장소와 비교 결과가 없습니다.')
        }

        const inputType = briefing.inputType
        let original
        let replaceIndex = context.replaceStopIndex
        if (inputType === 'FIXTURE') {
            replaceIndex ??= BUSAN_TARGET_INDEX
            if (scenario.value !== 'BUSAN' || replaceIndex !== BUSAN_TARGET_INDEX) {
                return reject('개발용 예시 계획의 경유지만 교체할 수 있습니다.')
            }
            if (stay.value !== BUSAN_FIXTURE_STAY_MINUTES) {
                return reject('예시 계획은 체류 70분 기준입니다. 70분으로 맞춘 뒤 대안을 적용해 주세요.')
            }
            if (!fixturePlan.value) {
                return reject('현재 입력은 예시 계획의 원본과 달라 대안을 적용할 수 없습니다. 부산 예시를 다시 불러와 주세요.')
            }
            original = createBusanRequest(BUSAN_FIXTURE_STAY_MINUTES, BUSAN_FIXTURE_STAY_MINUTES)
        } else if (inputType === 'PLAN') {
            if (!context.originalRequest || !Number.isInteger(replaceIndex)) {
                return reject('서버가 비교한 실제 계획 원본이 연결되지 않아 대안을 적용할 수 없습니다.')
            }
            original = structuredClone(context.originalRequest)
        } else {
            return reject('비교한 계획 종류를 확인할 수 없어 대안을 적용할 수 없습니다.')
        }

        const stops = original?.route?.itinerary?.stops
        if (!Array.isArray(stops) || !Number.isInteger(replaceIndex)
            || replaceIndex < 0 || replaceIndex >= stops.length) {
            return reject('교체할 경유지 번호가 계획 범위를 벗어났습니다.')
        }
        const stayMinutes = stops[replaceIndex].stayMinutes
        if (inputType === 'FIXTURE' && stayMinutes !== BUSAN_FIXTURE_STAY_MINUTES) {
            return reject('예시 계획은 체류 70분 기준입니다. 현재 계획을 확인해 주세요.')
        }

        const before = structuredClone(original.route)
        const route = structuredClone(original.route)
        route.itinerary.stops[replaceIndex] = {
            ...route.itinerary.stops[replaceIndex],
            location: { latitude: candidate.latitude, longitude: candidate.longitude },
            placeId: candidate.placeId,
        }
        comparedRequest.value = { ...original, before, route }
        report.value = briefing.comparison
        stay.value = stayMinutes
        scenario.value = original.cityCode
        example.value = false
        fixturePlan.value = false
        error.value = ''
        return true
    }

    return {
        stay, report, comparedRequest, busy, error, example, scenario, fixturePlan,
        beforeMinutes, afterMinutes, clearReport, compare, loadTokyoExample, loadBusanExample,
        applyAlternative,
    }
}
