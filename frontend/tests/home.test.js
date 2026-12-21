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
        assert.equal(startHref(city.code), '/explore?city=' + city.code)
    }
})

test('지원하지 않는 도시 코드도 주소로 만들 수 있다', () => {
    assert.equal(startHref('TOKYO'), '/explore?city=TOKYO')
})
