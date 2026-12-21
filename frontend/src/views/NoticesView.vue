<script setup>
import '../reviews/reviews.css'
import '../notices/notices.css'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { noticesApi } from '../api/notices.js'
import { useAuthStore } from '../stores/auth.js'
import ReviewIcon from '../reviews/ReviewIcon.vue'

const route = useRoute()
const router = useRouter()
const account = useAuthStore()
const notices = ref([])
const selected = ref(null)
const query = ref('')
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const form = ref(null)
const title = ref('')
const content = ref('')
const confirming = ref(false)
let sequence = 0
let operationSequence = 0
const results = computed(() => {
    const term = query.value.trim().toLocaleLowerCase()
    return notices.value.filter(item => `${item.title} ${item.content}`.toLocaleLowerCase().includes(term))
})
const mine = computed(() => account.profile && selected.value?.authorId != null
    && String(account.profile.id) === String(selected.value.authorId))
async function load() {
    const current = ++sequence
    operationSequence += 1
    saving.value = false
    selected.value = null
    form.value = null
    confirming.value = false
    loading.value = true
    error.value = ''
    try {
        const id = route.query.id
        const result = id ? await noticesApi.find(id) : await noticesApi.list()
        if (current !== sequence) return
        if (id) selected.value = result
        else notices.value = result
    } catch (failure) {
        if (current === sequence) error.value = failure.message
    } finally {
        if (current === sequence) loading.value = false
    }
}
function startForm(edit = false) {
    error.value = ''
    title.value = edit ? selected.value.title : ''
    content.value = edit ? selected.value.content : ''
    form.value = edit ? 'edit' : 'create'
}
async function save() {
    if (saving.value || !title.value.trim() || !content.value.trim()) return
    const { token, isCurrent } = account.currentSession()
    if (!token) { error.value = '로그인 후 공지를 작성해 주세요.'; return }
    const operation = ++operationSequence
    const editing = form.value === 'edit'
    const targetId = editing ? selected.value.id : null
    saving.value = true
    error.value = ''
    try {
        const data = { title: title.value, content: content.value }
        const result = editing
            ? await noticesApi.update(token, targetId, data)
            : await noticesApi.create(token, data)
        if (operation !== operationSequence || !isCurrent()) return
        form.value = null
        if (String(route.query.id) === String(result.id)) selected.value = result
        else await router.push({ path: '/notices', query: { id: result.id } })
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
    if (!token || saving.value || !selected.value) return
    const operation = ++operationSequence
    const targetId = selected.value.id
    saving.value = true
    error.value = ''
    try {
        await noticesApi.remove(token, targetId)
        if (operation !== operationSequence || !isCurrent()) return
        await router.push('/notices')
    } catch (failure) {
        if (operation !== operationSequence || !isCurrent()) return
        if (failure.status === 401) account.clearSession()
        error.value = failure.message
    } finally {
        if (operation === operationSequence) saving.value = false
    }
}
watch(() => route.query.id, load, { immediate: true })
onUnmounted(() => { sequence++; operationSequence++ })
onMounted(() => { account.refresh().catch(() => {}) })
</script>

<template>
    <main class="reviews-page notices-page">
        <div class="reviews-heading">
            <div><h1>공지사항</h1><p>ColdTrip의 새로운 소식과 여행에 필요한 안내를 확인해 보세요.</p></div>
            <button v-if="!selected && !form && account.profile" class="reviews-primary" @click="startForm()">공지 작성하기</button>
            <RouterLink v-else-if="!selected && !form" class="reviews-primary" to="/login">로그인하고 공지 작성하기</RouterLink>
        </div>
        <div v-if="error" class="reviews-notice" role="alert">{{ error }} <button v-if="!form" @click="load">다시 시도</button></div>
        <p v-if="loading" class="reviews-loading" role="status">공지를 불러오고 있어요…</p>
        <template v-else-if="form">
            <button class="notice-back" @click="form = null">← {{ selected ? '공지로 돌아가기' : '목록으로 돌아가기' }}</button>
            <section class="review-detail-section notice-editor">
                <h2>{{ form === 'edit' ? '공지 수정하기' : '공지 작성하기' }}</h2><p>여행자들과 함께 나눌 소식을 작성해 주세요.</p>
                <form @submit.prevent="save">
                    <label for="notice-title">제목</label><input id="notice-title" v-model="title" maxlength="180" required :disabled="saving" placeholder="공지 제목을 입력해 주세요">
                    <label for="notice-content">내용</label><textarea id="notice-content" v-model="content" maxlength="10000" required :disabled="saving" placeholder="공지 내용을 입력해 주세요" />
                    <div class="review-form-footer"><small>{{ content.length }} / 10,000자</small><div class="notice-form-actions"><button type="button" class="notice-secondary" :disabled="saving" @click="form = null">취소</button><button class="reviews-primary" :disabled="saving || !title.trim() || !content.trim()">{{ saving ? '저장 중…' : '저장하기' }}</button></div></div>
                </form>
            </section>
        </template>
        <template v-else-if="selected">
            <RouterLink class="notice-back" to="/notices">← 공지 목록으로</RouterLink>
            <article class="review-detail-section notice-detail">
                <span class="notice-badge">공지</span><h2>{{ selected.title }}</h2>
                <div class="notice-meta"><span>{{ selected.nickname }}</span><time>{{ selected.createdAt?.slice(0, 10) }}</time><span v-if="selected.updatedAt && selected.updatedAt !== selected.createdAt">수정됨</span></div>
                <div class="notice-content">{{ selected.content }}</div>
                <div v-if="mine" class="review-actions">
                    <template v-if="confirming"><span>이 공지를 삭제할까요?</span><button :disabled="saving" @click="confirming = false">취소</button><button :disabled="saving" @click="remove">삭제 확인</button></template>
                    <template v-else><button :disabled="saving" @click="startForm(true)">수정</button><button :disabled="saving" @click="confirming = true">삭제</button></template>
                </div>
            </article>
        </template>
        <template v-else-if="!error">
            <section class="reviews-filters" aria-label="공지 검색"><div class="notice-search-row"><label class="reviews-search"><ReviewIcon name="search" /><input v-model="query" type="search" aria-label="공지 검색" placeholder="제목이나 내용으로 검색해 보세요"></label><span class="reviews-count">전체 <strong>{{ results.length }}건</strong></span></div></section>
            <section v-if="results.length" class="notice-list" aria-label="공지 목록">
                <RouterLink v-for="item in results" :key="item.id" :to="{ path: '/notices', query: { id: item.id } }" class="notice-row">
                    <span class="notice-badge">공지</span><div class="notice-row-body"><h2>{{ item.title }}</h2><p>{{ item.content }}</p><div class="notice-meta"><span>{{ item.nickname }}</span><time>{{ item.createdAt?.slice(0, 10) }}</time></div></div><span class="notice-arrow" aria-hidden="true">→</span>
                </RouterLink>
            </section>
            <section v-else class="reviews-empty"><ReviewIcon name="search" /><h2>{{ query.trim() ? '검색 결과가 없어요' : '아직 등록된 공지가 없어요' }}</h2><p>{{ query.trim() ? '다른 검색어로 다시 찾아보세요.' : '새로운 소식이 등록되면 이곳에서 확인할 수 있어요.' }}</p></section>
        </template>
    </main>
</template>
