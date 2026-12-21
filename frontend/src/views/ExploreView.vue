<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { cities, travelCity } from '../explore/travelCities.js'
import PlacePicker from '../explore/PlacePicker.vue'
import RouteMap from '../explore/RouteMap.vue'
import NewsList from '../news/NewsList.vue'

const route = useRoute()
const router = useRouter()
const cityCode = computed({
    get: () => travelCity(route.query.city),
    set: city => router.replace({ query: { ...route.query, city: city || undefined }, hash: route.hash }),
})

const origin = ref(null)
const destination = ref(null)
const waypoints = ref([])
let waypointId = 0
const itinerary = computed(() => [origin.value, ...waypoints.value.map(({ place }) => place), destination.value].filter(Boolean))
</script>

<template>
    <main class="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <div class="mb-6">
            <h1 class="text-2xl font-bold text-slate-900">여행 동선 만들기</h1>
            <p class="mt-2 text-sm text-slate-600">출발지와 목적지를 지정하고 여행 중 들를 장소를 추가하세요.</p>
        </div>
        <label class="mb-5 block text-sm font-semibold text-slate-700">
            여행 도시
            <select v-model="cityCode" class="ml-2 rounded-lg border border-slate-300 bg-white px-3 py-2">
                <option v-for="city in cities" :key="city.value" :value="city.value">{{ city.label }}</option>
            </select>
            <span class="ml-2 font-normal">아래 여행 소식에 적용돼요. 장소는 모든 지역에서 검색해요.</span>
        </label>
        <div class="grid items-start gap-6 md:grid-cols-[minmax(0,5fr)_minmax(0,6fr)]">
            <section aria-label="장소 검색" class="space-y-6 rounded-2xl border border-slate-200 bg-white p-5 sm:p-6 lg:p-8">
                <PlacePicker v-model="origin" label="출발지"/>
                <section v-for="(waypoint, index) in waypoints" :key="waypoint.id"
                         class="border-t border-slate-200 pt-5">
                    <PlacePicker v-model="waypoint.place" :label="'경유지 ' + (index + 1)">
                        <template #action>
                            <button type="button" class="min-h-10 px-2 text-sm text-slate-600 underline underline-offset-4"
                                    :aria-label="'경유지 ' + (index + 1) + ' 삭제'" @click="waypoints.splice(index, 1)">삭제</button>
                        </template>
                    </PlacePicker>
                </section>
                <button type="button" class="min-h-11 w-full rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium"
                        @click="waypoints.push({ id: ++waypointId, place: null })">+ 경유지 추가</button>
                <PlacePicker v-model="destination" label="목적지"/>
            </section>

            <section aria-labelledby="itinerary-heading" class="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6 lg:p-8">
                <h2 id="itinerary-heading" class="font-bold text-slate-900">선택한 동선</h2>
                <RouteMap :places="itinerary" class="mt-5"/>
                <p v-if="!itinerary.length" class="mt-5 text-sm text-slate-600">장소를 지정하면 여기에 표시돼요.</p>
                <ol v-else class="mt-6 list-decimal space-y-4 pl-6 [overflow-wrap:anywhere] text-sm text-slate-800">
                    <li v-for="(place, index) in itinerary" :key="index">
                        {{ place.title }}
                        <span v-if="place.source === 'MANUAL'" class="ml-2 text-xs text-amber-800">좌표 미확인</span>
                    </li>
                </ol>
                <footer class="mt-6 border-t border-slate-200 pt-4 text-xs leading-5 text-slate-600">
                    Powered by <a class="underline" href="https://www.geoapify.com/">Geoapify</a>
                    <span aria-hidden="true"> · </span>
                    <a class="underline" href="https://www.data.go.kr/data/15101578/openapi.do?recommendDataYn=Y">한국관광공사 TourAPI</a>
                </footer>
            </section>
        </div>
        <NewsList :city-code="cityCode"/>
    </main>
</template>
