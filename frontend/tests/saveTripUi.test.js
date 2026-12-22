import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const source = fs.readFileSync(path.join(root, 'src/components/SaveTrip.vue'), 'utf8')

test('저장 카드는 콜드트립 일정 용어와 간결한 입력 동선을 사용한다', () => {
    assert.match(source, /이 콜드트립 일정 저장하기/)
    assert.match(source, /콜드트립 일정 저장/)
    assert.match(source, /\+ ' 콜드트립 일정'/)
    assert.match(source, /현재 동선과 계산 결과를 내 콜드트립 일정에 보관해요/)
    assert.doesNotMatch(source, /SAVE SNAPSHOT|UPDATE MY TRIP|안전 일정/)
    assert.match(source, /@media \(max-width: 600px\)/)
})