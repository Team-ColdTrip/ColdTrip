import { ref, unref } from 'vue'
import { requestBriefing } from '../api/briefings.js'
import { useAuthStore } from '../stores/auth.js'

function errorMessage(error) {
    const status = error?.response?.status
    if (status === 401 || status === 403) return '로그인 후 대안을 확인할 수 있어요.'
    if (status === 404) return '여행 계획을 찾을 수 없어요.'
    if (status === 409) return '계획이 바뀌었어요. 최신 계획을 다시 불러와 주세요.'
    if (status === 400) return '질문과 교체할 경유지를 확인해 주세요.'
    if (error?.code === 'ECONNABORTED') return '응답이 늦어 기본 비교 결과만 유지했어요.'
    return '실내 대안을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
}

export function useRouteCoach(options = {}) {
    const auth = useAuthStore()
    const question = ref(options.initialQuestion ?? '부산에서 야외 체류를 줄이고 싶어요')
    const briefing = ref(null)
    const busy = ref(false)
    const error = ref('')
    let pending
    let generation = 0

    function cancel() {
        generation += 1
        pending?.abort()
        pending = undefined
        busy.value = false
        briefing.value = null
        error.value = ''
    }

    async function ask() {
        if (question.value.trim().length < 2) {
            error.value = '하고 싶은 변경을 두 글자 이상 입력해 주세요.'
            return false
        }
        pending?.abort()
        const request = new AbortController()
        const requestId = ++generation
        pending = request
        briefing.value = null
        error.value = ''
        busy.value = true
        try {
            const result = await requestBriefing(
                unref(options.planId ?? 9001),
                {
                    question: question.value.trim(),
                    replaceStopIndex: unref(options.replaceStopIndex ?? 1),
                    planVersion: unref(options.planVersion ?? 0),
                },
                auth.accessToken,
                request.signal,
            )
            if (requestId !== generation || pending !== request) return false
            briefing.value = result
            return true
        } catch (failure) {
            if (request.signal.aborted || requestId !== generation) return false
            error.value = errorMessage(failure)
            return false
        } finally {
            if (requestId === generation && pending === request) {
                pending = undefined
                busy.value = false
            }
        }
    }

    function apply() {
        if (!briefing.value?.candidates?.length) return false
        options.onApply?.(briefing.value)
        cancel()
        return true
    }

    return { question, briefing, busy, error, ask, apply, cancel }
}
