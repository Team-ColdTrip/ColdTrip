import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const source = fs.readFileSync(path.join(root, 'src/news/NewsList.vue'), 'utf8')

test('여행 소식은 한국어 제목과 실제 본문 요약을 직접 표시한다', () => {
    assert.match(source, /item\.titleKo \|\| item\.title/)
    assert.match(source, /v-if="item\.summaryKo"/)
    assert.match(source, /공개 기관의 최신 안내를 한국어로 간단히 읽고/)
})