import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { URL } from 'node:url'

const read = path => readFileSync(new URL('../' + path, import.meta.url), 'utf8')

test('여행지·시각 단계에서 출발지와 도착지를 같은 장소 선택 모달로 연결한다', () => {
    const questions = read('src/explore/ExploreQuestions.vue')
    assert.match(questions, /endpointOptions = \[/)
    assert.match(questions, /key: 'origin'/)
    assert.match(questions, /key: 'destination'/)
    assert.match(questions, /draft\.plan\[endpointTarget\.value\] = place/)
    assert.match(questions, /<PlaceAddDialog/)
    assert.match(questions, /@add="selectEndpoint"/)
})

test('초안 복원 함수가 저장 여부와 관계없이 첫 단계를 적용한다', () => {
    const drafts = read('src/explore/exploreDraft.js')
    assert.match(drafts, /export function restoreExploreDraft[\s\S]*?draft\.step = 1/)
    assert.doesNotMatch(drafts, /draft\.step = 5/)
})
