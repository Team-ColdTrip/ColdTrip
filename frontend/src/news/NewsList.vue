<script setup>
import { onBeforeUnmount, onMounted, toRef } from 'vue'
import { useNews } from './useNews.js'

const props = defineProps({
    cityCode: { type: String, default: '' },
})
const { cityCode, items, loading, error, load, cancel } = useNews(toRef(props, 'cityCode'))
const cities = [
    { value: '', label: '전체' },
    { value: 'BUSAN', label: '부산' },
    { value: 'TOKYO', label: '도쿄' },
    { value: 'FUKUOKA', label: '후쿠오카' },
    { value: 'OSAKA', label: '오사카' },
    { value: 'BANGKOK', label: '방콕' },
    { value: 'PARIS', label: '파리' },
]

function formatDate(value, includeTime = false) {
    if (!value) return '시각 정보 없음'
    const date = new Date(value.endsWith?.('Z') ? value : value + 'Z')
    if (Number.isNaN(date.getTime())) return '시각 정보 없음'
    return new Intl.DateTimeFormat('ko-KR', includeTime
        ? { dateStyle: 'medium', timeStyle: 'short' }
        : { dateStyle: 'medium' }).format(date)
}

onMounted(load)
onBeforeUnmount(cancel)
</script>

<template>
    <section class="mt-8 border-y border-slate-200 py-6" aria-labelledby="travel-news-title">
        <div class="flex flex-wrap items-end justify-between gap-3">
            <div>
                <h2 id="travel-news-title" class="text-xl font-bold text-slate-900">여행·규정 소식</h2>
                <p class="mt-1 text-sm text-slate-600">공개 기관이 새로 발행한 안내를 제목과 원문 링크로 확인해요.</p>
            </div>
            <label class="text-sm font-semibold text-slate-700">
                도시
                <select v-model="cityCode" class="ml-2 rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-normal" @change="load">
                    <option v-for="city in cities" :key="city.value" :value="city.value">{{ city.label }}</option>
                </select>
            </label>
        </div>

        <p v-if="loading" class="mt-5 text-sm text-slate-600" role="status">여행 소식을 불러오는 중…</p>
        <p v-else-if="error" class="mt-5 rounded-lg bg-rose-50 px-3 py-2 text-sm text-rose-800" role="alert">
            {{ error }}
            <button type="button" class="ml-2 font-bold underline" @click="load">다시 시도</button>
        </p>
        <p v-else-if="!items.length" class="mt-5 text-sm text-slate-600" role="status">표시할 여행 소식이 아직 없어요.</p>
        <ul v-else class="mt-5 divide-y divide-slate-200 border-y border-slate-200">
            <li v-for="item in items" :key="item.id" class="py-4">
                <a :href="item.url" target="_blank" rel="noreferrer" class="font-bold text-slate-900 underline decoration-slate-300 underline-offset-4 hover:text-teal-800">
                    {{ item.title }}
                </a>
                <p class="mt-1 text-xs text-slate-600">
                    {{ item.source }} · 발행 {{ formatDate(item.publishedAt) }} · 수집 {{ formatDate(item.collectedAt, true) }}
                </p>
            </li>
        </ul>
    </section>
</template>
