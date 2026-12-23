import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { URL } from 'node:url'

const read = path => readFileSync(new URL('../' + path, import.meta.url), 'utf8')

test('여행 안전 체크의 카드 선택 표시는 하나의 원형 체크 배지를 사용한다', () => {
    const questions = read('src/explore/ExploreQuestions.vue')
    const route = read('src/explore/ExploreRoute.vue')
    const css = read('src/explore/travel-check.css')
    assert.doesNotMatch(questions, /travel-city-selected|travel-selected|travel-card-tick/)
    assert.doesNotMatch(css, /\.travel-city-selected|\.travel-selected|\.travel-card-tick/)
    assert.equal((questions.match(/class="travel-choice-check"/g) ?? []).length, 4)
    assert.equal((questions.match(/class="travel-choice-check travel-choice-check-inline"/g) ?? []).length, 1)
    assert.match(route, /travel-choice-check travel-choice-check-inline/)
    assert.match(css, /\.travel-choice-check \{\s+position: absolute;/)
    assert.match(css, /\.travel-option-media \{ position: relative;/)
    assert.match(css, /\.travel-choice-check-inline \{ position: static;/)
})

test('선택 체크는 이미지나 전용 열에 배치하고 텍스트 위에 겹치지 않는다', () => {
    const questions = read('src/explore/ExploreQuestions.vue')
    assert.equal((questions.match(/<div class="travel-option-media">/g) ?? []).length, 3)
    for (const block of questions.split('<div class="travel-option-media">').slice(1)) {
        const mediaEnd = block.indexOf('</div>')
        assert.ok(block.slice(0, mediaEnd).includes('travel-choice-check'))
    }
})

test('직접 설정 입력은 설명 위치에 배치하고 안내 문구를 제거한다', () => {
    const questions = read('src/explore/ExploreQuestions.vue')
    const css = read('src/explore/travel-check.css')
    assert.doesNotMatch(questions, /<button[^>]*class="travel-cooler-card/)
    assert.match(questions, /class="travel-cooler-select-surface"/)
    const customStart = questions.indexOf('v-if="option.id === customCooler.id"')
    const customEnd = questions.indexOf('</template>', customStart)
    const customBranch = questions.slice(customStart, customEnd)
    assert.match(customBranch, /class="travel-custom-cooling"/)
    assert.doesNotMatch(customBranch, /option\.detail/)
    assert.match(css, /\.travel-cooler-select-surface \{\s+position: absolute;/)
    assert.match(css, /\.travel-custom-cooling \{\s+min-width: 0;\s+margin: 0;\s+border: 0;/)
    assert.match(css, /grid-template-columns: repeat\(2, minmax\(0, 1fr\)\)/)
})
