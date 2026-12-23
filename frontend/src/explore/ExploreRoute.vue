<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { loadPlacePhotos, resolvePlace, searchPlaces } from '../api/places.js'
import { reviewsApi } from '../api/reviews.js'
import PlacePhoto from './PlacePhoto.vue'
import RouteMap from './RouteMap.vue'
import { cities, hasCoordinates, maxStops, maxTripMinutes } from './plan.js'
import { catalogFor, defaultPhotoFor, kindOf, placeKey, placeKinds } from './prototypeOptions.js'
import { cityCenter } from './travelCities.js'
import { displayPlaceAddress, displayPlaceTitle, verifiedPlaces, inCity, placeHint } from './routeCandidates.js'
import PlaceAddDialog from '../components/PlaceAddDialog.vue'
import { useExplorePlan } from './useExplorePlan.js'

const props = defineProps({ highlightPickup: Boolean })
const emit = defineEmits(['toggle-schedule'])
const router = useRouter()
const draft = useExplorePlan()
const tab = ref('route')
const query = ref('')
const contentType = ref('all')
const role = ref('stop')
const searchInput = ref(null)
const results = ref([])
const phase = ref('idle')
const activePlace = ref(null)
const invalidated = ref('')
const detailBusy = ref('')
const showPin = ref(false)
const outsideCity = ref(false)
const targetWaypointId = ref(null)
const reviewIndex = ref([])
let pending
let pendingPhotos

const reviewNorm = text => displayPlaceTitle(text).normalize('NFKC').toLowerCase().replace(/[\s·\-()]/g, '')
function reviewInfoFor(place) {
    if (!place || !reviewIndex.value.length) return null
    const name = reviewNorm(place.title)
    if (!name) return null
    return reviewIndex.value.find(row => row.cityCode === (place.cityCode || draft.plan.cityCode)
        && (reviewNorm(row.name) === name || (name.length >= 3 && reviewNorm(row.name).includes(name)))) ?? null
}

onMounted(async () => {
    try {
        const rows = await reviewsApi.places()
        reviewIndex.value = (rows ?? []).filter(row => row.count > 0 || row.aiSummary || row.warning)
    } catch {
        reviewIndex.value = []
    }
})

const itinerary = computed(() => {
    const raw = [
        ...(draft.plan.origin ? [{ id: 'origin', place: draft.plan.origin, label: '출발지' }] : []),
        ...draft.plan.waypoints.map((stop, index) => ({ ...stop, index, label: draft.plan.pickupId === stop.id
            && draft.plan.mode === 'PICKUP_RETURN' ? '약 수령' : '경유지' })),
        ...(draft.plan.destination ? [{ id: 'destination', place: draft.plan.destination, label: '도착지' }] : []),
    ]
    let order = 0
    return raw.map(item => ({ ...item, order: item.place ? ++order : null }))
})
const needsPickup = computed(() => draft.plan.mode === 'PICKUP_RETURN'
    && !draft.plan.waypoints.some(stop => stop.place && stop.id === draft.plan.pickupId))
const routePlaces = computed(() => itinerary.value.map(({ place }) => place).filter(Boolean))
const catalog = computed(() => catalogFor(draft.plan.cityCode))
const term = computed(() => query.value.trim())
const matches = computed(() => {
    const word = term.value.toLowerCase()
    // '오사카 난바'처럼 도시 이름을 붙여 찾으면 도시 이름을 뗀 말로도 카탈로그를 본다.
    const cityLabel = (cities[draft.plan.cityCode] ?? '').toLowerCase()
    const shortWord = cityLabel && word.startsWith(cityLabel + ' ') ? word.slice(cityLabel.length).trim() : ''
    const hit = text => text.includes(word) || (shortWord.length >= 2 && text.includes(shortWord))
    const found = [...verifiedPlaces(word, draft.plan.cityCode), ...catalog.value.filter(({ title, address }) => hit((title + ' ' + address).toLowerCase())), ...results.value]
    const distinct = new Map(found.filter(hasCoordinates).map((place) => [placeKey(place), place]))
    return Array.from(distinct.values())
        .filter((place) => contentType.value === 'all' || Number(place.contentType) === Number(contentType.value))
})
const searched = computed(() => phase.value !== 'idle')
const suggestions = computed(() => tab.value === 'catalog' ? (searched.value ? matches.value.slice(0, 32) : []) : [])
const hasCurrentQuery = computed(() => Array.from(term.value).length >= 2)
const plannedDuration = computed(() => {
    const { departureAt, flightAt, flightToHomeMinutes } = draft.plan
    const minutes = Math.round((Date.parse(flightAt + ':00Z') - Date.parse(departureAt + ':00Z')) / 60000) + flightToHomeMinutes
    return Number.isFinite(minutes) && minutes > 0 ? Math.floor(minutes / 60) + '시간 ' + minutes % 60 + '분' : '시간 미입력'
})
const addDisabled = computed(() => role.value === 'stop' && targetWaypointId.value === null && draft.plan.waypoints.length >= maxStops)
const slots = { origin: '출발지', stop: '경유지', destination: '도착지' }
const actions = { origin: '출발지로 선택', stop: '경유지로 추가', destination: '도착지로 선택' }

function resetSearch() {
    pending?.abort()
    pending = undefined
    pendingPhotos?.abort()
    pendingPhotos = undefined
    results.value = []
    phase.value = 'idle'
}

watch(query, resetSearch)
watch(outsideCity, resetSearch)
watch(() => draft.plan.cityCode, () => {
    // 도시가 바뀌면 이전 도시에서 받은 검색 결과와 선택 강조를 새 동선에 섞지 않는다.
    query.value = ''
    activePlace.value = null
    invalidated.value = ''
    resetSearch()
})
onBeforeUnmount(resetSearch)

async function openCatalog(target = 'stop', waypointId = null) {
    if (tab.value !== 'catalog') {
        resetSearch()
        query.value = ''
        activePlace.value = null
    }
    role.value = target
    targetWaypointId.value = target === 'stop' ? waypointId : null
    outsideCity.value = false
    contentType.value = 'all'
    tab.value = 'catalog'
    await nextTick()
    searchInput.value?.focus({ preventScroll: true })
}

function openRouteTab() {
    tab.value = 'route'
}

function addPickupSlot() {
    tab.value = 'route'
    if (draft.plan.waypoints.length >= maxStops) return
    const existing = draft.plan.waypoints.find(stop => !stop.place)
    if (existing) {
        void openCatalog('stop', existing.id)
        return
    }
    const id = ++draft.nextWaypointId
    draft.plan.waypoints.push({ id, place: null, stayMinutes: 30 })
    void openCatalog('stop', id)
}

defineExpose({ openCatalog, openRouteTab, addPickupSlot })

async function addPhotos(page) {
    const controller = new AbortController()
    pendingPhotos = controller
    const photos = await loadPlacePhotos(page, controller.signal)
    if (controller.signal.aborted || pendingPhotos !== controller) return
    pendingPhotos = undefined
    for (const place of page) {
        if (Object.hasOwn(photos, place.externalId)) place.photo = photos[place.externalId]
        place.photoPending = false
    }
}

async function search() {
    if (placeHint(term.value) || !hasCurrentQuery.value || phase.value === 'loading') return
    const controller = new AbortController()
    pending = controller
    phase.value = 'loading'
    results.value = []
    activePlace.value = null
    pendingPhotos?.abort()
    const selectedContentType = contentType.value === 'all' ? null : Number(contentType.value)
    const center = outsideCity.value ? null : cityCenter(draft.plan.cityCode)
    const collect = (places, overseas) => {
        if (pending !== controller) return
        const page = places.filter(item => outsideCity.value || inCity(item, draft.plan.cityCode)).map(place => reactive({ ...place, photoPending: overseas && Boolean(place.externalId) }))
        results.value.push(...page)
        if (overseas && page.length) void addPhotos(page)
    }
    const searchCity = outsideCity.value ? null : draft.plan.cityCode
    let { incomplete } = await searchPlaces(term.value, controller.signal, collect, selectedContentType, center, searchCity)
    const prefix = cities[draft.plan.cityCode] + ' '
    if (pending === controller && !matches.value.length && !outsideCity.value && term.value.startsWith(prefix)) {
        const short = term.value.slice(prefix.length).trim()
        if (short.length >= 2 && !placeHint(short)) {
            const retry = await searchPlaces(short, controller.signal, collect, selectedContentType, center, searchCity)
            incomplete = incomplete || retry.incomplete
        }
    }
    if (pending !== controller) return
    pending = undefined
    phase.value = incomplete ? 'incomplete' : 'ready'
}

async function openDetail(place) {
    if (!Number.isFinite(place.lat) || !Number.isFinite(place.lng)) return
    detailBusy.value = placeKey(place)
    try {
        const detail = await resolvePlace({ ...place, cityCode: draft.plan.cityCode })
        await router.push({
            name: 'place-detail',
            params: { placeId: detail.placeId },
            state: { placePreview: detail },
        })
    } catch (failure) {
        invalidated.value = failure.message
    } finally {
        detailBusy.value = ''
    }
}

function addPlace(place, target) {
    if (!hasCoordinates(place)) return
    place = { ...place, title: displayPlaceTitle(place.title), address: displayPlaceAddress(place.address), photoPending: false }
    if (target === 'stop') {
        const index = targetWaypointId.value === null ? -1
            : draft.plan.waypoints.findIndex(stop => stop.id === targetWaypointId.value)
        if (index >= 0) {
            draft.plan.waypoints[index].place = place
        } else {
            if (addDisabled.value) return
            draft.plan.waypoints.push({ id: ++draft.nextWaypointId, place, stayMinutes: 30 })
        }
    } else {
        draft.plan[target] = place
    }
    targetWaypointId.value = null
    activePlace.value = place
    invalidated.value = slots[target] + ' · ' + place.title + '을(를) 선택했어요.'
    tab.value = 'route'
}

function addWaypointSlot() {
    if (draft.plan.waypoints.length >= maxStops) return
    draft.plan.waypoints.push({ id: ++draft.nextWaypointId, place: null, stayMinutes: 30 })
}

function removePlace(item) {
    activePlace.value = null
    if (item.id === 'origin' || item.id === 'destination') {
        draft.plan[item.id] = null
    } else {
        draft.plan.waypoints.splice(item.index, 1)
        if (draft.plan.pickupId === item.id) draft.plan.pickupId = null
    }
    invalidated.value = (item.place?.title ?? '빈 경유지') + '을(를) 삭제했어요.'
}

function moveStop(index, direction) {
    const [stop] = draft.plan.waypoints.splice(index, 1)
    draft.plan.waypoints.splice(index + direction, 0, stop)
}

function changeStay(item, difference) {
    draft.plan.waypoints[item.index].stayMinutes = Math.max(0, Math.min(maxTripMinutes, (item.stayMinutes || 0) + difference))
}

function showPlace(place) {
    activePlace.value = { ...place }
}
</script>

<template>
    <div class="travel-route-heading">
        <div>
            <h1 id="travel-step-heading" tabindex="-1">{{ cities[draft.plan.cityCode] }}에서 약을 들고 이동할 경로를 확인하세요</h1>
            <p>지도 핀이나 장소 이름을 눌러 위치를 확인하고, 동선에서 머무는 시간을 조정하세요.</p>
        </div>
        <div class="travel-route-estimate">
            <span v-if="draft.plan.includeFlight === false">약 휴대 구간 <strong>{{ draft.plan.mode === 'PICKUP_RETURN' ? '수령지 → 도착지' : '도착지까지' }}</strong></span>
            <span v-else>총 예상 소요 <strong>{{ plannedDuration }}</strong></span>
            <button type="button" class="travel-map-link" @click="emit('toggle-schedule')">항공편 · 세부 설정</button>
        </div>
    </div>
    <div class="travel-route-grid">
        <section class="travel-route-panel" aria-label="동선과 장소 검색">
            <div class="travel-route-tabs">
                <button type="button" :aria-pressed="tab === 'route'" @click="tab = 'route'">내 이동 순서 ({{ routePlaces.length }})</button>
                <button type="button" :aria-pressed="tab === 'catalog'" @click="openCatalog()">장소·병원 추가하기</button>
            </div>
            <div class="travel-route-scroll">
                <p class="sr-only" role="status">{{ invalidated }}</p>
                <div v-if="tab === 'route'" class="travel-route-cards">
                    <p v-if="needsPickup" class="travel-pickup-guide" role="status">
                        약 수령 모드예요. 약을 받을 경유지를 추가하고 <strong>수령지로 지정</strong> 버튼을 눌러 주세요.
                    </p>
                    <article v-if="!draft.plan.origin" class="travel-stop-card travel-empty-stop">
                        <div><strong>출발지</strong><small>여행 동선의 시작 장소</small></div>
                        <button type="button" class="travel-endpoint-button" @click="openCatalog('origin')">＋ 출발지 선택</button>
                    </article>
                    <article v-for="item in itinerary" :key="item.id" class="travel-stop-card"
                             :class="{ 'travel-empty-stop': !item.place, 'travel-pickup-needed': props.highlightPickup && needsPickup && item.index !== undefined && item.place }">
                        <template v-if="item.place">
                            <div class="travel-stop-head">
                                <span class="travel-stop-number">{{ item.order }}</span>
                                <div class="travel-stop-name">
                                    <button type="button" @click="showPlace(item.place)">{{ displayPlaceTitle(item.place.title) }}</button>
                                    <small>{{ item.label }}</small>
                                </div>
                                <div class="travel-stop-actions">
                                    <button v-if="item.id === 'origin' || item.id === 'destination'" type="button"
                                            class="travel-endpoint-button" :aria-label="slots[item.id] + ' 변경'"
                                            @click="openCatalog(item.id)">변경</button>
                                    <template v-if="item.index !== undefined">
                                        <button type="button" :aria-label="item.order + '번 ' + displayPlaceTitle(item.place.title) + ' 위로 이동'" :disabled="item.index === 0"
                                                @click="moveStop(item.index, -1)">↑</button>
                                        <button type="button" :aria-label="item.order + '번 ' + displayPlaceTitle(item.place.title) + ' 아래로 이동'"
                                                :disabled="item.index === draft.plan.waypoints.length - 1" @click="moveStop(item.index, 1)">↓</button>
                                    </template>
                                    <button type="button" class="travel-remove" :aria-label="item.order + '번 ' + displayPlaceTitle(item.place.title) + ' 삭제'" @click="removePlace(item)">×</button>
                                </div>
                            </div>
                            <div v-if="item.index !== undefined" class="travel-stop-duration">
                                <span>머무는 시간</span>
                                <button type="button" :aria-label="item.order + '번 ' + displayPlaceTitle(item.place.title) + ' 15분 줄이기'" @click="changeStay(item, -15)">−</button>
                                <label>
                                    <input v-model.number="draft.plan.waypoints[item.index].stayMinutes" type="number" min="0"
                                           :max="maxTripMinutes" step="1" :aria-label="item.order + '번 ' + displayPlaceTitle(item.place.title) + ' 체류 시간'">분
                                </label>
                                <button type="button" :aria-label="item.order + '번 ' + displayPlaceTitle(item.place.title) + ' 15분 늘리기'" @click="changeStay(item, 15)">+</button>
                                <button v-if="draft.plan.mode === 'PICKUP_RETURN'" type="button" class="travel-pickup-button"
                                        :class="{ 'travel-pickup-needed-btn': props.highlightPickup && needsPickup }"
                                        :aria-pressed="draft.plan.pickupId === item.id" @click="draft.plan.pickupId = item.id">
                                    <span v-if="draft.plan.pickupId === item.id" class="travel-choice-check travel-choice-check-inline" aria-hidden="true">✓</span>
                                    {{ draft.plan.pickupId === item.id ? '수령지로 선택됨' : '수령지로 지정' }}
                                </button>
                            </div>
                        </template>
                        <div v-else class="travel-empty-waypoint">
                            <div><strong>{{ needsPickup ? '약 수령 경유지' : '경유지' }}</strong><small>{{ needsPickup ? '약을 받을 병원·약국을 선택해 주세요.' : '들를 곳이 있을 때만 추가하세요.' }}</small></div>
                            <button type="button" class="travel-endpoint-button" :aria-label="(item.index + 1) + '번 빈 경유지 선택'" @click="openCatalog('stop', item.id)">경유지 선택</button>
                            <button type="button" class="travel-endpoint-button" :aria-label="(item.index + 1) + '번 빈 경유지 삭제'" @click="removePlace(item)">빈 칸 삭제</button>
                        </div>
                    </article>
                    <article v-if="!draft.plan.destination" class="travel-stop-card travel-empty-stop">
                        <div><strong>도착지</strong><small>여행 동선의 마지막 장소</small></div>
                        <button type="button" class="travel-endpoint-button" @click="openCatalog('destination')">＋ 도착지 선택</button>
                    </article>
                    <div class="travel-waypoint-add">
                        <button type="button" class="travel-endpoint-button" :disabled="draft.plan.waypoints.length >= maxStops" @click="addWaypointSlot">경유지 추가</button>
                        <small>빈 경유지를 추가한 뒤 원하는 장소를 선택할 수 있어요.</small>
                    </div>
                </div>
                <div v-else class="travel-catalog">
                    <form class="travel-input-row" @submit.prevent="search">
                        <input ref="searchInput" v-model="query" type="search" :aria-label="slots[role] + ' 검색'"
                               :placeholder="role === 'destination' ? '도착지 이름 또는 주소 검색' : cities[draft.plan.cityCode] + ' 장소 이름 또는 주소 검색'">
                        <button type="submit" class="travel-primary" :disabled="!!placeHint(term) || !hasCurrentQuery || phase === 'loading'">검색</button>
                    </form>
                    <div class="route-search-options">
                        <label><input v-model="outsideCity" type="checkbox"> {{ cities[draft.plan.cityCode] }} 외 지역도 검색</label>
                        <button type="button" class="travel-map-link" @click="showPin = true">지도에서 직접 지정</button>
                    </div>
                    <p v-if="term && placeHint(term)" class="travel-caption">{{ placeHint(term) }}</p>
                    <div v-if="!searched" class="travel-catalog-guide">
                        <img src="/images/explore/search-guide.svg" alt="" width="240" height="160" loading="lazy">
                        <p><strong>{{ slots[role] }}로 등록할 장소를 검색해 보세요.</strong><br>
                            장소 이름이나 주소를 입력하고 검색하면 결과가 여기에 표시돼요.</p>
                    </div>
                    <template v-else>
                    <p v-if="phase === 'loading'" class="travel-caption" role="status">장소를 찾고 있어요.</p>
                    <p v-if="phase === 'incomplete'" class="travel-caption" role="status">일부 검색에 실패했어요. 도착한 결과를 선택하거나 다시 검색할 수 있어요.</p>
                    <p v-if="!matches.length && phase !== 'loading'" class="travel-caption" role="status">표시할 장소가 없어요. 다른 장소 이름이나 주소로 검색해 주세요.</p>
                    <article v-for="place in matches" :key="placeKey(place)" class="travel-result-card">
                        <div class="travel-result-head">
                            <PlacePhoto :photo="place.photo" :title="place.title"
                                        :pending="place.photoPending"
                                        :fallback="defaultPhotoFor(place)"/>
                            <div class="travel-result-copy">
                                <strong>{{ displayPlaceTitle(place.title) }}</strong>
                                <small v-if="place.address">{{ displayPlaceAddress(place.address) }}</small>
                                <p v-if="reviewInfoFor(place)" class="travel-review-badge" :class="{ warning: reviewInfoFor(place).warning }">
                                    <span v-if="reviewInfoFor(place).warning">주의 제보 · </span>
                                    <span>현장 후기 {{ reviewInfoFor(place).count }}건</span>
                                    <template v-if="reviewInfoFor(place).aiSummary"> · {{ reviewInfoFor(place).aiSummary }}</template>
                                </p>
                            </div>
                            <span class="travel-kind">{{ placeKinds[kindOf(place)].label }}</span>
                        </div>
                        <div class="travel-result-actions">
                            <button type="button" class="travel-map-link" :aria-label="place.title + ' 지도에서 보기'" @click="showPlace(place)">⌖ 지도에서 보기</button>
                            <button type="button" class="travel-map-link" :disabled="detailBusy === placeKey(place)" @click="openDetail(place)">{{ detailBusy === placeKey(place) ? '여는 중…' : '상세 보기' }}</button>
                            <div class="travel-place-actions">
                                <button v-for="(label, target) in actions" :key="target" type="button"
                                        :class="{ 'travel-place-action-primary': target === role }"
                                        :disabled="target === 'stop' && addDisabled" :aria-label="place.title + ' ' + label"
                                        @click="addPlace(place, target)">{{ label }}</button>
                            </div>
                        </div>
                    </article>
                    </template>
                </div>
            </div>
        </section>
        <PlaceAddDialog :open="showPin" route-entry start-on-map :initial-query="term" :city-code="draft.plan.cityCode"
                        :title="slots[role] + ' 위치 선택'" @add="addPlace($event, role)" @close="showPin = false" />
        <RouteMap :places="routePlaces" :suggestions="suggestions" :active-place="activePlace" :default-center="cityCenter(draft.plan.cityCode)" @select="showPlace"/>
    </div>
</template>
