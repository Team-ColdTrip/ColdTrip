import { getCurrentScope, onScopeDispose, ref } from 'vue'
import { requestReportAdvice, requestReportAnswer } from '../api/reports.js'
import { useAuthStore } from '../stores/auth.js'

/** 리포트 여정·약·장비 선택으로 AI 진단과 질문 답변을 불러온다. 이전 응답은 무시한다. */
export function useReportAdvice(payload) {
    const auth = useAuthStore()
    const advice = ref(null)
    const busy = ref(false)
    const error = ref('')
    const answers = ref([])
    const asking = ref(false)
    const answerError = ref('')
    let generation = 0
    let pending
    let pendingAnswer

    function reset() {
        generation += 1
        pending?.abort()
        pendingAnswer?.abort()
        pending = undefined
        pendingAnswer = undefined
        busy.value = false
        asking.value = false
        advice.value = null
        error.value = ''
        answers.value = []
        answerError.value = ''
    }

    if (getCurrentScope()) {
        onScopeDispose(reset)
    }

    async function load() {
        const body = payload()
        reset()
        if (!body) return false
        const requestId = generation
        const controller = new AbortController()
        pending = controller
        busy.value = true
        try {
            const result = await requestReportAdvice(body, auth.accessToken, controller.signal)
            if (requestId !== generation) return false
            advice.value = result
            return true
        } catch (failure) {
            if (requestId !== generation || controller.signal.aborted) return false
            error.value = failure?.response?.status === 401
                ? '로그인 후 AI 리포트를 확인할 수 있어요.'
                : 'AI 리포트를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
            return false
        } finally {
            if (requestId === generation) busy.value = false
        }
    }

    async function ask(question) {
        const text = String(question ?? '').trim()
        if (text.length < 2) {
            answerError.value = '두 글자 이상 입력해 주세요.'
            return false
        }
        const body = payload()
        if (!body) {
            pendingAnswer?.abort()
            pendingAnswer = undefined
            asking.value = false
            answerError.value = ''
            return false
        }
        pendingAnswer?.abort()
        const requestId = generation
        const controller = new AbortController()
        pendingAnswer = controller
        asking.value = true
        answerError.value = ''
        try {
            const result = await requestReportAnswer({ ...body, question: text }, auth.accessToken, controller.signal)
            if (requestId !== generation) return false
            answers.value = [{
                question: text, answer: result.answer, status: result.status, sources: result.sources,
            }, ...answers.value].slice(0, 4)
            return true
        } catch {
            if (requestId !== generation || controller.signal.aborted) return false
            answerError.value = '답변을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
            return false
        } finally {
            if (requestId === generation) asking.value = false
        }
    }

    return { advice, busy, error, answers, asking, answerError, load, ask, reset }
}
