import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('공통 레이아웃은 짧은 페이지에서도 푸터를 하단에 둔다', () => {
    const app = read('src/App.vue')
    const css = read('src/auth/auth.css')
    assert.match(app, /<div class="app-content">/)
    assert.match(css, /#app\s*\{[^}]*min-height:\s*100dvh[^}]*flex-direction:\s*column/s)
    assert.match(css, /\.app-content\s*\{[^}]*flex:\s*1 1 auto/s)
    assert.match(css, /\.site-footer\s*\{[^}]*flex:\s*none/s)
})

test('홈 CTA와 내 일정 배경은 공통 팔레트와 대비 규칙을 따른다', () => {
    const home = read('src/views/HomeView.vue')
    const trips = read('src/views/MyTripsView.vue')
    assert.match(home, /home-primary-action/)
    assert.match(home, /\.home-primary-action,\s*\.home-primary-action:hover\s*\{\s*color:\s*#FFFFFF/s)
    assert.match(trips, /bg-\[#F8FAFC\]/)
    assert.match(trips, /내 콜드트립 일정/)
    assert.match(trips, /\.trip-primary-action,\s*\.trip-primary-action:hover\s*\{\s*color:\s*#FFFFFF/s)
    assert.doesNotMatch(trips, /from-teal-50|to-white/)
})

test('후쿠오카와 지도 팝업은 같은 이미지·크기 제한을 사용한다', () => {
    const options = read('src/explore/prototypeOptions.js')
    const routeMap = read('src/explore/RouteMap.vue')
    assert.match(options, /import fukuoka from '..\/assets\/cities\/fukuoka.jpg'/)
    assert.match(options, /FUKUOKA:\s*\{ country: '일본', image: fukuoka \}/)
    assert.match(routeMap, /autoPanPadding:\s*\[16, 16\]/)
    assert.match(routeMap, /maxWidth:\s*240/)
    assert.match(routeMap, /leaflet-popup-content-wrapper/)
    assert.match(routeMap, /max-width:\s*100%/)
})

test('여행 안전 체크는 공통 푸터와 같은 폭의 소식 영역을 사용한다', () => {
    const explore = read('src/views/ExploreView.vue')
    const news = read('src/news/NewsList.vue')
    const css = read('src/explore/travel-check.css')
    assert.doesNotMatch(explore, /class="travel-footer"/)
    assert.doesNotMatch(css, /\.travel-footer/)
    assert.match(news, /class="travel-news"/)
    assert.match(news, /width:\s*min\(calc\(100% - 48px\), 1152px\)/)
})

test('공통 콘텐츠 래퍼는 후기·공지의 기존 폭을 축소하지 않는다', () => {
    const css = read('src/auth/auth.css')
    assert.match(css, /\.app-content\s*\{\s*display:\s*block;\s*flex:\s*1 1 auto;\s*\}/s)
    const contentRule = css.match(/\.app-content\s*\{[^}]*\}/s)?.[0] ?? ''
    assert.doesNotMatch(contentRule, /flex-direction:\s*column/)
})
