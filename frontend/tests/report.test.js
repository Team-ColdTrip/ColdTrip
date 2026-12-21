import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { apiClient } from '../src/api/client.js'
import { useReportAdvice } from '../src/report/useReportAdvice.js'
import { useAuthStore } from '../src/stores/auth.js'

function advice(overrides = {}) {
    return {
        status: 'OK',
        diagnosis: '부산 일정은 위험 판정이에요.',
        sources: [],
        actions: [{ id: 'act-gear', label: '바꾸기', impactPreview: '미리보기', kind: 'switch_gear', payload: 'medical' }],
        checklist: [{ id: 'chk-carryon', text: '기내 가방', urgent: true }],
        gear: { recommendedId: 'medical', summary: '추천', options: [{ id: 'medical', recommended: true }] },
        metrics: { totalMinutes: 180 },
        ...overrides,
    }
}

function answer(overrides = {}) {
    return { status: 'OK', answer: '기내 가방에 들고 타세요.', sources: [], ...overrides }
}

const payload = () => ({
    plan: { cityCode: 'BUSAN' }, medicine: 'tirzepatide', opened: false, quantity: 3, cooler: 'ice',
})

test('리포트 진단과 질문 답변을 불러온다', async t => {
    setActivePinia(createPinia())
    useAuthStore().accessToken = 'test-token'
    const post = t.mock.method(apiClient, 'post', async url => ({
        data: { data: url === '/reports/advice' ? advice() : answer() },
    }))
    const state = useReportAdvice(payload)

    assert.equal(await state.load(), true)
    assert.equal(state.advice.value.status, 'OK')
    assert.equal(state.busy.value, false)
    const [adviceUrl, adviceBody, adviceConfig] = post.mock.calls[0].arguments
    assert.equal(adviceUrl, '/reports/advice')
    assert.equal(adviceBody.medicine, 'tirzepatide')
    assert.equal(adviceConfig.headers.Authorization, 'Bearer test-token')

    assert.equal(await state.ask('위탁 수하물은 괜찮나요?'), true)
    assert.equal(state.answers.value[0].question, '위탁 수하물은 괜찮나요?')
    const [questionUrl, questionBody] = post.mock.calls[1].arguments
    assert.equal(questionUrl, '/reports/questions')
    assert.equal(questionBody.question, '위탁 수하물은 괜찮나요?')
})

test('리포트 응답 형식이 다르면 오류로 처리한다', async t => {
    setActivePinia(createPinia())
    const post = t.mock.method(apiClient, 'post', async () => ({ data: { data: { status: 'BROKEN' } } }))
    const state = useReportAdvice(payload)

    assert.equal(await state.load(), false)
    assert.ok(state.error.value.length > 0)
    assert.equal(state.advice.value, null)
    assert.equal(post.mock.calls.length, 1)
})

test('두 글자 미만 질문은 보내지 않는다', async t => {
    setActivePinia(createPinia())
    const post = t.mock.method(apiClient, 'post', async () => ({ data: { data: answer() } }))
    const state = useReportAdvice(payload)

    assert.equal(await state.ask('냉'), false)
    assert.equal(post.mock.calls.length, 0)
    assert.ok(state.answerError.value.length > 0)
})
