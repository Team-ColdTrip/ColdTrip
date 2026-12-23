<script setup>
import '../reviews/reviews.css'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { cities, types, exampleFor } from '../reviews/catalog.js'
import ReviewIcon from '../reviews/ReviewIcon.vue'
import PlaceAddDialog from '../components/PlaceAddDialog.vue'
import { reviewsApi } from '../api/reviews.js'
import { resolvePlace } from '../api/places.js'
import { useAuthStore } from '../stores/auth.js'

const route = useRoute()
const router = useRouter()
const account = useAuthStore()
const placeRows = ref([])
const unavailable = ref(false)
const loading = ref(false)
const placeDialogOpen = ref(false)
const addingPlace = ref(false)
const placeError = ref('')
const cityNames = { BUSAN: '부산', TOKYO: '도쿄', FUKUOKA: '후쿠오카', OSAKA: '오사카', BANGKOK: '방콕', PARIS: '파리', ETC: '기타 지역' }
const cityOptions = computed(() => [...new Set([...cities, ...placeRows.value.map(place => place.city)])])
const query = computed({ get: () => typeof route.query.q === 'string' ? route.query.q : '', set: value => filter('q', value) })
const city = computed(() => cityOptions.value.includes(route.query.city) ? route.query.city : '')
const type = computed(() => Object.hasOwn(types, route.query.type ?? '') ? route.query.type : '')
const warning = computed(() => route.query.warning === '1')
const PAGE_SIZE = 12
const visibleCount = ref(PAGE_SIZE)
const sentinel = ref(null)
let observer
const reviewCount = place => place.count ?? 0
const reviewCityCodes = { '부산': 'BUSAN', '도쿄': 'TOKYO', '후쿠오카': 'FUKUOKA', '오사카': 'OSAKA', '방콕': 'BANGKOK', '파리': 'PARIS' }
const dialogCity = computed(() => reviewCityCodes[city.value] ?? '')
const results = computed(() => placeRows.value.filter(place => {
    const text = [place.name, place.city, place.address, types[place.type], place.latestContent].join(' ').toLocaleLowerCase()
    return (!city.value || place.city === city.value)
        && (!type.value || place.type === type.value)
        && (!warning.value || place.warning)
        && query.value.toLocaleLowerCase().trim().split(/\s+/).every(word => text.includes(word.replace(/^#/, '')))
}))
const visibleResults = computed(() => results.value.slice(0, visibleCount.value))
const hasMore = computed(() => visibleCount.value < results.value.length)
function loadMore() {
    if (hasMore.value) visibleCount.value += PAGE_SIZE
}
watch([query, city, type, warning], () => { visibleCount.value = PAGE_SIZE })
function filter(key, value) { router.replace({ query: { ...route.query, [key]: value || undefined } }) }
function reset() { router.replace({ query: {} }) }
function openPlaceDialog() {
    if (!account.profile && !account.accessToken) {
        router.push({ name: 'login' })
        return
    }
    placeError.value = ''
    placeDialogOpen.value = true
}
async function addReviewPlace(place) {
    if (addingPlace.value) return
    addingPlace.value = true
    placeError.value = ''
    try {
        const detail = await resolvePlace(place)
        await router.push({
            path: `/places/${encodeURIComponent(detail.placeId)}`,
            query: route.query,
            state: { placePreview: detail },
        })
    } catch (failure) {
        placeError.value = failure.message
    } finally {
        addingPlace.value = false
    }
}
async function load() {
    loading.value = true
    unavailable.value = false
    try {
        const rows = await reviewsApi.places()
        placeRows.value = rows.filter(row => !row.name?.includes('샘플 수령지')).map(row => ({
            id: row.placeId,
            spotId: row.spotId,
            name: row.name,
            city: cityNames[row.cityCode] ?? row.cityCode,
            type: row.type,
            address: row.address ?? '주소 정보 없음',
            warning: Boolean(row.warning),
            count: Number(row.count) || 0,
            aiSummary: row.aiSummary,
            example: exampleFor(row.placeId),
            latestContent: row.latestContent ?? '',
        }))
    } catch { unavailable.value = true }
    finally { loading.value = false }
}
let refreshTimer
onMounted(() => {
    void load()
    refreshTimer = setInterval(() => {
        if (!document.hidden && !loading.value && !placeDialogOpen.value) void load()
    }, 65000)
    if (typeof IntersectionObserver !== 'undefined') {
        observer = new IntersectionObserver(entries => {
            if (entries.some(entry => entry.isIntersecting)) loadMore()
        }, { rootMargin: '200px 0px' })
        if (sentinel.value) observer.observe(sentinel.value)
    }
})
watch(sentinel, (el, prev) => {
    if (prev) observer?.unobserve(prev)
    if (el) observer?.observe(el)
})
onUnmounted(() => {
    clearInterval(refreshTimer)
    observer?.disconnect()
})
</script>

<template>
    <main class="reviews-page">
        <div class="reviews-heading">
            <div><h1>장소 찾기 · 현장 후기</h1><p>가려는 병원, 숙소 냉장고, 공항 검색대를 검색하고 AI 평가와 실제 여행자 후기를 확인해 보세요.</p></div>
            <div class="reviews-heading-actions">
                <button type="button" class="reviews-primary" :disabled="addingPlace" @click="openPlaceDialog">{{ addingPlace ? '장소를 준비하는 중…' : '새 장소 후기 쓰기' }}</button>
                <RouterLink to="/explore" class="reviews-secondary">내 여행 안전 체크하기</RouterLink>
            </div>
        </div>
        <p v-if="placeError" class="reviews-notice" role="alert">{{ placeError }}</p>
        <section class="reviews-filters" aria-label="장소 검색 및 필터">
            <div class="reviews-search-row">
                <label class="reviews-search"><ReviewIcon name="search" /><input v-model="query" type="search" aria-label="장소 검색" placeholder="병원 이름, 호텔명, 공항, 도시 또는 #보냉백 같은 키워드로 검색해 보세요"></label>
                <span class="reviews-count" role="status">검색 결과 <strong>{{ results.length }}곳</strong></span>
            </div>
            <div class="reviews-filter-row">
                <div class="reviews-cities" role="group" aria-label="도시">
                    <button :aria-pressed="!city" :class="{ selected: !city }" @click="filter('city', '')">전체 도시</button>
                    <button v-for="item in cityOptions" :key="item" :aria-pressed="city === item" :class="{ selected: city === item }" @click="filter('city', item)">{{ item }}</button>
                </div>
                <div class="reviews-types" role="group" aria-label="장소 유형">
                    <button :aria-pressed="!type" :class="{ selected: !type }" @click="filter('type', '')">전체 장소</button>
                    <button v-for="(label, key) in types" :key="key" :aria-pressed="type === key" :class="{ selected: type === key }" @click="filter('type', key)"><ReviewIcon :name="key" />{{ label }}</button>
                    <button :aria-pressed="warning" :class="{ 'warning-selected': warning }" @click="filter('warning', warning ? '' : '1')"><ReviewIcon name="warning" />주의 제보 있음</button>
                </div>
            </div>
        </section>
        <div v-if="unavailable" class="reviews-notice" role="status">장소와 후기를 불러오지 못했어요. <button @click="load">다시 시도</button></div>
        <p v-if="loading && !placeRows.length" class="reviews-loading" role="status">최신 후기를 확인하고 있어요…</p>
        <section v-if="results.length" class="reviews-grid" aria-label="장소 검색 결과">
            <RouterLink v-for="place in visibleResults" :key="place.id" :to="{ path: `/places/${place.id}`, query: route.query }" class="review-place-card">
                <div class="review-place-image">
                    <img :src="`/images/reviews/${place.type}.jpg`" :alt="`${place.name} 장소 사진`" loading="lazy">
                    <div class="review-place-badges"><span>{{ place.city }} · {{ types[place.type] }}</span><span v-if="place.warning" class="review-warning"><ReviewIcon name="warning" />주의 확인</span></div>
                </div>
                <div class="review-place-body">
                    <h2>{{ place.name }}</h2><p class="review-address"><ReviewIcon />{{ place.address }}</p>
                    <div v-if="place.aiSummary" class="review-assessment"><strong><ReviewIcon name="spark" />AI 후기 요약 · 최근 최대 5건</strong><p>{{ place.aiSummary }}</p></div>
                    <div v-else-if="place.count > 0 && place.count < 3" class="review-assessment"><strong>후기 {{ place.count }}건 · 요약 준비 중</strong><p>후기가 3건 이상 모이면 AI 요약이 자동으로 생성돼요.</p></div>
                    <div v-else-if="!place.count && !place.example" class="review-assessment"><strong>첫 후기를 남겨 주세요</strong><p>방문할 때 확인한 점을 공유해 주세요.</p></div>
                    <blockquote v-if="place.latestContent">“{{ place.latestContent }}”</blockquote>
                    <blockquote v-else-if="place.example">예시 후기 · {{ place.example }}</blockquote>
                    <div class="review-card-footer"><span><ReviewIcon name="chat" />여행자 후기 {{ reviewCount(place) }}건</span><strong>상세 · 후기 보기 <ReviewIcon name="arrow" /></strong></div>
                </div>
            </RouterLink>
        </section>
        <div v-if="hasMore" ref="sentinel" class="reviews-more">
            <button type="button" class="reviews-secondary" @click="loadMore">장소 더 보기 ({{ visibleResults.length }} / {{ results.length }})</button>
        </div>
        <section v-if="!results.length && !loading && !unavailable" class="reviews-empty"><ReviewIcon name="search" /><h2>검색 결과가 없어요</h2><p>다른 검색어나 도시·장소 필터로 다시 찾아보세요.</p><button class="reviews-primary" @click="reset">필터 초기화</button></section>
        <footer class="reviews-disclaimer">장소 안내는 대표 장소를 바탕으로 한 참고 정보이며, 예시 후기는 회원 후기 수와 AI 요약에서 제외합니다. 실제 출발 전 항공사 수하물 규정과 담당 약사·의료진 안내를 꼭 함께 확인하세요.</footer>
    <PlaceAddDialog :open="placeDialogOpen" :city-code="dialogCity" :allow-city-select="true" @close="placeDialogOpen = false" @add="addReviewPlace" />
    </main>
</template>
