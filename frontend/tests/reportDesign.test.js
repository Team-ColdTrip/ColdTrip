import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { test } from 'node:test'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('리포트 UI는 cobalt slate 토큰과 공통 콘텐츠 폭을 사용한다', () => {
    const report = read('src/components/ReportPanel.vue')
    const simulator = read('src/views/SimulatorView.vue')
    const explore = read('src/views/ExploreView.vue')
    const css = read('src/explore/travel-check.css')
    const curve = read('src/components/temperatureCurve.css')

    for (const source of [report, simulator]) {
        assert.equal(source.includes('teal-'), false, 'teal 클래스가 남아 있으면 안 됩니다')
        assert.equal(source.includes('text-slate-500'), false, '제거된 slate-500을 쓰면 안 됩니다')
    }
    for (const token of ['#0F4C81', '#0F766E', '#92400E', '#B91C1C']) {
        assert.ok(report.includes(token), token + ' 토큰이 리포트에 필요합니다')
    }
    assert.ok(simulator.includes('max-w-6xl'), '시뮬레이터는 홈과 같은 콘텐츠 폭을 써야 합니다')
    assert.ok(explore.includes("query: { current: '1' }"), '계산 결과는 현재 리포트의 독립 페이지로 이동해야 합니다')
    assert.equal(explore.includes('travel-report-body'), false, '여행 입력 아래에 리포트를 다시 삽입하지 않아야 합니다')
    assert.ok(css.includes('width: min(100% - 48px, 1152px)'))
    assert.ok(css.includes('width: min(100%, 1152px)'))
    assert.equal(css.includes('1296px'), false)
    assert.equal(css.includes('1008px'), false)
    for (const removed of ['#64748B', '#94A3B8', '#FFFBEB', '#E0F2FE', '#7DD3FC', '#5EEAD4']) {
        assert.equal(curve.toUpperCase().includes(removed), false, removed + ' is not part of the cobalt slate palette')
    }
})


test('저장본은 없는 약 정보를 채우지 않고 차트와 공항 안내를 한 번만 보여준다', () => {
    const simulator = read('src/views/SimulatorView.vue')
    const panel = read('src/components/ReportPanel.vue')

    assert.equal(simulator.includes("medicine: 'other'"), false)
    assert.equal(simulator.includes('opened: false'), false)
    assert.equal(simulator.includes('quantity: 1'), false)
    assert.equal(simulator.includes('<AirportDeadlineNotice'), false)
    assert.equal(simulator.includes('<TemperatureCurve'), false)
    assert.equal((panel.match(/<AirportDeadlineNotice/g) ?? []).length, 1)
    assert.equal((panel.match(/<TemperatureCurve/g) ?? []).length, 1)
})

test('리포트는 대체값과 개인화 불가 상태를 AI 응답과 분리한다', () => {
    const panel = read('src/components/ReportPanel.vue')
    const explore = read('src/views/ExploreView.vue')

    assert.match(panel, /report\.degradedMode/)
    assert.match(panel, /AI 진단을 새로 만들지 않았어요/)
    assert.match(panel, /약 정보를 입력해 다시 확인하기/)
    assert.match(panel, /trimOutdoorMinutes/)
    assert.equal(explore.includes('draft.plan.pickupId = stops[0]?.id ?? null'), false)
})
