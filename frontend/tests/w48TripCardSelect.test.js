import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('일정 카드는 결과 보기 버튼 대신 카드 선택으로 상세를 연다', () => {
    const view = read('src/views/MyTripsView.vue')
    assert.doesNotMatch(view, />결과 보기</)
    assert.match(view, /class="trip-select[^"]*" type="button"/)
    assert.match(view, /:aria-pressed="selected\?\.id === trip\.id"/)
    assert.match(view, /@click="selectTrip\(trip\.id\)"/)
    assert.match(view, /:aria-label="trip\.title \+ ' 일정 선택'"/)
    assert.match(view, /focus-visible:ring-2/)
    assert.match(view, /hover:bg-slate-50/)
    const selectStart = view.indexOf('class="trip-select')
    const selectEnd = view.indexOf('</button>', selectStart)
    assert.doesNotMatch(view.slice(selectStart, selectEnd), /<p\b/)
    assert.doesNotMatch(view, /‘결과 보기’를 누르면/)
    assert.match(view, /목록에서 일정 카드를 누르면/)
})

test('리포트 링크 문구는 리포트 보기로 단순화하고 planId 경로를 유지한다', () => {
    const view = read('src/views/MyTripsView.vue')
    assert.doesNotMatch(view, /리포트 보기·동선 수정/)
    assert.match(view, />리포트 보기</)
    assert.match(view, /\{ path: '\/simulator', query: \{ planId: String\(trip\.id\) \} \}/)
})

test('카드 내부의 제목 수정·삭제·리포트 버튼은 카드 선택 영역 밖에 둔다', () => {
    const view = read('src/views/MyTripsView.vue')
    const selectEnd = view.indexOf('</button>', view.indexOf('class="trip-select'))
    const actionsStart = view.indexOf('<div class="mt-4 flex flex-wrap gap-2 border-t')
    assert.ok(selectEnd > 0 && actionsStart > selectEnd)
    const actions = view.slice(actionsStart)
    assert.match(actions, />리포트 보기</)
    assert.match(actions, /@click="startRename\(trip\)"/)
    assert.match(actions, /@click="confirmRemove\(trip\)"/)
    assert.doesNotMatch(actions, /selectTrip/)
})

test('상단과 빈 상태 CTA는 여행 안전 체크로 이동한다', () => {
    const view = read('src/views/MyTripsView.vue')
    assert.match(view, /to="\/explore">새 여행 안전 체크</)
    assert.match(view, /to="\/explore">여행 안전 체크 시작하기</)
})
