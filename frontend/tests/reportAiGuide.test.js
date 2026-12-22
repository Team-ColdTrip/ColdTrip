import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import test from 'node:test'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const panel = fs.readFileSync(path.join(root, 'src/components/ReportPanel.vue'), 'utf8')

test('AI 안내는 현재 리포트 데이터·Java 판정 역할·대체 동작을 설명한다', () => {
    assert.match(panel, /사용 데이터와 판정 방식/)
    assert.match(panel, /aiDataItems/)
    assert.match(panel, /연결된 공식 출처 \{\{ aiSourceCount \}\}건/)
    assert.match(panel, /AI는 그 결과와 공식 출처 안에서/)
    assert.match(panel, /advice\.status === 'OK' \? 'AI 생성' : '대체 문구'/)
})

test('AI 질문은 여러 줄 입력과 명확한 전송 동작을 제공한다', () => {
    assert.match(panel, /<textarea id="report-question"[\s\S]*?rows="3"/)
    assert.match(panel, /@keydown\.ctrl\.enter\.prevent="submitQuestion"/)
    assert.match(panel, /질문 보내기/)
    assert.match(panel, /\.report-question-form textarea[\s\S]*?min-height:\s*88px/)
})