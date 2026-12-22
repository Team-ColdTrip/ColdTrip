<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { apiClient } from '../api/client.js'
import PlaceAddDialog from '../components/PlaceAddDialog.vue'
import { cities, hasCoordinates, maxStops } from './plan.js'
import { coolers, medicines } from './prototypeOptions.js'
import { parseQuickSetup, quickSetupSteps } from './quickSetup.js'
import { cityCenter } from './travelCities.js'
import { useExplorePlan } from './useExplorePlan.js'

const emit = defineEmits(['apply', 'reviewing'])
const draft = useExplorePlan()
const sentence = ref('')
const preview = ref(null)
const places = ref([])
const picking = ref(null)
const busy = ref(false)
const status = ref('')
const reasons = {
    PROVIDER_LIMIT: 'AI 서비스의 사용 한도에 도달했어요.',
    PROVIDER_AUTH: 'AI 서비스 인증에 실패했어요.',
    DISABLED: '이 서버에서는 AI가 꺼져 있어요.',
    BUSY: '분석 요청이 많아요. 잠시 후 다시 시도해 주세요.',
    EMPTY: 'AI가 분석 결과를 보내지 않았어요.',
    TIMEOUT: 'AI 응답 시간이 초과됐어요.',
}
const examples = ['오사카에 오젬픽 2개와 일반 보냉팩을 챙겨요', '파리에서 인슐린 3개를 수령해요']
const equipment = coolers.filter(item => item.id !== 'tumbler')
watch(() => busy.value || Boolean(preview.value), value => emit('reviewing', value))

// 여행 도시 중심에서 약 100km 이상 떨어진 경유지는 사용자가 동선을 다시 확인한다.
const distantStops = computed(() => {
    const center = cityCenter(preview.value?.city)
    if (!center) return []
    const lngScale = Math.cos(center.lat * Math.PI / 180)
    return places.value.filter(row => row.key === 'stop' && row.place
        && Math.hypot(row.place.lat - center.lat, (row.place.lng - center.lng) * lngScale) * 111 > 100)
})
let controller
onBeforeUnmount(() => controller?.abort())

const missing = computed(() => {
    if (!preview.value) return []
    const items = quickSetupSteps(preview.value).filter(item => !item.recognized)
    if (!preview.value.time) items.push({ label: '출발 시각', step: 1 })
    if (preview.value.opened === null) items.push({ label: '개봉 여부', step: 3 })
    return items.sort((a, b) => a.step - b.step)
})
const unresolved = computed(() => places.value.some(row => !hasCoordinates(row.place)))
const replacing = computed(() => preview.value?.city && preview.value.city !== draft.plan.cityCode
    && (draft.plan.origin || draft.plan.destination || draft.plan.waypoints.some(stop => stop.place)))

async function analyze() {
    if (busy.value || !sentence.value.trim()) return
    busy.value = true
    preview.value = null
    controller = new AbortController()
    let ai
    let reason
    try {
        const response = await apiClient.post('/quick-setup', { sentence: sentence.value.trim() },
            { signal: controller.signal, timeout: 12000 })
        ai = response.data?.data
        reason = response.data?.fallbackReason
    } catch (error) {
        if (error.code === 'ECONNABORTED') reason = 'TIMEOUT'
        if (controller.signal.aborted) return
    } finally {
        busy.value = false
    }
    status.value = ai ? 'AI가 읽은 조건을 확인해 주세요.'
        : (reasons[reason] ?? 'AI 분석을 완료하지 못했어요.') + ' 기본 규칙으로 분석했어요.'
    const result = parseQuickSetup(sentence.value, {
        cityCatalog: cities, medicineCatalog: medicines, coolerCatalog: equipment,
    }, ai ?? {})
    places.value = [
        { key: 'origin', label: '출발지', name: result.origin },
        ...result.stops.map(name => ({ key: 'stop', label: '경유지', name })),
        { key: 'destination', label: '도착지', name: result.destination },
    ].filter(row => row.name)
    preview.value = result
}

function choose(place) {
    if (picking.value && hasCoordinates(place)) picking.value.place = place
    picking.value = null
}

function apply() {
    if (unresolved.value) return
    const result = preview.value
    if (result.city) draft.setCity(result.city)
    if (result.time) draft.setDeparture(draft.plan.departureAt.slice(0, 10), result.time)
    if (result.mode) draft.setMode(result.mode)
    if (result.medicine) draft.plan.medicine = result.medicine
    if (result.quantity) draft.plan.quantity = result.quantity
    if (result.opened !== null) draft.plan.opened = result.opened
    if (result.cooler) draft.setCooler(result.cooler)
    const stops = []
    for (const { key, place } of places.value) {
        if (key === 'stop') stops.push({ id: ++draft.nextWaypointId, place, stayMinutes: 30 })
        else draft.plan[key] = place
    }
    if (stops.length) {
        draft.plan.waypoints = stops
        draft.plan.pickupId = null
    }
    const steps = new Set(missing.value.map(item => item.step))
    if (!draft.plan.origin || !draft.plan.destination) steps.add(1)
    emit('reviewing', false)
    preview.value = null
    sentence.value = ''
    emit('apply', [...steps, 5].sort())
}
</script>

<template>
    <section class="travel-panel travel-quick-form">
        <form @submit.prevent="analyze">
            <div class="travel-quick-head">
                <strong>한 문장으로 여행 조건 설정하기</strong>
                <div class="travel-examples">
                    <button v-for="example in examples" :key="example" type="button" :disabled="busy"
                            @click="sentence = example; preview = null">{{ example }}</button>
                </div>
            </div>
            <div class="travel-input-row">
                <textarea v-model="sentence" rows="2" maxlength="300" aria-label="한 문장 여행 조건" :disabled="busy"
                          placeholder="예: 부산 출발, 오사카 도착. 오젬픽 2개를 일반 보냉팩에 챙겨요."
                          @input="preview = null"></textarea>
                <button type="submit" class="travel-primary" :disabled="busy || !sentence.trim()">{{ busy ? '분석 중…' : 'AI로 분석' }}</button>
            </div>
            <p class="travel-caption">분석할 문장은 외부 AI에 전송돼요. 이름과 연락처 등 개인정보는 제외해 주세요.</p>
        </form>
        <form v-if="preview" class="review" @submit.prevent="apply">
            <strong role="status">{{ status }}</strong>
            <div class="fields">
                <label>여행 도시<select v-model="preview.city"><option :value="null">직접 선택</option><option v-for="(name, code) in cities" :key="code" :value="code">{{ name }}</option></select></label>
                <label>출발 시각<input v-model="preview.time" type="time"></label>
                <label>준비 방식<select v-model="preview.mode"><option :value="null">나중에 선택</option><option value="BRING_RETURN">지참</option><option value="PICKUP_RETURN">현지 수령</option></select></label>
                <label>약 종류<select v-model="preview.medicine"><option :value="null">나중에 선택</option><option v-for="item in medicines" :key="item.id" :value="item.id">{{ item.name }}</option></select></label>
                <label>수량 (개)<input v-model.number="preview.quantity" type="number" min="1" max="99" placeholder="나중에 선택"></label>
                <label>개봉 여부<select v-model="preview.opened"><option :value="null">나중에 선택</option><option :value="false">미개봉</option><option :value="true">개봉</option></select></label>
                <label>보냉 장비<select v-model="preview.cooler"><option :value="null">나중에 선택</option><option v-for="item in equipment" :key="item.id" :value="item.id">{{ item.name }}</option></select></label>
            </div>
            <p v-if="places.length" class="travel-caption">검색 결과나 지도에서 정확한 위치를 확인하세요. 제외한 장소는 적용되지 않아요.</p>
            <div v-for="(row, index) in places" :key="index" class="location">
                <span>{{ row.label }}</span>
                <strong>{{ row.place?.title || row.name }}</strong>
                <button type="button" @click="picking = row">{{ row.place ? '장소 변경' : '위치 확인' }}</button>
                <button type="button" :aria-label="row.name + ' 제외'" @click="places.splice(index, 1)">제외</button>
            </div>
            <p v-for="row in distantStops" :key="row.place.title" class="warning">
                {{ row.place.title }} 위치가 {{ cities[preview.city] }} 중심에서 100km 이상 떨어져 있어요. 경유지에 포함할지 확인해 주세요.
            </p>
            <p v-if="replacing" class="warning">여행 도시를 바꾸면 기존 동선이 초기화돼요.</p>
            <p v-else-if="places.some(row => row.key === 'stop')" class="warning">선택한 경유지로 기존 경유지 목록을 교체해요.</p>
            <p v-if="missing.length">추가로 확인할 항목 · {{ missing.map(item => item.label).join(' · ') }}</p>
            <div class="actions">
                <button type="button" class="travel-secondary" @click="preview = null">취소</button>
                <button class="travel-primary" :disabled="unresolved || places.filter(row => row.key === 'stop').length > maxStops">조건 적용하고 계속</button>
            </div>
        </form>
        <PlaceAddDialog :open="Boolean(picking)" :initial-query="picking?.name || ''"
                        :city-code="Object.keys(cities).find(code => cities[code] === picking?.name) || preview?.city || ''"
                        :title="(picking?.label || '') + ' 위치 확인'" @add="choose" @close="picking = null"/>
    </section>
</template>

<style scoped>
textarea { flex: 1; min-width: 0; resize: vertical; border: 1px solid #cbd5e1; padding: 12px; border-radius: 10px; background: #f8fafc; }
.travel-caption { margin-top: 8px; }
.review { display: grid; gap: 14px; border-top: 1px solid var(--travel-edge); margin-top: 18px; padding-top: 18px; }
.fields { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(220px, 100%), 1fr)); gap: 12px; }
.fields label { display: grid; min-width: 0; gap: 6px; font-weight: 600; }
.fields select, .fields input { width: 100%; font-weight: 400; }
.location, .actions { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; }
.location { padding: 6px 12px; background: #f1f5f9; border-radius: 8px; }
.location strong { flex: 1; overflow-wrap: anywhere; }
.location button { padding-block: 9px; color: #0f4c81; text-decoration: underline; }
.warning { color: #92400e; }
.actions { justify-content: flex-end; }
@media (max-width: 640px) { textarea { flex-basis: 100%; } .travel-input-row { flex-wrap: wrap; } }
</style>
