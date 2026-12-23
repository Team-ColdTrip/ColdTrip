<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { displayPlaceAddress, displayPlaceTitle, verifiedPlaces, inCity, placeHint } from '../explore/routeCandidates.js'
import { catalogFor } from '../explore/prototypeOptions.js'
import { cities } from '../explore/plan.js'
import { hasCoordinates as validPoint } from '../explore/plan.js'
import markerUrl from 'leaflet/dist/images/marker-icon.png'
import markerRetinaUrl from 'leaflet/dist/images/marker-icon-2x.png'
import { icon, map as createMap, marker, tileLayer } from 'leaflet'
import { searchNearbyPlaces, searchPlaces } from '../api/places.js'

const props = defineProps({
    routeEntry: Boolean,
    startOnMap: Boolean,
    initialQuery: { type: String, default: '' },
    open: { type: Boolean, default: false },
    cityCode: { type: String, default: '' },
    center: { type: Object, default: null },
    allowCitySelect: { type: Boolean, default: false },
    title: { type: String, default: '' },
})
const emit = defineEmits(['close', 'add'])
const everywhere = ref(false)
const mode = ref('search')
const query = ref('')
const results = ref([])
const loading = ref(false)
const error = ref('')
const input = ref(null)
const category = ref('ATTRACTION')
const selectedCity = ref('')
const addressMode = ref(false)
const manualName = ref('')
const manualAddress = ref('')
const manualCategory = ref('ATTRACTION')
const manualPoint = ref(null)
const mapContainer = ref(null)
const cityOptions = [
    ['ETC', '기타 지역'], ['BUSAN', '부산'], ['TOKYO', '도쿄'], ['FUKUOKA', '후쿠오카'],
    ['OSAKA', '오사카'], ['BANGKOK', '방콕'], ['PARIS', '파리'],
]
const categories = [
    ['ATTRACTION', '관광·문화'], ['FOOD', '식사·카페'], ['STAY', '숙소'],
    ['MEDICAL', '병원·약국'], ['TRANSPORT', '공항·철도'], ['SHOPPING', '쇼핑'],
]
const cityCenters = {
    BUSAN: [35.1796, 129.0756], TOKYO: [35.6762, 139.6503], FUKUOKA: [33.5904, 130.4017],
    OSAKA: [34.6937, 135.5023], BANGKOK: [13.7563, 100.5018], PARIS: [48.8566, 2.3522],
}
let controller
let map
let pin

const manualIcon = icon({
    iconUrl: markerUrl, iconRetinaUrl: markerRetinaUrl,
    iconSize: [25, 41], iconAnchor: [12, 41],
})

function initialPoint() {
    if (validPoint(props.center)) return props.center
    const city = props.cityCode || selectedCity.value
    const point = cityCenters[city]
    return point ? { lat: point[0], lng: point[1] } : null
}

function setManualPoint(point) {
    if (!validPoint(point) || !map) return
    manualPoint.value = { lat: point.lat, lng: point.lng }
    if (pin) pin.remove()
    pin = marker([point.lat, point.lng], { draggable: true, icon: manualIcon, alt: '선택한 위치' }).addTo(map)
    pin.on('dragend', () => {
        const position = pin.getLatLng()
        manualPoint.value = { lat: position.lat, lng: position.lng }
    })
    map.panTo([point.lat, point.lng])
}

function destroyMap() {
    map?.remove()
    map = undefined
    pin = undefined
}

async function initializeMap() {
    if (!props.open || mode.value !== 'manual') return
    await nextTick()
    if (!props.open || mode.value !== 'manual' || !mapContainer.value) return
    destroyMap()
    const point = initialPoint()
    map = createMap(mapContainer.value, { scrollWheelZoom: false })
        .setView(point ? [point.lat, point.lng] : [20, 0], point ? 13 : 2)
    tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
        maxZoom: 19,
    }).addTo(map)
    map.on('click', event => setManualPoint(event.latlng))
    // 도시 중심은 지도의 시작점이다. 핀은 사용자가 위치를 누른 뒤에만 표시한다.
}

function close() {
    controller?.abort()
    emit('close')
}

function appendResults(items) {
    const merged = [...results.value, ...items]
    const deduped = []
    for (const place of merged) {
        if (!validPoint(place)) continue
        const key = place.externalId ? `${place.source}:${place.externalId}`
            : `${place.title}:${place.lat?.toFixed(5)}:${place.lng?.toFixed(5)}`
        const normTitle = displayPlaceTitle(place.title).toLowerCase().replace(/\s+/g, '')
        const existingIndex = deduped.findIndex(other => {
            const otherKey = other.externalId ? `${other.source}:${other.externalId}`
                : `${other.title}:${other.lat?.toFixed(5)}:${other.lng?.toFixed(5)}`
            if (otherKey === key) return true
            const sameTitle = displayPlaceTitle(other.title).toLowerCase().replace(/\s+/g, '') === normTitle
            return sameTitle && Math.abs(other.lat - place.lat) < 0.003 && Math.abs(other.lng - place.lng) < 0.003
        })
        if (existingIndex < 0) {
            deduped.push(place)
        } else if ((place.address?.length ?? 0) > (deduped[existingIndex].address?.length ?? 0)) {
            deduped[existingIndex] = place
        }
    }
    results.value = deduped
}

async function search() {
    if (!query.value.trim() || loading.value) return
    if (props.routeEntry && placeHint(query.value)) {
        error.value = placeHint(query.value)
        return
    }
    controller?.abort()
    const request = new AbortController()
    controller = request
    loading.value = true
    error.value = ''
    results.value = []
    try {
        const scopeCity = everywhere.value ? '' : props.cityCode || selectedCity.value
        appendResults(verifiedPlaces(query.value, scopeCity))
        if (scopeCity) {
            const word = query.value.trim().toLowerCase()
            const shortWord = word.startsWith((cities[scopeCity] || '').toLowerCase() + ' ')
                ? word.slice((cities[scopeCity] || '').length + 1).trim() : word
            const curatedMatches = catalogFor(scopeCity).filter(({ title, address }) => {
                const hay = (title + ' ' + (address ?? '')).toLowerCase()
                return hay.includes(word) || (shortWord.length >= 2 && hay.includes(shortWord))
            })
            appendResults(curatedMatches)
        }
        const scopeCenter = everywhere.value ? null : initialPoint()
        const collect = items => {
            if (!request.signal.aborted) appendResults(props.routeEntry && !everywhere.value
                ? items.filter(item => inCity(item, props.cityCode)) : items)
        }
        let result = await searchPlaces(query.value, request.signal, collect, null, scopeCenter, scopeCity || null)
        const prefix = (cities[props.cityCode] || '') + ' '
        if (!request.signal.aborted && !results.value.length && props.routeEntry && !everywhere.value && prefix.trim() && query.value.trim().startsWith(prefix)) {
            const short = query.value.trim().slice(prefix.length).trim()
            if (short.length >= 2 && !placeHint(short)) {
                const retry = await searchPlaces(short, request.signal, collect, null, scopeCenter, scopeCity || null)
                result = { incomplete: result.incomplete || retry.incomplete }
            }
        }
        if (request.signal.aborted) return
        if (!results.value.length && !result.incomplete) error.value = '위치가 확인된 장소가 없어요. 지도에서 직접 지정해 주세요.'
        if (result.incomplete && !results.value.length) error.value = '일부 장소를 찾지 못했어요. 도착한 결과에서 선택하거나 다시 검색해 주세요.'
    } catch (failure) {
        if (!request.signal.aborted && failure?.code !== 'ERR_CANCELED') error.value = '장소를 찾지 못했어요. 검색어를 바꿔 다시 시도해 주세요.'
    } finally {
        if (controller === request) loading.value = false
    }
}

async function loadNearby() {
    const center = initialPoint()
    if (!validPoint(center)) {
        error.value = '도시를 선택하거나 지도에서 직접 위치를 지정해 주세요.'
        return
    }
    if (loading.value) return
    controller?.abort()
    const request = new AbortController()
    controller = request
    loading.value = true
    error.value = ''
    results.value = []
    try {
        const items = await searchNearbyPlaces(center, category.value, request.signal)
        if (request.signal.aborted) return
        appendResults(items)
        if (!results.value.length) error.value = '주변 장소가 없어요. 유형을 바꾸거나 장소 이름으로 검색해 주세요.'
    } catch (failure) {
        if (!request.signal.aborted && failure?.code !== 'ERR_CANCELED') error.value = '주변 장소를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
    } finally {
        if (controller === request) loading.value = false
    }
}

function selectPlace(place) {
    if (!validPoint(place)) return
    const cleanTitle = displayPlaceTitle(place.title)
    place = { ...place, title: cleanTitle, address: displayPlaceAddress(place.address) }
    if (addressMode.value && mode.value === 'search') {
        place = { ...place, source: 'CUSTOM', externalId: crypto.randomUUID(),
            title: manualName.value.trim() || cleanTitle, address: query.value.trim(), category: manualCategory.value, kind: manualCategory.value }
    }
    emit('add', { ...place, cityCode: props.routeEntry && !inCity(place, props.cityCode) ? 'ETC' : props.cityCode || selectedCity.value || 'ETC' })
    close()
}

function addManualPlace() {
    if (!manualName.value.trim() || !validPoint(manualPoint.value)) return
    emit('add', {
        source: 'CUSTOM', externalId: crypto.randomUUID(), title: manualName.value.trim(),
        category: manualCategory.value, kind: manualCategory.value,
        lat: manualPoint.value.lat, lng: manualPoint.value.lng,
        address: manualAddress.value.trim() || '사용자가 지도에서 직접 지정한 위치',
        cityCode: props.routeEntry && !inCity(manualPoint.value, props.cityCode) ? 'ETC' : props.cityCode || selectedCity.value || 'ETC', photo: null,
    })
    close()
}

watch(() => props.open, async open => {
    if (!open) {
        destroyMap()
        return
    }
    everywhere.value = false
    const alias = props.routeEntry && placeHint(props.initialQuery)
    mode.value = props.startOnMap ? 'manual' : 'search'
    query.value = alias ? '' : props.initialQuery
    results.value = []
    error.value = ''
    selectedCity.value = props.cityCode || 'ETC'
    addressMode.value = false
    manualName.value = props.initialQuery
    manualCategory.value = /숙소|호텔/.test(manualName.value) ? 'STAY' : /약국|병원|클리닉|clinic/i.test(manualName.value) ? 'MEDICAL' : 'ATTRACTION'
    manualAddress.value = ''
    manualPoint.value = null
    await nextTick()
    input.value?.focus()
    if (props.open && mode.value === 'search' && query.value) void search()
    if (props.open && mode.value === 'manual' && !map) await initializeMap()
})
watch([mode, selectedCity, query, category, everywhere], ([value]) => {
    controller?.abort()
    loading.value = false
    results.value = []
    error.value = ''
    manualPoint.value = null
    if (value === 'manual') {
        if (addressMode.value) manualAddress.value = query.value
        void initializeMap()
    }
    else destroyMap()
})
onBeforeUnmount(() => { controller?.abort(); destroyMap() })
</script>

<template>
    <Teleport to="body">
        <div v-if="open" class="place-dialog-backdrop" @keydown.esc="close" @click.self="close">
            <section class="place-dialog" role="dialog" aria-modal="true" aria-labelledby="place-dialog-title">
                <header class="place-dialog-head">
                    <h3 id="place-dialog-title">{{ title || (cityCode ? `${cities[cityCode] || cityCode} 여행 장소 추가` : '후기를 남길 장소 추가') }}</h3>
                    <button type="button" aria-label="장소 추가 닫기" @click="close">닫기</button>
                </header>
                <label v-if="allowCitySelect" class="place-dialog-city">지역
                    <select v-model="selectedCity">
                        <option v-for="[value, label] in cityOptions" :key="value" :value="value">{{ label }}</option>
                    </select>
                </label>
                <div class="place-dialog-tabs" role="tablist" aria-label="장소 추가 방식">
                    <button v-for="[value, label] in [['search', '장소 검색'], ['nearby', '주변에서 찾기'], ['manual', '지도에서 직접 지정']]"
                            :key="value" type="button" role="tab" :aria-selected="mode === value"
                            :class="{ active: mode === value }" @click="mode = value">{{ label }}</button>
                </div>
                <div v-if="routeEntry && mode === 'search'" class="search-scope">
                    <strong>{{ everywhere ? '전체 지역' : (cities[cityCode] || '여행 도시') + ' 주변' }}</strong>
                    <label><input v-model="everywhere" type="checkbox"> 다른 지역도 검색</label>
                </div>
                <div v-if="mode === 'search'" class="mt-3">
                    <label><input v-model="addressMode" type="checkbox" @change="query = ''; results = []; error = ''"> 주소로 직접 추가</label>
                    <div v-if="addressMode" class="place-manual-fields mt-2">
                        <input v-model="manualName" aria-label="표시할 장소 이름" placeholder="장소 이름 (선택)" maxlength="180">
                        <select v-model="manualCategory" aria-label="장소 유형"><option v-for="[value,label] in categories" :key="value" :value="value">{{ label }}</option></select>
                    </div>
                    <p v-if="addressMode" class="text-sm">주소를 검색해 일치하는 위치를 선택하세요. 결과가 없으면 지도에서 핀을 찍어 추가할 수 있어요.</p>
                </div>
                <form v-if="mode === 'search'" class="place-dialog-search" @submit.prevent="search">
                    <input ref="input" v-model="query" maxlength="120" type="search" aria-label="추가할 장소 검색" :placeholder="addressMode ? '도로명과 번지 입력' : routeEntry ? '역 이름, 병원명 또는 주소' : '장소 이름이나 주소를 입력하세요'">
                    <button type="submit" :disabled="loading || !query.trim()">{{ loading ? '검색 중…' : '검색' }}</button>
                </form>
                <form v-else-if="mode === 'nearby'" class="place-dialog-search" @submit.prevent="loadNearby">
                    <select v-model="category" aria-label="주변 장소 유형">
                        <option v-for="[value, label] in categories" :key="value" :value="value">{{ label }}</option>
                    </select>
                    <button type="submit" :disabled="loading">{{ loading ? '불러오는 중…' : '주변 장소 찾기' }}</button>
                </form>
                <form v-else class="place-manual-form" @submit.prevent="addManualPlace">
                    <p>지도에서 위치를 눌러 핀을 놓으세요. 핀을 끌어 조정할 수 있어요.</p>
                    <div ref="mapContainer" class="place-manual-map" role="region" aria-label="직접 장소 위치 지정 지도"></div>
                    <div class="place-manual-fields">
                        <label>장소 이름<input v-model="manualName" maxlength="180" required placeholder="예를 들어 숙소 앞 편의점"></label>
                        <label>장소 유형<select v-model="manualCategory"><option v-for="[value, label] in categories" :key="value" :value="value">{{ label }}</option></select></label>
                    </div>
                    <label>주소 또는 위치 메모<input v-model="manualAddress" maxlength="255" placeholder="선택 입력"></label>
                    <p v-if="manualPoint" class="place-manual-coordinates">선택 좌표 {{ manualPoint.lat.toFixed(6) }}, {{ manualPoint.lng.toFixed(6) }}</p>
                    <button type="submit" :disabled="!manualName.trim() || !manualPoint">이 위치로 추가</button>
                </form>
                <p v-if="error" role="alert">{{ error }}</p>
                <p v-if="mode !== 'manual' && !loading && !results.length && !error" class="place-search-hint" role="status">{{ routeEntry ? '집이나 숙소의 정확한 주소가 없어도 돼요. 근처 역을 검색하거나 지도에서 위치를 찍어 주세요.' : '검색 결과에서 필요한 장소를 선택해 주세요.' }}</p>
                <ul v-if="results.length">
                    <li v-for="place in results" :key="place.source + ':' + (place.externalId ?? place.title)">
                        <div><strong>{{ displayPlaceTitle(place.title) }}</strong><small>{{ displayPlaceAddress(place.address) }}</small></div>
                        <button type="button" @click="selectPlace(place)">선택</button>
                    </li>
                </ul>
            </section>
        </div>
    </Teleport>
</template>

<style scoped>
.search-scope { display:flex; align-items:center; justify-content:space-between; gap:8px; margin-top:16px; font-size: var(--fs-control); color:#0f4c81; }
.search-scope label { display:flex; align-items:center; gap:6px; color:#475569; }
.place-dialog [role="alert"] { margin-top:12px; color:#92400e; font-size: var(--fs-control); }
.place-dialog-backdrop { position: fixed; z-index: 1200; inset: 0; display: grid; place-items: center; padding: 16px; background: rgb(15 23 42 / 45%); }
.place-dialog { width: min(100%, 680px); max-height: min(88dvh, 780px); overflow: auto; padding: 20px; border-radius: 16px; background: #FFFFFF; color: #0F172A; }
.place-dialog-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.place-dialog-head button, .place-dialog-search button, .place-dialog li button, .place-manual-form > button { padding: 8px 12px; border-radius: 8px; background: #0F4C81; color: #FFFFFF; font-weight: var(--fw-bold); }
.place-dialog-head button { background: transparent; color: #0F4C81; }
.place-dialog-city { display: grid; gap: 6px; margin-top: 16px; font-size: var(--fs-small); font-weight: var(--fw-bold); }
.place-dialog-city select, .place-dialog-search select, .place-manual-fields select { padding: 10px; border: 1px solid #CBD5E1; border-radius: 8px; background: #FFFFFF; }
.place-dialog-tabs { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 16px; border-bottom: 1px solid #E2E8F0; }
.place-dialog-tabs button { padding: 8px 12px; color: #475569; border-bottom: 2px solid transparent; font-weight: var(--fw-bold); }
.place-dialog-tabs button.active { color: #0F4C81; border-color: #0F4C81; }
.place-dialog-search { display: flex; gap: 8px; margin-top: 16px; }
.place-dialog-search input { min-width: 0; flex: 1; padding: 10px; border: 1px solid #CBD5E1; border-radius: 8px; }
.place-dialog-search select { flex: 1; }
.place-dialog ul { display: grid; gap: 8px; margin: 16px 0 0; padding: 0; list-style: none; }
.place-dialog li { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 12px 0; border-top: 1px solid #E2E8F0; }
.place-dialog li small { display: block; margin-top: 4px; color: #475569; overflow-wrap: anywhere; }
.place-search-hint { padding: 14px 4px 4px; color: #475569; font-size: var(--fs-control); line-height: 1.5; }
.place-manual-form { display: grid; gap: 12px; margin-top: 16px; }
.place-manual-form > p { color: #475569; font-size: var(--fs-small); }
.place-manual-map { width: 100%; height: 280px; border: 1px solid #CBD5E1; border-radius: 12px; background: #E2E8F0; }
.place-manual-fields { display: grid; grid-template-columns: 1fr 180px; gap: 12px; }
.place-manual-form label { display: grid; gap: 6px; font-size: var(--fs-small); font-weight: var(--fw-bold); }
.place-manual-form input, .place-manual-fields select { width: 100%; padding: 10px; border: 1px solid #CBD5E1; border-radius: 8px; }
.place-manual-form .place-manual-coordinates { margin: 0; font-variant-numeric: tabular-nums; }
.place-dialog-head button:disabled, .place-dialog-search button:disabled, .place-manual-form > button:disabled { opacity: .45; cursor: not-allowed; }
@media (max-width: 600px) { .place-dialog-search { flex-wrap: wrap; } .place-dialog-search button { width: 100%; } .place-manual-fields { grid-template-columns: 1fr; } .place-manual-map { height: 240px; } }
</style>