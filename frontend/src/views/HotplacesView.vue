<script setup>
import '../reviews/reviews.css'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { hotplacesApi } from '../api/hotplaces.js'
import { useAuthStore } from '../stores/auth.js'
import HotplaceMapPicker from '../components/HotplaceMapPicker.vue'
import ReviewIcon from '../reviews/ReviewIcon.vue'
import { cities } from '../explore/travelCities.js'
import {
    emptyHotplaceFields,
    fieldsFromHotplaceQuery,
    hotplaceCategories,
    hotplaceQueryWithoutPrefill,
} from '../reviews/hotplaceEntry.js'

const route = useRoute()
const router = useRouter()
const account = useAuthStore()
const places = ref([])
const selected = ref(null)
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const success = ref('')
const form = ref(null)
const confirming = ref(false)
let sequence = 0
let operationSequence = 0

const city = computed(() => route.query.city || '')
const category = computed(() => route.query.category || '')
const query = computed({ get: () => route.query.q || '', set: value => filter('q', value) })
const categories = hotplaceCategories
const fields = ref(emptyHotplaceFields())
const signedIn = computed(() => Boolean(account.accessToken || account.profile))
const mine = computed(() => account.profile && selected.value && String(account.profile.id) === String(selected.value.memberId))
const results = computed(() => {
    const word = query.value.trim().toLocaleLowerCase()
    return places.value.filter(item => (!city.value || item.cityCode === city.value)
        && (!category.value || item.category === category.value)
        && (!word || `${item.title} ${item.description ?? ''}`.toLocaleLowerCase().includes(word)))
})

function filter(key, value) { router.replace({ query: { ...route.query, [key]: value || undefined } }) }

async function load() {
    const current = ++sequence
    loading.value = true
    error.value = ''
    try {
        const id = route.query.id
        const result = id ? await hotplacesApi.find(id) : await hotplacesApi.list()
        if (current !== sequence) return
        if (id) selected.value = result
        else places.value = result
    } catch (failure) {
        if (current === sequence) error.value = failure.message
    } finally {
        if (current === sequence) loading.value = false
    }
}

function startForm(edit = false) {
    error.value = ''
    success.value = ''
    fields.value = edit ? {
        cityCode: selected.value.cityCode, title: selected.value.title, description: selected.value.description ?? '',
        category: selected.value.category, lat: selected.value.lat, lng: selected.value.lng,
        imageUrl: selected.value.imageUrl ?? '',
    } : emptyHotplaceFields()
    form.value = edit ? 'edit' : 'create'
}

/** 장소 상세 등에서 넘어온 프리필 쿼리로 같은 등록 폼을 연다. */
function openPrefill() {
    error.value = ''
    success.value = ''
    fields.value = fieldsFromHotplaceQuery(route.query)
    form.value = 'create'
}

function closeForm() {
    form.value = null
    if (route.query.new) {
        router.replace({ path: '/hotplaces', query: hotplaceQueryWithoutPrefill(route.query) })
    }
}

/** 로그인 상태면 바로 등록 폼, 아니면 로그인 후 같은 폼으로 돌아오도록 `new=1`을 남긴다. */
function startCreate() {
    if (!signedIn.value) {
        router.push({ path: '/hotplaces', query: { ...route.query, new: '1' } })
        return
    }
    startForm()
}

async function save() {
    if (saving.value || !fields.value.title.trim()) return
    const { token, isCurrent } = account.currentSession()
    if (!token) { error.value = '로그인 후 핫플레이스를 등록해 주세요.'; return }
    const operation = ++operationSequence
    saving.value = true
    error.value = ''
    success.value = ''
    try {
        const body = { ...fields.value, imageUrl: fields.value.imageUrl.trim() || null }
        const result = form.value === 'edit'
            ? await hotplacesApi.update(token, selected.value.id, body)
            : await hotplacesApi.create(token, body)
        if (operation !== operationSequence || !isCurrent()) return
        form.value = null
        await router.push({ path: '/hotplaces', query: { id: result.id } })
    } catch (failure) {
        if (operation !== operationSequence || !isCurrent()) return
        if (failure.status === 401) account.clearSession()
        error.value = failure.message
    } finally {
        if (operation === operationSequence) saving.value = false
    }
}

async function remove() {
    const { token, isCurrent } = account.currentSession()
    if (!token || !selected.value) return
    const operation = ++operationSequence
    saving.value = true
    error.value = ''
    try {
        await hotplacesApi.remove(token, selected.value.id)
        if (operation !== operationSequence || !isCurrent()) return
        await router.push('/hotplaces')
    } catch (failure) {
        if (operation !== operationSequence || !isCurrent()) return
        error.value = failure.message
    } finally {
        if (operation === operationSequence) saving.value = false
    }
}

watch(() => [route.query.id, route.query.city, route.query.category, route.query.new], async () => {
    if (route.query.new && !route.query.id) {
        if (!signedIn.value) {
            await router.replace({ name: 'login' })
            return
        }
        openPrefill()
        return
    }
    await load()
}, { immediate: true })
onMounted(() => { account.refresh().catch(() => {}) })
onUnmounted(() => { sequence++; operationSequence++ })
</script>

<template>
    <main class="reviews-page">
        <div class="reviews-heading">
            <div><h1>핫플레이스</h1><p>여행자들이 직접 찾은 약국·숙소·공항 주변 보냉 장소를 공유해 보세요.</p></div>
            <button v-if="!selected && !form" class="reviews-primary" @click="startCreate">핫플레이스 등록</button>
        </div>
        <div v-if="error" class="reviews-notice" role="alert">{{ error }} <button v-if="!form" @click="load">다시 시도</button></div>
        <p v-if="success" class="review-success" role="status">{{ success }}</p>
        <p v-if="loading" class="reviews-loading" role="status">핫플레이스를 불러오고 있어요…</p>
        <template v-else-if="form">
            <button class="notice-back" @click="closeForm">← {{ selected ? '상세로 돌아가기' : '목록으로 돌아가기' }}</button>
            <section class="review-detail-section">
                <h2>{{ form === 'edit' ? '핫플레이스 수정' : '핫플레이스 등록' }}</h2>
                <form class="hotplace-form" @submit.prevent="save">
                    <label for="hotplace-city">도시</label>
                    <select id="hotplace-city" v-model="fields.cityCode">
                        <option v-for="item in cities.filter(item => item.value)" :key="item.value" :value="item.value">{{ item.label }}</option>
                    </select>
                    <label for="hotplace-category">유형</label>
                    <select id="hotplace-category" v-model="fields.category">
                        <option v-for="(label, key) in categories" :key="key" :value="key">{{ label }}</option>
                    </select>
                    <label for="hotplace-title">장소 이름</label>
                    <input id="hotplace-title" v-model="fields.title" maxlength="180" required placeholder="예: 해운대 24시 약국">
                    <label for="hotplace-description">설명</label>
                    <textarea id="hotplace-description" v-model="fields.description" maxlength="2000" placeholder="보관 가능 여부, 운영 시간, 찾아가는 팁을 적어 주세요." />
                    <label>지도에서 위치 선택</label>
                    <HotplaceMapPicker v-model:lat="fields.lat" v-model:lng="fields.lng" />
                    <div class="hotplace-coordinates">
                        <label for="hotplace-lat">위도<input id="hotplace-lat" v-model.number="fields.lat" type="number" step="0.000001" required></label>
                        <label for="hotplace-lng">경도<input id="hotplace-lng" v-model.number="fields.lng" type="number" step="0.000001" required></label>
                    </div>
                    <label for="hotplace-image">이미지 URL (선택)</label>
                    <input id="hotplace-image" v-model="fields.imageUrl" maxlength="2048" placeholder="https://...">
                    <div class="review-form-footer">
                        <button type="button" class="notice-secondary" :disabled="saving" @click="closeForm">취소</button>
                        <button class="reviews-primary" :disabled="saving || !fields.title.trim()">{{ saving ? '저장 중…' : '저장하기' }}</button>
                    </div>
                </form>
            </section>
        </template>
        <template v-else-if="selected">
            <RouterLink class="notice-back" to="/hotplaces">← 핫플레이스 목록으로</RouterLink>
            <article class="review-detail-section">
                <span class="review-detail-type">{{ selected.cityCode }} · {{ categories[selected.category] ?? selected.category }}</span>
                <h2>{{ selected.title }}</h2>
                <p>{{ selected.description || '설명이 없어요.' }}</p>
                <p class="review-address"><ReviewIcon/> {{ selected.lat }}, {{ selected.lng }}</p>
                <img v-if="selected.imageUrl" :src="selected.imageUrl" :alt="selected.title" class="hotplace-detail-image">
                <p v-if="selected.nickname">등록자 · {{ selected.nickname }}</p>
                <div v-if="mine" class="review-actions">
                    <template v-if="confirming"><span>삭제할까요?</span><button :disabled="saving" @click="confirming = false">취소</button><button :disabled="saving" @click="remove">삭제 확인</button></template>
                    <template v-else><button :disabled="saving" @click="startForm(true)">수정</button><button :disabled="saving" @click="confirming = true">삭제</button></template>
                </div>
            </article>
        </template>
        <template v-else>
            <section class="reviews-filters" aria-label="핫플레이스 필터">
                <div class="reviews-search-row"><label class="reviews-search"><ReviewIcon name="search"/><input v-model="query" type="search" placeholder="장소 이름이나 설명으로 검색해 보세요"></label><span class="reviews-count">전체 <strong>{{ results.length }}곳</strong></span></div>
                <div class="reviews-filter-row">
                    <div class="reviews-cities" role="group" aria-label="도시">
                        <button :class="{ selected: !city }" @click="filter('city', '')">전체 도시</button>
                        <button v-for="item in cities.filter(item => item.value)" :key="item.value" :class="{ selected: city === item.value }" @click="filter('city', item.value)">{{ item.label }}</button>
                    </div>
                    <div class="reviews-types" role="group" aria-label="유형">
                        <button :class="{ selected: !category }" @click="filter('category', '')">전체 유형</button>
                        <button v-for="(label, key) in categories" :key="key" :class="{ selected: category === key }" @click="filter('category', key)">{{ label }}</button>
                    </div>
                </div>
            </section>
            <section v-if="results.length" class="reviews-grid">
                <RouterLink v-for="item in results" :key="item.id" :to="{ path: '/hotplaces', query: { ...route.query, id: item.id } }" class="review-place-card">
                    <div class="review-place-body">
                        <span class="review-detail-type">{{ item.cityCode }} · {{ categories[item.category] ?? item.category }}</span>
                        <h2>{{ item.title }}</h2>
                        <p>{{ item.description || '설명이 없어요.' }}</p>
                        <div class="review-card-footer"><span>{{ item.nickname }}</span><strong>상세 보기 →</strong></div>
                    </div>
                </RouterLink>
            </section>
            <section v-else class="reviews-empty"><ReviewIcon name="search"/><h2>등록된 핫플레이스가 없어요</h2><p>첫 번째 장소를 공유해 보세요.</p></section>
        </template>
    </main>
</template>
