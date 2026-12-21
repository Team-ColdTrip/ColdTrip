import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { apiClient } from '../src/api/client.js'
import { useReportAdvice } from '../src/report/useReportAdvice.js'
import { reportActionLabel, trimOutdoorMinutes } from '../src/report/reportActions.js'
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

function deferred() {
    let resolve
    let reject
    const promise = new Promise((ok, fail) => { resolve = ok; reject = fail })
    return { promise, resolve, reject }
}

test('개인화 정보가 없으면 요청하지 않고 이전 진단을 지운다', async t => {
    setActivePinia(createPinia())
    const post = t.mock.method(apiClient, 'post', async () => ({ data: { data: advice() } }))
    let context = payload()
    const state = useReportAdvice(() => context)

    assert.equal(await state.load(), true)
    context = null
    assert.equal(await state.load(), false)
    assert.equal(state.advice.value, null)
    assert.equal(post.mock.calls.length, 1)
    assert.equal(state.error.value, '')
})

test('진단 재시도 중 이전 응답이 최신 결과를 덮지 않는다', async t => {
    setActivePinia(createPinia())
    const first = deferred()
    const second = deferred()
    let calls = 0
    t.mock.method(apiClient, 'post', () => (++calls === 1 ? first.promise : second.promise))
    const state = useReportAdvice(payload)

    const stale = state.load()
    const latest = state.load()
    second.resolve({ data: { data: advice({ diagnosis: '최신 진단' }) } })
    assert.equal(await latest, true)
    first.resolve({ data: { data: advice({ diagnosis: '오래된 진단' }) } })
    assert.equal(await stale, false)
    assert.equal(state.advice.value.diagnosis, '최신 진단')
    assert.equal(state.busy.value, false)
})

test('인증 실패 뒤 다시 시도하면 오류를 지우고 진단을 표시한다', async t => {
    setActivePinia(createPinia())
    let calls = 0
    t.mock.method(apiClient, 'post', async () => {
        calls += 1
        if (calls === 1) throw { response: { status: 401 } }
        return { data: { data: advice() } }
    })
    const state = useReportAdvice(payload)

    assert.equal(await state.load(), false)
    assert.match(state.error.value, /로그인/)
    assert.equal(await state.load(), true)
    assert.equal(state.error.value, '')
    assert.equal(state.advice.value.status, 'OK')
})

test('야외 체류 30분에서 최소 10분을 남기면 20분 줄이기로 계산한다', () => {
    const action = { kind: 'trim_outdoor', label: '야외 관광 시간 1시간 줄이기', payload: '60' }
    const stops = [{ place: { kind: 'OUTDOOR' }, stayMinutes: 30 }]

    assert.equal(trimOutdoorMinutes(action, stops), 20)
    assert.equal(reportActionLabel(action, stops), '야외 관광 시간 20분 줄이기')
    assert.equal(trimOutdoorMinutes(action, [{ place: { kind: 'OUTDOOR' }, stayMinutes: 10 }]), 0)
})
