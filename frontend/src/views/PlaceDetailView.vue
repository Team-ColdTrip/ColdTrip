<script setup>
import '../reviews/reviews.css'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { assessment, places, types } from '../reviews/catalog.js'
import ReviewIcon from '../reviews/ReviewIcon.vue'
import { reviewsApi } from '../api/reviews.js'
import { useAuthStore } from '../stores/auth.js'

const route = useRoute()
const account = useAuthStore()
const place = computed(() => places.find(item => item.id === route.params.placeId))
const reviews = ref([])
const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const error = ref('')
const success = ref('')
const content = ref('')
const editing = ref(null)
const deleting = ref(null)
const editContent = ref('')
let loadSequence = 0
let writeSequence = 0
const currentCount = computed(() => reviews.value.length)
const mine = (review) => account.profile && String(account.profile.id) === String(review.memberId)
async function load() {
    if (!place.value) return
    const sequence = ++loadSequence
    const placeId = place.value.id
    loading.value = true
    loadError.value = ''
    try {
        const result = await reviewsApi.list(placeId)
        if (sequence === loadSequence) reviews.value = result
    } catch (failure) {
        if (sequence === loadSequence) loadError.value = failure.message
    } finally {
        if (sequence === loadSequence) loading.value = false
    }
}
async function write(action, message = '후기가 저장되었습니다.') {
    if (saving.value) return
    const placeId = place.value.id
    const { token, isCurrent } = account.currentSession()
    if (!token) { error.value = '로그인 후 후기를 남겨 주세요.'; return }
    const operation = ++writeSequence
    saving.value = true
    error.value = ''
    success.value = ''
    try {
        const result = await action(token)
        if (operation !== writeSequence || !isCurrent() || place.value?.id !== placeId) return
        result()
        success.value = message
    } catch (failure) {
        if (operation !== writeSequence || !isCurrent() || place.value?.id !== placeId) return
        if (failure.status === 401) account.clearSession()
        error.value = failure.message
    } finally {
        if (operation === writeSequence) saving.value = false
    }
}
function create() {
    if (!content.value.trim()) return
    write(async token => {
        const review = await reviewsApi.create(token, { placeId: place.value.id, content: content.value })
        return () => { reviews.value.unshift(review); content.value = '' }
    })
}
function update(review) {
    if (!editContent.value.trim()) return
    write(async token => {
        const result = await reviewsApi.update(token, review.id, { content: editContent.value })
        return () => { reviews.value = reviews.value.map(item => item.id === review.id ? result : item); editing.value = null }
    })
}
function remove(review) {
    write(async token => {
        await reviewsApi.remove(token, review.id)
        return () => { reviews.value = reviews.value.filter(item => item.id !== review.id); deleting.value = null }
    }, '후기가 삭제되었습니다.')
}
watch(() => place.value?.id, () => {
    loadSequence++
    writeSequence++
    saving.value = false
    reviews.value = []
    content.value = ''
    editing.value = null
    deleting.value = null
    error.value = ''
    success.value = ''
    loadError.value = ''
    load()
}, { immediate: true })
onMounted(() => { account.refresh().catch(failure => { error.value = failure.message }) })
onUnmounted(() => { loadSequence++; writeSequence++ })
</script>

<template>
    <main class="reviews-page">
        <div class="review-detail-top"><RouterLink :to="{ path: '/reviews', query: route.query }">← 장소 찾기 목록으로</RouterLink><RouterLink to="/explore" class="reviews-primary">내 여행 안전 체크하기</RouterLink></div>
        <template v-if="place">
            <section class="review-detail-hero">
                <img :src="`/images/reviews/${place.type}.jpg`" :alt="place.name">
                <div><span class="review-detail-type">{{ place.city }} · {{ types[place.type] }}</span><h1>{{ place.name }}</h1><p><ReviewIcon /> {{ place.address }}</p><p>{{ assessment(place)[1] }}</p></div>
            </section>
            <section class="review-detail-section"><h2><ReviewIcon name="spark" /> ColdTrip AI 장소 종합 평가</h2><div class="review-assessment"><strong>{{ assessment(place)[0] }}</strong><p>{{ assessment(place)[1] }}</p></div><p>프로토타입의 예시 요약입니다. 실제 이용 조건은 방문 전 해당 시설에 확인해 주세요.</p></section>
            <section class="review-detail-section" :aria-busy="loading">
                <h2>여행자 실제 후기 ({{ currentCount }}건)</h2>
                <div v-if="loadError" class="reviews-notice" role="alert">{{ loadError }} <button :disabled="loading" @click="load">다시 시도</button></div>
                <p v-if="loading" role="status">후기를 불러오고 있어요…</p>
                <article v-for="review in reviews" :key="review.id" class="review-entry">
                    <header><strong>{{ review.nickname }}</strong><time>{{ review.createdAt?.slice(0, 10) }}</time></header>
                    <form v-if="editing === review.id && mine(review)" @submit.prevent="update(review)"><label :for="`edit-review-${review.id}`">후기 수정</label><textarea :id="`edit-review-${review.id}`" v-model="editContent" required maxlength="2000" :disabled="saving" /><div class="review-actions"><button type="button" :disabled="saving" @click="editing = null">취소</button><button :disabled="saving || !editContent.trim()">수정 저장</button></div></form>
                    <p v-else>{{ review.content }}</p>
                    <div v-if="mine(review) && editing !== review.id" class="review-actions">
                        <template v-if="deleting === review.id"><span>이 후기를 삭제할까요?</span><button :disabled="saving" @click="deleting = null">취소</button><button :disabled="saving" @click="remove(review)">삭제 확인</button></template>
                        <template v-else><button :disabled="saving" @click="editing = review.id; editContent = review.content">수정</button><button :disabled="saving" @click="deleting = review.id">삭제</button></template>
                    </div>
                </article>
                <article v-if="place.exampleReview" class="review-entry"><header><strong>여행자</strong><span class="example-label">시연용 예시 후기</span><time>2026-12-03</time></header><p>{{ place.exampleReview }}</p></article>
                <p v-if="!currentCount && !loading && !loadError">아직 등록된 후기가 없어요. 첫 번째 경험을 나눠 주세요.</p>
            </section>
            <section class="review-detail-section">
                <h2>이 장소 후기 작성하기</h2><p>직접 경험한 내용을 다른 여행자에게 들려주세요.</p>
                <p v-if="error" class="review-error" role="alert">{{ error }}</p><p v-if="success" class="review-success" role="status">{{ success }}</p>
                <form v-if="account.profile" @submit.prevent="create"><label for="place-review-comment">경험한 내용 한 줄 적기 ({{ account.profile.name }}님)</label><textarea id="place-review-comment" v-model="content" placeholder="냉장 보관, 보안검색 등 직접 경험한 내용을 남겨 주세요." required maxlength="2000" :disabled="saving" /><div class="review-form-footer"><small>{{ content.length }} / 2,000자</small><button class="reviews-primary" :disabled="saving || !content.trim()">{{ saving ? '저장 중…' : '후기 등록' }}</button></div></form>
                <RouterLink v-else to="/login" class="reviews-primary">로그인하고 후기 작성하기</RouterLink>
            </section>
        </template>
        <section v-else class="reviews-empty"><h1>장소를 찾을 수 없어요</h1><p>목록에서 장소를 다시 선택해 주세요.</p><RouterLink to="/reviews" class="reviews-primary">장소 목록으로</RouterLink></section>
    </main>
</template>
