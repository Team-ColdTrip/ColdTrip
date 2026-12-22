<script setup>
import { onBeforeUnmount, onMounted, toRef } from 'vue'
import { useNews } from './useNews.js'
import { cities } from '../explore/travelCities.js'

const props = defineProps({
    cityCode: { type: String, default: '' },
})
const { cityCode, items, loading, error, load, cancel } = useNews(toRef(props, 'cityCode'))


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
    <section class="travel-news" aria-labelledby="travel-news-title">
        <div class="flex flex-wrap items-end justify-between gap-3">
            <div>
                <h2 id="travel-news-title" class="text-xl font-bold text-slate-900">여행·규정 소식</h2>
                <p class="mt-1 text-sm text-slate-600">공개 기관의 최신 안내를 한국어로 간단히 읽고 원문을 확인해요.</p>
            </div>

            <label class="text-sm font-medium text-slate-700">
                소식 지역
                <select v-model="cityCode" class="ml-2 rounded border border-slate-300 px-3 py-2" @change="load">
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
                    {{ item.titleKo || item.title }}
                </a>
                <p v-if="item.summaryKo" class="mt-2 text-sm leading-relaxed text-slate-700">{{ item.summaryKo }}</p>
                <p v-else class="mt-2 text-xs text-slate-500">한국어 요약이 아직 없어 원문 제목을 표시합니다.</p>                <p class="mt-1 text-xs text-slate-600">
                    {{ item.source }} · 발행 {{ formatDate(item.publishedAt) }} · 수집 {{ formatDate(item.collectedAt, true) }}
                </p>
            </li>
        </ul>
    </section>
</template>

<style scoped>
.travel-news {
    width: min(calc(100% - 48px), 1152px);
    margin: 0 auto 32px;
    padding-top: 24px;
    border-top: 1px solid #E2E8F0;
}

@media (max-width: 600px) {
    .travel-news {
        width: calc(100% - 28px);
        margin-bottom: 24px;
        padding-top: 20px;
    }
}
</style>
