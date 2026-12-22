<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { searchPlaces } from '../api/places.js'

const props = defineProps({
    open: { type: Boolean, default: false },
    cityCode: { type: String, required: true },
})
const emit = defineEmits(['close', 'add'])
const query = ref('')
const results = ref([])
const loading = ref(false)
const error = ref('')
const input = ref(null)
let controller

function close() {
    controller?.abort()
    emit('close')
}

async function search() {
    if (!query.value.trim() || loading.value) return
    controller?.abort()
    controller = new AbortController()
    loading.value = true
    error.value = ''
    results.value = []
    try {
        const result = await searchPlaces(query.value, controller.signal, items => {
            results.value = [...results.value, ...items]
        })
        if (result.incomplete) error.value = '일부 장소를 찾지 못했어요. 도착한 결과에서 선택하거나 다시 검색해 주세요.'
    } catch (failure) {
        if (failure?.code !== 'ERR_CANCELED') error.value = '장소를 찾지 못했어요. 검색어를 바꿔 다시 시도해 주세요.'
    } finally {
        loading.value = false
    }
}

watch(() => props.open, async open => {
    if (!open) return
    query.value = ''
    results.value = []
    error.value = ''
    await nextTick()
    input.value?.focus()
})
onBeforeUnmount(() => controller?.abort())
</script>

<template>
    <Teleport to="body">
        <div v-if="open" class="place-dialog-backdrop" @keydown.esc="close" @click.self="close">
            <section class="place-dialog" role="dialog" aria-modal="true" aria-labelledby="place-dialog-title">
                <header class="place-dialog-head">
                    <h3 id="place-dialog-title">{{ cityCode }} 여행 장소 추가</h3>
                    <button type="button" aria-label="장소 추가 닫기" @click="close">닫기</button>
                </header>
                <form class="place-dialog-search" @submit.prevent="search">
                    <input ref="input" v-model="query" type="search" aria-label="추가할 장소 검색" placeholder="장소 이름이나 주소를 입력하세요">
                    <button type="submit" :disabled="loading || !query.trim()">{{ loading ? '검색 중…' : '검색' }}</button>
                </form>
                <p v-if="error" role="alert">{{ error }}</p>
                <p v-if="!loading && !results.length && !error" role="status">검색 결과에서 필요한 장소를 추가해 주세요.</p>
                <ul v-if="results.length">
                    <li v-for="place in results" :key="place.source + ':' + (place.externalId ?? place.title)">
                        <div><strong>{{ place.title }}</strong><small>{{ place.address }}</small></div>
                        <button type="button" @click="emit('add', place); close()">추가</button>
                    </li>
                </ul>
            </section>
        </div>
    </Teleport>
</template>

<style scoped>
.place-dialog-backdrop { position: fixed; z-index: 1200; inset: 0; display: grid; place-items: center; padding: 16px; background: rgb(15 23 42 / 45%); }
.place-dialog { width: min(100%, 640px); max-height: min(80dvh, 720px); overflow: auto; padding: 20px; border-radius: 16px; background: #FFFFFF; color: #0F172A; }
.place-dialog-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.place-dialog-head button, .place-dialog-search button, .place-dialog li button { padding: 8px 12px; border-radius: 8px; background: #0F4C81; color: #FFFFFF; font-weight: 700; }
.place-dialog-search { display: flex; gap: 8px; margin-top: 16px; }
.place-dialog-search input { min-width: 0; flex: 1; padding: 10px; border: 1px solid #CBD5E1; border-radius: 8px; }
.place-dialog ul { display: grid; gap: 8px; margin: 16px 0 0; padding: 0; list-style: none; }
.place-dialog li { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 12px 0; border-top: 1px solid #E2E8F0; }
.place-dialog li small { display: block; margin-top: 4px; color: #475569; }
@media (max-width: 600px) { .place-dialog-search { flex-wrap: wrap; } .place-dialog-search button { width: 100%; } }
</style>
