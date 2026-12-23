<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { searchPlaces } from '../api/places.js'
import { displayPlaceAddress, displayPlaceTitle, findRoutePlaces, placeHint } from './routeCandidates.js'
import { apiClient } from '../api/client.js'
import PlaceAddDialog from '../components/PlaceAddDialog.vue'
import { cities, hasCoordinates, maxStops } from './plan.js'
import { catalogFor, coolers, medicines } from './prototypeOptions.js'
import { parseQuickSetup, nextField, nextQuestion, mergeTurn, describeTrip } from './quickSetup.js'
import { cityCenter } from './travelCities.js'
import { useExplorePlan } from './useExplorePlan.js'

const emit = defineEmits(['apply', 'reviewing', 'manual'])
const draft = useExplorePlan()
const sentence = ref('')
const preview = ref(null)
const places = ref([])
const picking = ref(null)
const pinMode = ref(false)
function pick(row, map) {
    pinMode.value = map
    picking.value = row
}
const busy = ref(false)
const status = ref('')
const reasons = {
    PROVIDER_LIMIT: 'AI 서비스의 사용 한도에 도달했어요.',
    PROVIDER_AUTH: 'AI 서비스 인증에 실패했어요.',
    DISABLED: '지금은 AI 자동 분석을 사용할 수 없어요.',
    BUSY: '분석 요청이 많아요. 잠시 후 다시 시도해 주세요.',
    EMPTY: 'AI가 분석 결과를 보내지 않았어요.',
    TIMEOUT: 'AI 응답 시간이 초과됐어요.',
}
const examples = ['오사카 난바역에서 오전 11시에 출발해 오사카성까지 직행해요', '후쿠오카 하카타역에서 캐널시티 하카타를 거쳐 오호리 공원으로 가요']
const equipment = coolers
const input = ref(null)
const pendingEndpoint = computed(() => {
    if (!preview.value) return null
    const key = nextField(preview.value)
    if (key !== 'origin' && key !== 'destination') return null
    return { key, name: '', label: key === 'origin' ? '출발지' : '도착지' }
})
const question = computed(() => preview.value ? nextQuestion(preview.value) : '')
const summary = computed(() => {
    if (!preview.value) return ''
    const plan = { ...preview.value, stops: [] }
    for (const row of places.value) {
        const name = displayPlaceTitle(row.place?.title || row.name)
        if (row.key === 'stop') {
            plan.stops.push(name)
            if (preview.value.pickup === row.name) plan.pickup = name
        }
        else plan[row.key] = name
    }
    return describeTrip(plan)
})
const remaining = computed(() => {
    const p = preview.value
    if (!p) return ''
    const gaps = []
    if (!p.city) gaps.push('어느 도시를 여행할지')
    if (!p.origin || !p.destination || !p.routeKnown) gaps.push('어떤 길로 이동할지')
    if (!p.time) gaps.push('언제 출발할지')
    if (!p.mode) gaps.push('약을 어떻게 준비할지')
    if (!p.medicine || !p.quantity) gaps.push(!p.medicine && !p.quantity ? '어떤 약을 몇 개 챙길지' : !p.medicine ? '어떤 약을 챙길지' : '몇 개 챙길지')
    if (p.opened == null) gaps.push('이미 개봉한 약인지')
    if (!p.cooler) gaps.push('어떻게 보냉할지')
    if (gaps.length < 2) return ''
    return '아직 ' + gaps.slice(0, 2).join(', ') + ' 확인이 필요해요.' +
        (gaps.length > 2 ? ' 나머지는 이어서 여쭤볼게요.' : '')
})
function reset() {
    preview.value = null
    places.value = []
    sentence.value = ''
    status.value = ''
}
function removePlace(index) {
    const row = places.value[index]
    places.value.splice(index, 1)
    const p = preview.value
    if (row.key !== 'stop') p[row.key] = null
    else {
        p.stops = places.value.filter(item => item.key === 'stop').map(item => item.name)
        if (p.pickup === row.name) p.pickup = null
        if (!p.stops.length) p.routeKnown = true
    }
}
watch(() => busy.value || Boolean(preview.value), value => emit('reviewing', value))

// 여행 도시 중심에서 약 100km 이상 떨어진 경유지는 사용자가 동선을 다시 확인한다.
const distantPlaces = computed(() => {
    const center = cityCenter(preview.value?.city)
    if (!center) return []
    const lngScale = Math.cos(center.lat * Math.PI / 180)
    return places.value.filter(row => row.place
        && Math.hypot(row.place.lat - center.lat, (row.place.lng - center.lng) * lngScale) * 111 > 100)
})
let controller
onBeforeUnmount(() => controller?.abort())

const unresolved = computed(() => places.value.some(row => !hasCoordinates(row.place)))
const searching = computed(() => places.value.some(row => row.loading))
watch([question, places], ([pending, rows], old, onCleanup) => {
    if (!preview.value || pending || !rows.length) return
    const request = new AbortController()
    onCleanup(() => request.abort())
    const city = preview.value.city
    void findRoutePlaces(rows, city, catalogFor(city), searchPlaces, request.signal)
}, { flush: 'post' })
const replacing = computed(() => preview.value?.city && preview.value.city !== draft.plan.cityCode
    && (draft.plan.origin || draft.plan.destination || draft.plan.waypoints.some(stop => stop.place)))

async function analyze() {
    if (busy.value || !sentence.value.trim()) return
    busy.value = true
    const answer = sentence.value.trim()
    const field = preview.value ? nextField(preview.value) : ''
    const prompt = question.value
    const text = prompt ? '직전 질문: ' + prompt + '\n답변: ' + answer : answer
    controller = new AbortController()
    let ai
    let reason
    try {
        const response = await apiClient.post('/quick-setup', { sentence: text },
            { signal: controller.signal, timeout: 12000 })
        ai = response.data?.data
        reason = response.data?.fallbackReason
    } catch (error) {
        if (error.code === 'ECONNABORTED') reason = 'TIMEOUT'
        if (controller.signal.aborted) return
    } finally {
        busy.value = false
    }
    status.value = ai ? ''
        : (reasons[reason] ?? 'AI 분석을 완료하지 못했어요.') + ' 기본 규칙으로 분석했어요.'
    const patch = parseQuickSetup(answer, {
        cityCatalog: cities, medicineCatalog: medicines, coolerCatalog: equipment,
    }, ai ?? {})
    const previous = preview.value
    const pickup = previous?.stops.find(name => name === answer)
    if (pickup && field === 'pickup') {
        previous.pickup = pickup
        sentence.value = ''
        await nextTick()
        input.value?.focus()
        return
    }
    if (!ai && field === 'pickupStop' && !placeHint(answer) && !patch.time && !answer.includes('출발지') && !patch.stops.length && !patch.destination && !patch.origin && answer.length <= 80 && !/직행|없어/.test(answer)) {
        patch.stops = [answer]
    }
    if (!ai && !placeHint(answer) && answer.length <= 80 && !Object.values(patch).some(value => Array.isArray(value) ? value.length : value != null)) {
        if (field === 'origin') patch.origin = answer
        if (field === 'destination') patch.destination = answer
        if (field === 'stops') patch.stops = answer.split(/[,→]/).map(item => item.trim()).filter(item => !placeHint(item))
    }
    const result = mergeTurn(previous, patch, answer)
    const old = previous?.city && previous.city !== result.city ? [] : [...places.value]
    places.value = [
        { key: 'origin', label: '출발지', name: result.origin },
        ...result.stops.map(name => ({ key: 'stop', label: '경유지', name })),
        { key: 'destination', label: '도착지', name: result.destination },
    ].filter(row => row.name).map(row => {
        const i = old.findIndex(item => item.key === row.key && item.name === row.name)
        return i < 0 ? row : old.splice(i, 1)[0]
    })
    preview.value = result
    sentence.value = ''
    await nextTick()
    input.value?.focus()
}

function choose(place) {
    const row = picking.value
    if (row && hasCoordinates(place)) {
        row.place = place
        if (!row.name) {
            row.name = place.title
            preview.value[row.key] = place.title
            if (row.key === 'origin') places.value.unshift(row)
            else places.value.push(row)
        }
    }
    picking.value = null
}

function apply(partial = false, editRoute = false) {
    if (busy.value || (!partial && (unresolved.value || question.value || sentence.value.trim()))) return
    const result = preview.value
    if (result.city) draft.setCity(result.city)
    if (result.time) draft.setDeparture(draft.plan.departureAt.slice(0, 10), result.time)
    if (result.mode) draft.setMode(result.mode)
    if (!partial || result.receivedAtStart) draft.plan.carriedMinutes = 0
    if (!partial) draft.plan.includeFlight = false
    if (result.medicine) draft.plan.medicine = result.medicine
    if (result.quantity) draft.plan.quantity = result.quantity
    if (result.opened != null) draft.plan.opened = result.opened
    if (result.cooler) draft.setCooler(result.cooler)
    const stops = []
    for (const { key, place } of places.value) {
        if (!place) continue
        if (key === 'stop') stops.push({ id: ++draft.nextWaypointId, place, stayMinutes: 30 })
        else draft.plan[key] = place
    }
    if (result.routeKnown && !places.value.some(row => row.key === 'stop' && !row.place)) {
        draft.plan.waypoints = stops
        draft.plan.pickupId = result.mode === 'PICKUP_RETURN' ? stops[result.stops.indexOf(result.pickup)]?.id ?? null : null
    }
    emit('reviewing', false)
    reset()
    if (partial) emit('manual')
    else emit('apply', editRoute ? [5, 'edit'] : [5])
}
</script>

<template>
    <section class="travel-panel travel-quick-form">

        <form @submit.prevent="analyze">
            <div class="travel-quick-head">
                <strong>{{ preview ? '함께 정리한 여행 계획' : 'AI와 한 번에 설정하기' }}</strong>
                <div v-if="preview" class="flex flex-wrap items-center gap-3">
                    <button type="button" class="restart" :disabled="busy" @click="reset">처음부터 다시</button>
                    <button type="button" class="restart" :disabled="busy" @click="apply(true)">확인한 조건으로 직접 설정하기</button>
                </div>
            </div>
            <div v-if="preview" class="conversation" aria-live="polite">
                <p v-if="status" class="travel-caption">{{ status }}</p>
                <p>{{ summary }} {{ remaining }}</p>
                <strong v-if="question">{{ question }}</strong>
                <strong v-else>{{ searching ? '장소 이름으로 위치를 찾고 있어요…' : unresolved ? '위치가 모호한 곳만 아래에서 선택해 주세요.' : '찾은 장소와 주소가 맞으면 한 번에 적용하세요.' }}</strong>
            </div>
            <div v-if="pendingEndpoint" class="endpoint-shortcuts">
                <button type="button" @click="pick(pendingEndpoint, false)">{{ pendingEndpoint.label }} 검색</button>
                <button type="button" @click="pick(pendingEndpoint, true)">지도에서 지정</button>
            </div>
            <div v-if="!preview" class="travel-examples">
                <button v-for="example in examples" :key="example" type="button" :disabled="busy"
                        @click="sentence = example; input?.focus()">{{ example }}</button>
            </div>
            <div class="travel-input-row">
                <textarea ref="input" v-model="sentence" rows="2" maxlength="300" :aria-label="question || '여행 조건 입력'" :disabled="busy"
                          :placeholder="preview ? '답을 적거나 앞서 말한 내용을 수정하세요.' : '예: 후쿠오카 하카타역에서 오전 9시에 출발해 캐널시티 하카타를 거쳐 오호리 공원까지 가요.'"
                          @keydown.enter.exact="!$event.isComposing && ($event.preventDefault(), analyze())"></textarea>
                <button type="submit" class="travel-primary" :disabled="busy || !sentence.trim()">{{ busy ? '조건 정리 중…' : preview ? '보내기' : '한 번에 설정' }}</button>
            </div>
            <p class="travel-caption">질문과 답변은 외부 AI에, 장소명은 검색 서비스에 보내요. 집 주소 대신 가까운 역을 적어 주세요.</p>
        </form>
        <form v-if="preview && !question && !busy" class="review" @submit.prevent="apply()">
            <p class="travel-caption">출발 날짜는 {{ draft.plan.departureAt.slice(0, 10) }}입니다. {{ preview.stops.length ? '경유지마다 30분씩 머무는 일정으로 잡았어요.' : '' }}</p>
            <div v-for="(row, index) in places" :key="index" class="location" :class="{ pending: !row.place }">
                <span>{{ row.label }}<br>{{ row.place ? '✓ 선택 완료' : row.loading ? '검색 중' : '선택 필요' }}</span>
                <div class="place-copy">
                    <strong>{{ displayPlaceTitle(row.place?.title || row.name) }}</strong>
                    <small v-if="row.place">{{ row.place.address ? displayPlaceAddress(row.place.address) : [row.place.lat, row.place.lng].join(', ') }}</small>
                    <small v-else-if="placeHint(row.name)">{{ placeHint(row.name) }}</small>
                    <small v-else-if="row.loading" role="status">주소를 찾고 있어요…</small>
                    <small v-else-if="!row.candidates?.length">검색 결과가 없어요. 이름이나 지도에서 위치를 확인해 주세요.</small>
                    <template v-else>
                        <button v-for="(item, n) in row.candidates" :key="n" type="button" class="candidate"
                                @click="row.place = { ...item.place, title: displayPlaceTitle(item.place.title), address: displayPlaceAddress(item.place.address), cityCode: preview.city }">
                            이 위치 선택 · {{ displayPlaceTitle(item.place.title) }}
                            <small>{{ item.place.address ? displayPlaceAddress(item.place.address) : [item.place.lat, item.place.lng].join(', ') }}</small>
                        </button>
                    </template>
                </div>
                <button type="button" @click="pick(row, false)">{{ row.place ? '변경' : '검색' }}</button>
                <button type="button" @click="pick(row, true)">지도 지정</button>
                <button v-if="row.key === 'stop'" type="button" :aria-label="row.name + ' 제외'" @click="removePlace(index)">제외</button>
            </div>
            <p v-for="row in distantPlaces" :key="row.key + row.name" class="warning">
                {{ row.place.title }} 위치가 {{ cities[preview.city] }} 중심에서 100km 이상 떨어져 있어요. 이동 경로와 여행 도시가 맞는지 확인해 주세요.
            </p>
            <p v-if="replacing" class="warning">여행 도시를 바꾸면 기존 동선이 초기화돼요.</p>
            <p v-else-if="draft.plan.waypoints.some(stop => stop.place) && places.some(row => row.key === 'stop')" class="warning">선택한 경유지로 기존 경유지 목록을 교체해요.</p>
            <p v-if="sentence.trim()" class="warning draft-input-warning" role="status">
                <span>작성 중인 내용을 보내거나 지우면 적용할 수 있어요.</span>
                <button type="button" class="clear-draft-btn" @click="sentence = ''">입력 지우기</button>
            </p>
            <p v-else-if="places.filter(row => row.key === 'stop').length > maxStops" role="status" class="warning">경유지는 최대 {{ maxStops }}곳까지 넣을 수 있어요. 제외 버튼을 눌러 줄여 주세요.</p>
            <p v-else-if="unresolved && !searching" role="status" class="warning">{{ places.filter(row => !row.place).map(row => row.label + ' ‘' + row.name + '’').join(', ') }} 위치를 선택해 주세요.</p>
            <div class="actions">
                <button type="button" class="restart" :disabled="unresolved || !!sentence.trim()" @click="apply(false, true)">지도에서 시간·항공편 조정</button>
                <button class="travel-primary" :disabled="busy || !!sentence.trim() || unresolved || places.filter(row => row.key === 'stop').length > maxStops">{{ searching ? '위치 검색 중…' : '동선 확정하고 리포트 보기' }}</button>
            </div>
        </form>
        <PlaceAddDialog route-entry :start-on-map="pinMode" :open="Boolean(picking)" :center="cityCenter(preview?.city)" :initial-query="picking?.name || ''"
                        :city-code="Object.keys(cities).find(code => cities[code] === picking?.name) || preview?.city || ''"
                        :title="(picking?.label || '') + ' 위치 확인'" @add="choose" @close="picking = null"/>
    </section>
</template>

<style scoped>
.endpoint-shortcuts { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.endpoint-shortcuts button { padding: 9px 14px; border: 1px solid #b7cde3; color: #0f4c81; border-radius: 9px; font-weight: 700; }
textarea { flex: 1; min-width: 0; resize: vertical; border: 1px solid #cbd5e1; padding: 12px; border-radius: 10px; background: #f8fafc; }
.travel-caption { margin-top: 8px; }
.review { display: grid; gap: 14px; border-top: 1px solid var(--travel-edge); margin-top: 18px; padding-top: 18px; }
.conversation { margin-top: 14px; border-left: 3px solid #1965be; padding: 2px 16px; line-height: 1.8; overflow-wrap: anywhere; word-break: keep-all; }
.conversation strong { display: block; margin-top: 8px; color: #094d98; }
.restart { color: #475569; text-decoration: underline; padding: 8px 0; }
.travel-examples { margin-top: 10px; }
textarea:focus-visible { outline: 2px solid #1965be; outline-offset: 2px; }
.location, .actions { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; }
.location { padding: 12px; background: #f5f8fb; border-radius: 12px; gap: 10px; }
.location.pending { background: #fff8ed; box-shadow: inset 0 0 0 2px #db8c32; }
.location.pending > span { color: #92400e; }
.location.pending .candidate { background: white; border: 1px solid #db8c32; padding: 10px; margin-top: 6px; border-radius: 8px; font-weight: 700; }
.location > span { color: #0f4c81; font-size: 12px; font-weight: 700; }
.location > button { font-weight: 650; min-height: 40px; }
@media (max-width: 560px) { .location .place-copy { flex-basis: calc(100% - 58px); } .location { justify-content: flex-end; } }
.place-copy { flex: 1 1 180px; overflow-wrap: anywhere; }
.place-copy small { display: block; color: #475569; font-size: 12px; line-height: 1.6; }
.location .candidate { width: 100%; text-align: left; text-decoration: none; border-top: 1px solid #cbd5e1; }
.candidate:hover { background: white; }
.location button { padding-block: 9px; color: #0f4c81; text-decoration: underline; }
.warning { color: #92400e; }
.draft-input-warning { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.clear-draft-btn { padding: 3px 9px; border: 1px solid #d97706; border-radius: 6px; background: #fffbeb; color: #92400e; font-size: 12px; font-weight: 700; }
.clear-draft-btn:hover { background: #fef3c7; }
.actions { justify-content: flex-end; }
@media (max-width: 640px) { textarea { flex-basis: 100%; } .travel-input-row { flex-wrap: wrap; } }
</style>
