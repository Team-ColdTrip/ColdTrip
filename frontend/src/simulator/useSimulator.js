import { computed, getCurrentScope, onScopeDispose, ref, toRaw } from 'vue'
import { requestComparison } from '../api/simulations.js'
import { requestSimulation } from '../explore/simulation.js'
import { getTrip } from '../api/trips.js'
import { useAuthStore } from '../stores/auth.js'
import { readCurrentReport } from './currentReport.js'
import { createBusanRequest } from './busanExample.js'
import { createTokyoRequest, exampleReport } from './tokyoExample.js'

const BUSAN_TARGET_INDEX = 1
const BUSAN_FIXTURE_STAY_MINUTES = 70

function defaultPersonalization() {
    return { medicine: 'tirzepatide', opened: false, quantity: 3, cooler: 'ice' }
}

function stopStay(request, routeKey, stopIndex) {
    return request?.[routeKey]?.itinerary?.stops?.[stopIndex]?.stayMinutes
}

function validCandidate(candidate) {
    return Number.isFinite(candidate?.latitude)
        && candidate.latitude >= -90 && candidate.latitude <= 90
        && Number.isFinite(candidate?.longitude)
        && candidate.longitude >= -180 && candidate.longitude <= 180
}

function coachStopIndex(request) {
    const stops = request?.route?.itinerary?.stops
    if (!Array.isArray(stops)) return -1
    const pickupIndex = request.mode === 'PICKUP_RETURN' ? request.route.pickupIndex : null
    return stops.findIndex((_, index) => index !== pickupIndex)
}

function changeSavedPlan(request, stayMinutes, stopIndex) {
    const changed = structuredClone(toRaw(request))
    const before = structuredClone(changed.route)
    changed.route.itinerary.stops[stopIndex].stayMinutes = stayMinutes
    return { ...changed, before, route: changed.route }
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
    const savedPlan = ref(null)
    const loadingPlan = ref(false)
    const dirty = ref(false)
    const personalization = ref(defaultPersonalization())

    const appliedIndex = ref(null)
    let pending
    let planRequestId = 0

    function cancelComparison() {
        pending?.abort()
        pending = undefined
        busy.value = false
    }

    if (getCurrentScope()) {
        onScopeDispose(() => {
            planRequestId += 1
            cancelComparison()
        })
    }

    function clearReport() {
        planRequestId += 1
        loadingPlan.value = false
        cancelComparison()
        appliedIndex.value = null
        report.value = null
        comparedRequest.value = null
        dirty.value = false
        error.value = ''
        example.value = false
    }

    function planErrorMessage(failure) {
        const status = failure?.response?.status
        if (status === 401 || status === 403) return '로그인 후 저장한 계획을 불러올 수 있어요.'
        if (status === 404) return '저장한 계획을 찾을 수 없어요.'
        return '저장한 계획을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
    }

    function loadCurrentReport() {
        const current = readCurrentReport()
        clearReport()
        savedPlan.value = null
        if (!current) {
            error.value = '현재 리포트를 찾을 수 없어요. 여행 안전 체크에서 다시 계산해 주세요.'
            return false
        }
        comparedRequest.value = structuredClone(current.request)
        report.value = current.report
        personalization.value = current.personalization
        scenario.value = current.request.cityCode
        stay.value = stopStay(current.request, 'route', 0) ?? 10
        example.value = false
        fixturePlan.value = false
        dirty.value = false
        error.value = ''
        return true
    }
    async function loadSavedPlan(planId) {
        clearReport()
        savedPlan.value = null
        const requestId = ++planRequestId
        loadingPlan.value = true
        try {
            const result = await getTrip(planId)
            if (requestId !== planRequestId) return false
            if (!result?.request?.route?.itinerary || !result?.report) {
                throw new Error('저장된 계획 형식이 올바르지 않습니다.')
            }
            savedPlan.value = {
                id: result.id,
                title: result.title,
                version: result.version,
                request: structuredClone(toRaw(result.request)),
            }
            personalization.value = result.personalization ?? null
            comparedRequest.value = structuredClone(toRaw(result.request))
            report.value = result.report
            scenario.value = result.request.cityCode
            stay.value = stopStay(result.request, 'route', coachStopIndex(result.request)) ?? 10
            example.value = false
            fixturePlan.value = false
            dirty.value = false
            return true
        } catch (failure) {
            if (requestId !== planRequestId) return false
            report.value = null
            comparedRequest.value = null
            error.value = planErrorMessage(failure)
            return false
        } finally {
            if (requestId === planRequestId) loadingPlan.value = false
        }
    }

    async function runSimulation(request, submit) {
        const controller = new AbortController()
        pending = controller
        busy.value = true
        try {
            const result = await submit(request, auth.accessToken, controller.signal)
            if (pending !== controller) return false
            report.value = structuredClone(toRaw(result))
            comparedRequest.value = request
            if (savedPlan.value) dirty.value = true
            return true
        } catch (failure) {
            if (pending !== controller) return false
            const needsLogin = [401, 403].includes(failure.response?.status)
            if (failure.message === '변경할 경유지가 없습니다.') error.value = failure.message
            else error.value = needsLogin
                ? '로그인 후 다시 비교해 주세요.'
                : '비교 결과를 가져오지 못했습니다. 잠시 후 다시 시도해 주세요.'
            return false
        } finally {
            if (pending === controller) {
                pending = undefined
                busy.value = false
            }
        }
    }

    async function compare() {
        if (busy.value) return false
        const loaded = savedPlan.value
        clearReport()
        let request
        if (loaded) {
            const targetIndex = coachStopIndex(loaded.request)
            if (targetIndex < 0) {
                error.value = '변경할 경유지가 없습니다.'
                return false
            }
            request = changeSavedPlan(loaded.request, stay.value, targetIndex)
        } else {
            request = scenario.value === 'BUSAN'
                ? createBusanRequest(stay.value)
                : createTokyoRequest(stay.value)
        }
        return runSimulation(request, requestComparison)
    }

    async function recalculateCurrent(request = comparedRequest.value) {
        if (busy.value || !request) return false
        const submit = request.before ? requestComparison : requestSimulation
        return runSimulation(structuredClone(toRaw(request)), submit)
    }

    function loadTokyoExample() {
        clearReport()
        savedPlan.value = null
        scenario.value = 'TOKYO'
        stay.value = 10
        report.value = exampleReport
        personalization.value = defaultPersonalization()
        example.value = true
        fixturePlan.value = false
    }

    function loadBusanExample() {
        clearReport()
        savedPlan.value = null
        scenario.value = 'BUSAN'
        stay.value = BUSAN_FIXTURE_STAY_MINUTES
        personalization.value = defaultPersonalization()
        example.value = true
        fixturePlan.value = true
    }

    const targetStopIndex = computed(() => appliedIndex.value
        ?? (savedPlan.value ? coachStopIndex(savedPlan.value.request)
            : scenario.value === 'BUSAN' ? BUSAN_TARGET_INDEX : 0))
    const coachIndex = computed(() => savedPlan.value
        ? coachStopIndex(savedPlan.value.request)
        : scenario.value === 'BUSAN' ? BUSAN_TARGET_INDEX : -1)
    // 저장한 계획을 처음 열면 비교 전 동선(before)이 없으므로 저장된 동선의 체류 시간을 기준으로 쓴다.
    const beforeMinutes = computed(() => stopStay(
        comparedRequest.value, 'before', targetStopIndex.value)
        ?? stopStay(comparedRequest.value, 'route', targetStopIndex.value)
        ?? (scenario.value === 'BUSAN' ? 80 : 60))
    const afterMinutes = computed(() => stopStay(
        comparedRequest.value, 'route', targetStopIndex.value) ?? stay.value)
    const canSave = computed(() => Boolean(comparedRequest.value)
        && (!savedPlan.value || dirty.value))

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
        // 서버가 재계산한 대상은 첫 번째 후보뿐이다.
        const candidate = candidates[0]
        if (context.candidateId != null && candidate?.placeId !== context.candidateId) {
            return reject('다른 후보는 다시 비교한 뒤 적용해 주세요.')
        }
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
            original = structuredClone(toRaw(context.originalRequest))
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
        cancelComparison()
        appliedIndex.value = replaceIndex
        comparedRequest.value = { ...original, before, route }
        report.value = briefing.comparison
        stay.value = stayMinutes
        scenario.value = original.cityCode
        example.value = false
        fixturePlan.value = false
        dirty.value = true
        error.value = ''
        return true
    }

    return {
        stay, report, comparedRequest, busy, error, example, scenario, fixturePlan, savedPlan, loadingPlan, dirty,
        beforeMinutes, afterMinutes, coachIndex, canSave, personalization, clearReport, compare, recalculateCurrent,
        loadTokyoExample, loadBusanExample, loadSavedPlan, loadCurrentReport, applyAlternative,
    }
}
