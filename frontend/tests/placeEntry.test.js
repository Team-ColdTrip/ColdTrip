import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import test from 'node:test'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('장소 추가는 검색·주변·지도 직접 지정을 제공한다', () => {
    const dialog = read('src/components/PlaceAddDialog.vue')
    assert.match(dialog, /장소 검색/)
    assert.match(dialog, /주변에서 찾기/)
    assert.match(dialog, /지도에서 직접 지정/)
    assert.match(dialog, /map\.on\('click'/)
    assert.match(dialog, /pin\.on\('dragend'/)
    assert.match(dialog, /source: 'CUSTOM'/)
    assert.match(dialog, /externalId: crypto\.randomUUID\(\)/)
})

test('현장 후기는 새 장소를 저장한 뒤 해당 상세 후기 화면으로 이동한다', () => {
    const reviews = read('src/views/ReviewsView.vue')
    assert.match(reviews, /새 장소 후기 쓰기/)
    assert.match(reviews, /resolvePlace\(place\)/)
    assert.match(reviews, /state: \{ placePreview: detail \}/)
    assert.match(reviews, /<PlaceAddDialog/)
    assert.match(reviews, /reviewsApi\.places\(\)/)
    assert.doesNotMatch(reviews, /import \{[^}]*places[^}]*\} from '\.\.\/reviews\/catalog\.js'/)
})
