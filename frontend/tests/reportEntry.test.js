import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import test from 'node:test'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('안전 체크 결과는 하단 삽입 대신 현재 리포트의 독립 페이지로 이동한다', () => {
    const explore = read('src/views/ExploreView.vue')
    const router = read('src/router/index.js')
    const trips = read('src/views/MyTripsView.vue')
    assert.match(explore, /writeCurrentReport\(/)
    assert.match(explore, /router\.push\(\{ path: '\/simulator', query: \{ current: '1' \} \}\)/)
    assert.doesNotMatch(explore, /<ReportPanel/)
    assert.match(router, /to\.query\.current === '1'/)
    assert.match(trips, /리포트 보기·동선 수정/)
})