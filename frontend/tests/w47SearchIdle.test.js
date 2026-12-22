import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('검색 전에는 카테고리 캡슐 없이 안내 이미지만 표시한다', () => {
    const route = read('src/explore/ExploreRoute.vue')
    assert.doesNotMatch(route, /travel-catalog-tools/)
    assert.match(route, /<div v-if="!searched" class="travel-catalog-guide">/)
    assert.match(route, /\/images\/explore\/search-guide\.svg/)
    assert.equal(fs.existsSync(path.join(root, 'public/images/explore/search-guide.svg')), true)
    const css = read('src/explore/travel-check.css')
    assert.doesNotMatch(css, /travel-catalog-tools/)
    assert.match(css, /\.travel-catalog-guide \{\s+min-height: 260px;/)
    assert.match(css, /\.travel-catalog \{ min-height: 340px; \}/)
})

test('검색 실행 후에만 결과를 표시하고 좌표 없는 직접 입력을 차단한다', () => {
    const route = read('src/explore/ExploreRoute.vue')
    assert.match(route, /const searched = computed\(\(\) => phase\.value !== 'idle'\)/)
    const guideEnd = route.indexOf('<template v-else>')
    assert.ok(guideEnd > route.indexOf('travel-catalog-guide'))
    const results = route.slice(guideEnd)
    assert.match(results, /phase === 'loading'/)
    assert.match(results, /phase === 'incomplete'/)
    assert.match(results, /!matches\.length && phase !== 'loading'/)
    assert.match(results, /v-for="place in matches"/)
    assert.doesNotMatch(route, /manualPlace|좌표 미확인|source: 'MANUAL'/)
    assert.match(route, /found.filter\(hasCoordinates\)/)
    assert.match(route, /if \(!hasCoordinates\(place\)\) return/)
    assert.match(route, /searched\.value \? matches\.value\.slice\(0, 32\) : \[\]\) : \[\]/)
})

test('새 검색과 탭 재진입에서 이전 결과와 선택 강조를 지운다', () => {
    const route = read('src/explore/ExploreRoute.vue')
    assert.match(route, /watch\(query, resetSearch\)/)
    assert.match(route, /phase\.value = 'loading'\s+results\.value = \[\]\s+activePlace\.value = null/)
    assert.match(route, /resetSearch\(\)\s+query\.value = ''\s+activePlace\.value = null/)
})
