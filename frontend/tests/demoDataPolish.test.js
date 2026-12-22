import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('제외한 공유게시판 경로는 임시 화면 대신 장소 후기 화면으로 연결한다', () => {
    const router = read('src/router/index.js')
    assert.match(router, /path: '\/community', redirect: \{ name: 'reviews' \}/)
    assert.doesNotMatch(router, /RoutePlaceholderView|placeholder\('\/community'/)
    assert.equal(fs.existsSync(path.join(root, 'src/views/RoutePlaceholderView.vue')), false)
})

test('장소 프리셋과 후기 카드가 가상 수령지와 예시 후기를 실제 데이터처럼 노출하지 않는다', () => {
    const options = read('src/explore/prototypeOptions.js')
    const reviews = read('src/views/ReviewsView.vue')
    assert.doesNotMatch(options, /샘플 수령지|samplePlaces/)
    assert.doesNotMatch(reviews, /place\.exampleReview/)
    assert.doesNotMatch(reviews, /AI 요약 ·|ColdTrip 프로토타입|시연용 가상 데이터/)
})
