<script setup>
import '../reviews/reviews.css'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { assessment as presetAssessment, places as presetPlaces, exampleFor, types } from '../reviews/catalog.js'
import ReviewIcon from '../reviews/ReviewIcon.vue'
import PlaceLocationMap from '../components/PlaceLocationMap.vue'
import { loadPlaceAssessment, placeDetail } from '../api/places.js'
import { reviewsApi } from '../api/reviews.js'
import { useAuthStore } from '../stores/auth.js'

const route = useRoute()
const router = useRouter()
const account = useAuthStore()
const detail = ref(null)
const preview = ref(null)
const reviews = ref([])
const reviewPage = ref(null)
const assessmentResult = ref(null)
const loadingAssessment = ref(false)
const loadingPlace = ref(false)
const loadingReviews = ref(false)
const saving = ref(false)
const placeError = ref('')
const loadError = ref('')
const error = ref('')
const success = ref('')
const content = ref('')
const editing = ref(null)
const deleting = ref(null)
const editContent = ref('')
let assessmentRequest
let placeSequence = 0
let loadSequence = 0
let writeSequence = 0

const cityNames = { BUSAN: '부산', TOKYO: '도쿄', FUKUOKA: '후쿠오카', OSAKA: '오사카', BANGKOK: '방콕', PARIS: '파리', ETC: '기타 지역' }
const displayCity = computed(() => cityNames[place.value?.cityCode] ?? place.value?.cityCode ?? '여행지')
const preset = computed(() => presetPlaces.find(item => item.id === route.params.placeId))
const place = computed(() => detail.value ?? preview.value)
const exploreLink = computed(() => place.value?.cityCode && Object.hasOwn(cityNames, place.value.cityCode)
    ? { path: '/explore', query: { city: place.value.cityCode } }
    : '/explore')
const typeKey = computed(() => {
    const type = place.value?.placeType?.toUpperCase()
    if (type === 'AIRPORT') return 'airport'
    if (type === 'HOTEL' || type === 'STAY') return 'hotel'
    if (type === 'PICKUP' || type === 'MEDICAL') return 'clinic'
    return 'outdoor'
})
const typeLabel = computed(() => types[typeKey.value] ?? '여행 장소')
const fallbackImage = computed(() => `/images/reviews/${typeKey.value}.jpg`)
const heroImage = computed(() => place.value?.photo?.url || place.value?.imageUrl || fallbackImage.value)
const hasLocation = computed(() => Number.isFinite(place.value?.lat) && Number.isFinite(place.value?.lng))
const assessment = computed(() => assessmentResult.value ?? place.value?.assessment)
const currentCount = computed(() => reviewPage.value?.total ?? place.value?.reviewStats?.count)
const pageCount = computed(() => Math.max(1, Math.ceil((currentCount.value ?? 0) / (reviewPage.value?.size ?? 10))))
const mine = review => account.profile && String(account.profile.id) === String(review.memberId)

function presetPreview(item) {
    return {
        placeId: item.id,
        title: item.name,
        cityCode: item.city,
        address: item.address,
        placeType: { airport: 'AIRPORT', clinic: 'MEDICAL', hotel: 'STAY', outdoor: 'ATTRACTION' }[item.type],
        imageUrl: `/images/reviews/${item.type}.jpg`,
        photo: { url: `/images/reviews/${item.type}.jpg`, source: 'PRESET' },
        assessment: {
            level: 'UNKNOWN',
            headline: presetAssessment(item)[0],
            summary: presetAssessment(item)[1],
            evidence: ['프로토타입 장소 프리셋'],
            source: 'RULE',
        },
    }
}

async function loadPlace() {
    const sequence = ++placeSequence
    loadingPlace.value = true
    placeError.value = ''
    try {
        const result = await placeDetail(route.params.placeId)
        if (sequence !== placeSequence) return
        detail.value = result
    } catch (failure) {
        if (sequence !== placeSequence) return
        placeError.value = failure.message
    } finally {
        if (sequence === placeSequence) loadingPlace.value = false
    }
}

async function refreshAssessment(placeId) {
    assessmentRequest?.abort()
    const controller = new AbortController()
    assessmentRequest = controller
    loadingAssessment.value = true
    try {
        const result = await loadPlaceAssessment(placeId, controller.signal)
        if (assessmentRequest === controller) assessmentResult.value = result
    } catch {
        if (assessmentRequest === controller) assessmentResult.value = null
    } finally {
        if (assessmentRequest === controller) loadingAssessment.value = false
    }
}

async function loadReviews(page = reviewPage.value?.page ?? 1) {
    const placeId = route.params.placeId
    if (!placeId) return
    const sequence = ++loadSequence
    loadingReviews.value = true
    loadError.value = ''
    try {
        const result = await reviewsApi.page(placeId, page)
        if (sequence !== loadSequence) return
        reviewPage.value = result
        reviews.value = result.items
    } catch (failure) {
        if (sequence === loadSequence) loadError.value = failure.message
    } finally {
        if (sequence === loadSequence) loadingReviews.value = false
    }
}

async function write(action, message = '후기가 저장되었습니다.', page = reviewPage.value?.page ?? 1) {
    if (saving.value) return
    const placeId = place.value?.placeId
    const { token, isCurrent } = account.currentSession()
    if (!token) { error.value = '로그인 후 후기를 남겨 주세요.'; return }
    const operation = ++writeSequence
    saving.value = true
    error.value = ''
    success.value = ''
    try {
        const result = await action(token)
        if (operation !== writeSequence || !isCurrent() || place.value?.placeId !== placeId) return
        result()
        success.value = message
        void loadReviews(page)
        if (place.value.spotId != null) void refreshAssessment(placeId)
    } catch (failure) {
        if (operation !== writeSequence || !isCurrent() || place.value?.placeId !== placeId) return
        if (failure.status === 401) account.clearSession()
        error.value = failure.message
    } finally {
        if (operation === writeSequence) saving.value = false
    }
}

function create() {
    if (!content.value.trim() || !place.value) return
    write(async token => {
        await reviewsApi.create(token, { placeId: place.value.placeId, content: content.value })
        return () => { content.value = '' }
    }, '후기가 저장되었습니다.', 1)
}

function update(review) {
    if (!editContent.value.trim()) return
    write(async token => {
        await reviewsApi.update(token, review.id, { content: editContent.value })
        return () => { editing.value = null }
    })
}

function remove(review) {
    write(async token => {
        await reviewsApi.remove(token, review.id)
        return () => { deleting.value = null }
    }, '후기가 삭제되었습니다.')
}

watch(() => route.params.placeId, (placeId) => {
    placeSequence++
    loadSequence++
    writeSequence++
    assessmentRequest?.abort()
    assessmentRequest = undefined
    assessmentResult.value = null
    loadingAssessment.value = false
    loadingReviews.value = false
    saving.value = false
    detail.value = null
    const savedPlace = router.options.history.state.placePreview
    preview.value = savedPlace?.placeId === placeId
        ? savedPlace
        : preset.value && presetPreview(preset.value)
    reviews.value = []
    reviewPage.value = null
    content.value = ''
    editing.value = null
    deleting.value = null
    error.value = ''
    success.value = ''
    placeError.value = ''
    loadError.value = ''
    if (!placeId) return
    void loadPlace()
    void loadReviews(1)
    void refreshAssessment(placeId)
    window.scrollTo({ top: 0 })
}, { immediate: true })
onMounted(() => {
    window.scrollTo({ top: 0 })
    account.refresh().catch(failure => { error.value = failure.message })
})
onUnmounted(() => { placeSequence++; loadSequence++; writeSequence++; assessmentRequest?.abort(); assessmentRequest = undefined })
</script>

<template>
    <main class="reviews-page">
        <div class="review-detail-top">
            <RouterLink :to="{ path: '/reviews', query: route.query }">← 장소 찾기 목록으로</RouterLink>
            <div class="review-detail-actions">
                <RouterLink :to="exploreLink" class="reviews-primary">이 장소로 여행 안전 체크하기 →</RouterLink>
            </div>
        </div>
        <section v-if="placeError && !place" class="reviews-empty" role="alert">
            <h1>장소를 불러올 수 없어요</h1>
            <p>{{ placeError }}</p>
            <RouterLink to="/reviews" class="reviews-primary">장소 목록으로</RouterLink>
        </section>
        <template v-else>
            <section v-if="place" class="review-detail-hero">
                <img :src="heroImage" :alt="`${place.title} 장소 사진`" @error="$event.target.src = fallbackImage">
                <div>
                    <span class="review-detail-type">{{ displayCity }} · {{ typeLabel }}</span>
                    <h1>{{ place.title }}</h1>
                    <p><ReviewIcon/> {{ place.address || '주소 정보 없음' }}</p>
                </div>
            </section>
            <p v-else-if="loadingPlace" class="reviews-loading" role="status">장소 이름과 주소를 불러오고 있어요…</p>
            <p v-if="placeError" class="reviews-notice" role="status">최신 장소 정보를 불러오지 못했어요.</p>
            <section v-if="hasLocation || loadingPlace" class="review-detail-section">
                <h2>위치</h2>
                <PlaceLocationMap v-if="hasLocation" :lat="place.lat" :lng="place.lng" :title="place.title" :address="place.address || ''"/>
                <p v-else role="status">위치를 불러오고 있어요…</p>
            </section>
            <section class="review-detail-section">
                <h2><ReviewIcon name="spark"/> ColdTrip AI 장소 종합 평가</h2>
                <template v-if="assessment">
                    <div class="review-assessment">
                        <strong>{{ assessment?.headline }}</strong>
                        <p>{{ assessment?.summary }}</p>
                    </div>
                    <p v-if="assessment?.source === 'AI'" class="example-label">AI 장소 종합 평가</p>
                    <p v-else class="example-label">기본 안내 평가</p>
                    <ul v-if="assessment?.evidence?.length" class="review-evidence">
                        <li v-for="item in assessment.evidence" :key="item">{{ item }}</li>
                    </ul>
                </template>
                <p v-if="loadingAssessment" role="status">AI가 장소 평가를 작성하고 있어요…</p>
                <p v-else-if="!assessment">장소 평가를 불러오지 못했어요.</p>
                <p>실제 이용 조건은 방문 전 해당 시설에 확인해 주세요.</p>
            </section>
            <section class="review-detail-section" :aria-busy="loadingReviews">
                <h2>여행자 실제 후기<span v-if="currentCount != null"> ({{ currentCount }}건)</span></h2>
                <div v-if="reviewPage?.aiSummary" class="review-assessment">
                    <strong><ReviewIcon name="spark"/> AI 후기 요약 · 실제 후기 반영</strong>
                    <p>{{ reviewPage.aiSummary }}</p>
                </div>
                <p v-else-if="currentCount >= 3 && !loadingReviews" class="example-label">실제 후기 {{ currentCount }}건이 모였어요. 잠시 후 AI 후기 요약이 자동으로 생성돼요.</p>
                <p v-else-if="currentCount > 0 && !loadingReviews" class="example-label">후기가 3건 이상 모이면 AI 후기 요약이 자동으로 생성돼요. (현재 {{ currentCount }}건)</p>
                <blockquote v-else-if="currentCount === 0 && exampleFor(route.params.placeId)" class="review-entry">
                    <strong>예시 후기 · 회원 작성 글이 아니에요</strong>
                    <p>{{ exampleFor(route.params.placeId) }}</p>
                </blockquote>
                <div v-if="loadError" class="reviews-notice" role="alert">{{ loadError }} <button :disabled="loadingReviews" @click="loadReviews()">다시 시도</button></div>
                <p v-if="loadingReviews" role="status">후기를 불러오고 있어요…</p>
                <article v-for="review in reviews" :key="review.id" class="review-entry">
                    <header>
                        <strong>{{ review.nickname }}</strong>
                        <span v-if="review.warning" class="review-warning">주의 제보</span>
                        <time>{{ review.createdAt?.slice(0, 10) }}</time>
                    </header>
                    <form v-if="editing === review.id && mine(review)" @submit.prevent="update(review)">
                        <label :for="`edit-review-${review.id}`">후기 수정</label>
                        <textarea :id="`edit-review-${review.id}`" v-model="editContent" required maxlength="2000" :disabled="saving"/>
                        <div class="review-actions">
                            <button type="button" :disabled="saving" @click="editing = null">취소</button>
                            <button :disabled="saving || !editContent.trim()">수정 저장</button>
                        </div>
                    </form>
                    <p v-else>{{ review.content }}</p>
                    <div v-if="review.tags?.length" class="review-tags" aria-label="자동 분류 태그">
                        <span v-for="tag in review.tags" :key="tag">#{{ tag }}</span>
                    </div>
                    <div v-if="mine(review) && editing !== review.id" class="review-actions">
                        <template v-if="deleting === review.id">
                            <span>이 후기를 삭제할까요?</span>
                            <button :disabled="saving" @click="deleting = null">취소</button>
                            <button :disabled="saving" @click="remove(review)">삭제 확인</button>
                        </template>
                        <template v-else>
                            <button :disabled="saving" @click="editing = review.id; editContent = review.content">수정</button>
                            <button :disabled="saving" @click="deleting = review.id">삭제</button>
                        </template>
                    </div>
                </article>
                <nav v-if="reviewPage && pageCount > 1" class="review-actions" aria-label="후기 페이지">
                    <button type="button" :disabled="loadingReviews || saving || editing !== null || deleting !== null || reviewPage.page === 1" @click="loadReviews(reviewPage.page - 1)">이전</button>
                    <span>{{ reviewPage.page }} / {{ pageCount }}</span>
                    <button type="button" :disabled="loadingReviews || saving || editing !== null || deleting !== null || reviewPage.page === pageCount" @click="loadReviews(reviewPage.page + 1)">다음</button>
                </nav>
                <p v-if="currentCount === 0 && !loadingReviews && !loadError">아직 등록된 후기가 없어요. 첫 번째 경험을 나눠 주세요.</p>
            </section>
            <section v-if="place" class="review-detail-section">
                <h2>이 장소 후기 작성하기</h2>
                <p>직접 경험한 내용을 다른 여행자에게 들려주세요.</p>
                <p v-if="error" class="review-error" role="alert">{{ error }}</p>
                <p v-if="success" class="review-success" role="status">{{ success }}</p>
                <form v-if="account.profile" @submit.prevent="create">
                    <p class="example-label">작성한 후기는 공개되며 외부 AI가 분류·요약해요. 개인정보는 제외해 주세요.</p>
                    <label for="place-review-comment">경험한 내용 한 줄 적기 ({{ account.profile.name }}님)</label>
                    <textarea id="place-review-comment" v-model="content" placeholder="냉장 보관, 보안검색 등 직접 경험한 내용을 남겨 주세요." required maxlength="2000" :disabled="saving"/>
                    <div class="review-form-footer">
                        <small>{{ content.length }} / 2,000자</small>
                        <button class="reviews-primary" :disabled="saving || !content.trim()">{{ saving ? '저장 중…' : '후기 등록' }}</button>
                    </div>
                </form>
                <RouterLink v-else to="/login" class="reviews-primary">로그인하고 후기 작성하기</RouterLink>
            </section>
        </template>
    </main>
</template>
