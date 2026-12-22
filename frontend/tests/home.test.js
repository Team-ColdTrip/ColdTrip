import assert from 'node:assert/strict'
import { test } from 'node:test'
import { HOME_CITIES, startHref } from '../src/home/homeContent.js'
import { travelCity } from '../src/explore/travelCities.js'

test('홈 도시 카드는 모두 지원 도시이며 체크 주소를 만든다', () => {
    assert.ok(HOME_CITIES.length >= 4)
    for (const city of HOME_CITIES) {
        assert.equal(travelCity(city.code), city.code)
        assert.ok(city.name.length > 0)
        assert.ok(city.tip.length > 0)
        assert.equal(startHref(city.code), '/explore?city=' + city.code + '&start=destination')
    }
})

test('지원하지 않는 도시 코드도 주소로 만들 수 있다', () => {
    assert.equal(startHref('TOKYO'), '/explore?city=TOKYO&start=destination')
})
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const homeViewPath = path.join(path.dirname(fileURLToPath(import.meta.url)), '../src/views/HomeView.vue')

test('홈 화면은 cobalt slate 팔레트 토큰만 사용한다', () => {
    const source = fs.readFileSync(homeViewPath, 'utf8')
    for (const removed of ['#0D9488', '#D97706', '#0369A1', 'text-slate-500']) {
        assert.equal(source.includes(removed), false, removed + ' is not part of the cobalt slate palette')
    }
    for (const token of ['#0F4C81', '#0F766E', '#92400E', '#CCFBF1', '#FEF3C7']) {
        assert.ok(source.includes(token), token + ' should be used on the home screen')
    }
})
