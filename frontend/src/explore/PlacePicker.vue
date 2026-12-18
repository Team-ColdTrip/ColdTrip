<script setup>
import { onBeforeUnmount, ref, useId, watch } from 'vue'
import { searchPlaces } from '../api/places.js'

defineProps({ label: { type: String, required: true } })
const place = defineModel({ default: null })
const inputId = useId()
const query = ref(place.value?.title ?? '')
const places = ref([])
const phase = ref('idle')
let pending

watch(query, () => {
    pending?.abort()
    pending = undefined
    places.value = []
    phase.value = 'idle'
    if (place.value && query.value !== place.value.title) place.value = null
})
onBeforeUnmount(() => pending?.abort())

async function search() {
    const term = query.value.trim()
    if (Array.from(term).length < 2 || phase.value === 'loading') return
    const request = new AbortController()
    pending = request
    phase.value = 'loading'
    try {
        const result = await searchPlaces(term, request.signal)
        if (pending !== request) return
        places.value = result.places
        phase.value = result.incomplete ? 'incomplete' : 'ready'
    } catch {
        if (pending === request) phase.value = 'incomplete'
    }
}

function select(result) {
    pending?.abort()
    pending = undefined
    query.value = result.title
    place.value = result
    places.value = []
    phase.value = 'idle'
}
</script>

<template>
    <div class="space-y-2">
        <label :for="inputId" class="block text-sm font-semibold text-slate-800">{{ label }}</label>
        <form class="flex gap-2" @submit.prevent="search">
            <input :id="inputId" v-model="query" type="search" maxlength="120" autocomplete="off"
                   placeholder="장소 이름 또는 주소" class="min-w-0 flex-1 rounded-lg border border-slate-300 px-3 py-2">
            <button type="submit" class="rounded-lg bg-slate-900 px-3 py-2 text-sm font-semibold text-white disabled:opacity-50"
                    :disabled="Array.from(query.trim()).length < 2 || phase === 'loading'">검색</button>
        </form>

        <p v-if="phase === 'loading'" role="status" class="text-sm text-slate-600">장소를 찾고 있어요.</p>
        <p v-else-if="phase === 'incomplete'" role="status" class="text-sm text-amber-800">
            일부 검색 결과를 불러오지 못했어요. 다시 검색하거나 직접 입력할 수 있어요.
        </p>
        <p v-else-if="phase === 'ready' && !places.length" role="status" class="text-sm text-slate-600">
            검색 결과가 없어요. 입력한 이름을 그대로 사용할 수 있어요.
        </p>

        <ul v-if="places.length" class="max-h-60 divide-y overflow-y-auto rounded-lg border border-slate-200">
            <li v-for="result in places" :key="result.source + ':' + (result.placeId ?? result.externalId)">
                <button type="button" class="block w-full px-3 py-2 text-left hover:bg-slate-50" @click="select(result)">
                    <span class="block text-sm font-semibold">{{ result.title }}</span>
                    <span v-if="result.address && result.address !== result.title" class="block text-xs text-slate-600">
                        {{ result.address }}
                    </span>
                </button>
            </li>
        </ul>
        <p v-if="places.some(result => result.source === 'TOUR_API') || place?.source === 'TOUR_API'" class="text-xs text-slate-600">
            검색 데이터 · <a class="underline" href="https://www.data.go.kr/data/15101578/openapi.do?recommendDataYn=Y">한국관광공사 TourAPI</a>
        </p>
        <p v-if="places.some(result => result.source === 'GEOAPIFY') || place?.source === 'GEOAPIFY'" class="text-xs text-slate-600">
            검색 데이터 · <a class="underline" href="https://www.geoapify.com/">Geoapify</a> ·
            <a class="underline" href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a>
        </p>

        <button v-if="query.trim() && !place" type="button" class="text-sm font-medium text-blue-800 underline"
                @click="select({ title: query.trim(), source: 'MANUAL', lat: null, lng: null })">직접 입력</button>
        <p v-if="place" class="text-sm text-slate-700" role="status">
            {{ place.title }} · {{ place.source === 'MANUAL' ? '좌표 미확인' : '좌표 확인됨' }}
        </p>
    </div>
</template>
