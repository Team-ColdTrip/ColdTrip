import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('로그인 완료는 홈으로 이동하고 여행 진입은 예시 리포트를 거치지 않는다', () => {
    const auth = read('src/auth/EmailAuthView.vue')
    const router = read('src/router/index.js')
    const trips = read('src/views/MyTripsView.vue')
    assert.match(auth, /await router\.replace\(\{ name: 'home' \}\)/)
    assert.doesNotMatch(auth, /loginDestination/)
    assert.match(router, /beforeEnter: to =>[\s\S]*?to\.query\.planId[\s\S]*?: \{ name: 'explore' \}/)
    assert.equal((trips.match(/to="\/explore"/g) ?? []).length, 2)
    assert.doesNotMatch(trips, /to="\/simulator"|시뮬레이터로 이동|새 일정 비교하기/)
    assert.match(trips, /여행지와 약 정보를 입력하고 나만의 안전 리포트를 만들어 보세요/)
})