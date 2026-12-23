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

test('지도 동선 장소의 후기 요약은 카드 전체 폭에서 줄 제한 없이 표시한다', () => {
    const route = read('src/explore/ExploreRoute.vue')
    const css = read('src/explore/travel-check.css')
    const badge = css.match(/\.travel-review-badge\s*\{[^}]*\}/s)?.[0] ?? ''

    assert.match(route, /travel-review-badge-meta/)
    assert.match(route, /travel-review-badge-summary/)
    assert.match(route, /travel-review-badge-summary">\{\{ reviewInfoFor\(place\)\.aiSummary \}\}/)
    assert.match(route, /<\/div>\s*<div v-if="reviewInfoFor\(place\)" class="travel-review-badge"/)
    assert.doesNotMatch(badge, /-webkit-line-clamp|overflow:\s*hidden/)
    assert.match(badge, /overflow-wrap:\s*anywhere/)
})

test('공통 콘텐츠 래퍼는 후기·공지의 기존 폭을 축소하지 않는다', () => {
    const css = read('src/auth/auth.css')
    assert.match(css, /\.app-content\s*\{\s*display:\s*block;\s*flex:\s*1 1 auto;\s*\}/s)
    const contentRule = css.match(/\.app-content\s*\{[^}]*\}/s)?.[0] ?? ''
    assert.doesNotMatch(contentRule, /flex-direction:\s*column/)
})

test('타이포그래피 토큰으로 폰트·굵기·크기를 한곳에서 정한다', () => {
    const css = read('src/auth/auth.css')
    assert.match(css, /@font-face\s*\{[^}]*font-family:\s*Pretendard/s)
    assert.match(css, /--font-sans:\s*Pretendard/)
    assert.match(css, /--fs-body:\s*15px/)
    assert.match(css, /--fw-bold:\s*700/)
    assert.doesNotMatch(css, /font-family:\s*'IBM Plex Sans KR'/)
    const travel = read('src/explore/travel-check.css')
    assert.doesNotMatch(travel, /IBM Plex Sans KR|ui-monospace/)
    assert.match(travel, /font-family:\s*var\(--font-sans\)/)
    for (const file of ['src/auth/auth.css', 'src/explore/travel-check.css', 'src/reviews/reviews.css', 'src/notices/notices.css']) {
        assert.doesNotMatch(read(file), /font-size:\s*\d+(?:\.\d+)?px/, file)
        assert.doesNotMatch(read(file), /font-weight:\s*\d{3};/, file)
    }
})

test('내비게이션 활성 항목과 내 정보는 글자 색 변화로 표시한다', () => {
    const css = read('src/auth/auth.css')
    assert.match(css, /\.site-nav a\.router-link-exact-active[^{]*\{[^}]*color:\s*var\(--brand\)/s)
    assert.match(css, /\.site-nav a:hover\s*\{[^}]*color:\s*var\(--brand\)/s)
    assert.match(css, /\.profile-link:hover\s*\{[^}]*color:\s*var\(--brand\)/s)
    assert.match(css, /\.profile-link\s*\{[^}]*border:\s*0|\{\s*[^}]*border-radius:\s*8px/s)
})

test('리포트 상단 이동은 같은 모양의 버튼 두 개로 제공한다', () => {
    const simulator = read('src/views/SimulatorView.vue')
    const buttons = simulator.match(/class="report-top-nav-button"/g) ?? []
    assert.equal(buttons.length, 2)
    assert.match(simulator, /\.report-top-nav-button\s*\{[^}]*font-size:\s*var\(--fs-small\)/s)
    assert.match(simulator, /\.report-top-nav-button svg\s*\{/s)
})

test('기본 요소 스타일은 레이어 안에 두어 Tailwind 유틸리티를 덮지 않는다', () => {
    const css = read('src/auth/auth.css')
    const baseStart = css.indexOf('@layer base {')
    assert.ok(baseStart > 0)
    const base = css.slice(baseStart)
    assert.match(base, /\bbody\s*\{[^}]*font-size:\s*var\(--fs-body\)/s)
    assert.doesNotMatch(css, /^button,\s*input\s*\{\s*font:\s*inherit/m)
})

test('AI가 동선을 확정하면 지도 단계를 거치지 않고 리포트를 만든다', () => {
    const explore = read('src/views/ExploreView.vue')
    assert.match(explore, /reportPending/)
    assert.match(explore, /steps\[0\] === 5 && steps\[1\] !== 'edit'/)
    assert.match(explore, /travel-report-pending/)
})

test('홈 도시 카드의 도착지 시작은 현재 흐름의 도착지 지도로 연결된다', () => {
    const explore = read('src/views/ExploreView.vue')
    const questions = read('src/explore/ExploreQuestions.vue')
    assert.match(explore, /route\.query\.start === 'destination'/)
    assert.match(explore, /:start-endpoint="startEndpoint"/)
    assert.match(questions, /startEndpoint:\s*\{\s*type:\s*String/)
    assert.match(questions, /openEndpoint\(props\.startEndpoint,\s*true\)/)
})

test('동선 화면은 정의되지 않은 이전 분기 변수를 참조하지 않는다', () => {
    const route = read('src/explore/ExploreRoute.vue')
    assert.doesNotMatch(route, /props\.endpoint|\bplannedDuration\b/)
    assert.doesNotMatch(route, /v-if="(?:!)?endpoint"|\{\s*\[endpoint\]/)
})

test('AI 미리보기의 장소 행과 하단 버튼은 같은 높이로 정렬된다', () => {
    const quickSetup = read('src/explore/QuickSetup.vue')
    assert.match(quickSetup, /\.location > button\s*\{[^}]*display:\s*inline-flex[^}]*height:\s*40px[^}]*min-height:\s*40px/s)
    assert.match(quickSetup, /\.actions > button\s*\{[^}]*display:\s*inline-flex[^}]*min-height:\s*46px/s)
})

test('로그인 히어로 제목은 흰색이며 리포트 안내 문구는 간결하게 표시한다', () => {
    const css = read('src/auth/auth.css')
    const auth = read('src/auth/EmailAuthView.vue')

    assert.match(css, /\.auth-intro h1\s*\{[^}]*color:\s*var\(--white\)/s)
    assert.match(auth, /로그인·가입하면 설정한 일정이 계정에 저장되고 안전 리포트가 바로 열려요\./)
})
