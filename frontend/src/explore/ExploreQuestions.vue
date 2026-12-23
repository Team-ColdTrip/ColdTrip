<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { cities, maxTripMinutes } from './plan.js'
import { customCooler } from './coolers.js'
import { cityCards, coolers, medicines } from './prototypeOptions.js'
import { useExplorePlan } from './useExplorePlan.js'
import { loadCityWeather } from '../api/places.js'
import { displayPlaceAddress, displayPlaceTitle } from './routeCandidates.js'
import QuickSetup from './QuickSetup.vue'
import PlaceAddDialog from '../components/PlaceAddDialog.vue'

const props = defineProps({
    step: { type: Number, required: true },
    highlightMissing: Boolean,
    startEndpoint: { type: String, default: '' },
})
const emit = defineEmits(['quick-setup', 'reviewing', 'manual'])
const reviewing = ref(false)
const manual = ref(false)
const pinMode = ref(false)
function reverseTrip() {
    const plan = draft.plan
    const origin = plan.origin
    plan.origin = plan.destination
    plan.destination = origin
    plan.waypoints.reverse()
}
function chooseMode(value) {
    manual.value = value
    emit('manual', value)
}

const draft = useExplorePlan()
watch(() => props.step, step => {
    if (step === 1) chooseMode(manual.value || Boolean(draft.plan.origin || draft.plan.destination))
}, { immediate: true })
onMounted(async () => {
    if (props.step !== 1 || !['origin', 'destination'].includes(props.startEndpoint)) return
    chooseMode(true)
    await nextTick()
    openEndpoint(props.startEndpoint, true)
})
const timeOptions = ['08:00', '11:00', '13:00', '16:00']
const weatherByCity = ref({})
const weatherFailed = ref(false)
const endpointDialogOpen = ref(false)
const endpointTarget = ref('origin')
const endpointOptions = [
    { key: 'origin', label: '출발지', emptyTitle: '출발지 선택', detail: '집 근처 역, 병원, 숙소 등' },
    { key: 'destination', label: '도착지', emptyTitle: '도착지 선택', detail: '호텔, 집 근처 역 등' },
]
let weatherSequence = 0
let weatherController
const date = computed(() => draft.plan.departureAt.slice(0, 10))
const time = computed(() => draft.plan.departureAt.slice(11, 16))
const formatTemp = value => Number.isFinite(value) ? value.toFixed(1) : '—'
const customPackMinutes = computed({
    get: () => draft.plan.cooler === customCooler.id ? draft.plan.packMinutes : (draft.plan.customPackMinutes ?? 240),
    set: value => {
        if (draft.plan.cooler !== customCooler.id) draft.setCooler(customCooler.id)
        draft.plan.packMinutes = value
    },
})
const customPackC = computed({
    get: () => draft.plan.cooler === customCooler.id ? draft.plan.packC : (draft.plan.customPackC ?? 0),
    set: value => {
        if (draft.plan.cooler !== customCooler.id) draft.setCooler(customCooler.id)
        draft.plan.packC = value
    },
})
const modeOptions = [
    { id: 'BRING_RETURN', photo: 'bring', photoAlt: '약 파우치를 넣은 여행 가방', title: '출발할 때부터 약을 들고 가요', description: '병원에서 약을 받고 바로 출발하는 경우도 여기에 해당해요.' },
    { id: 'PICKUP_RETURN', photo: 'pickup', photoAlt: '약국에서 약 봉투를 건네는 모습', title: '이동 중에 약을 받아요', description: '현지에서 약을 받는 경유지를 지정하고 수령 후부터 도착지까지의 보냉 시간을 확인해요.' },
]
const coolerChoices = [...coolers.filter(option => option.id !== 'tumbler'), customCooler]
const medicinePhotoAlts = {
    tirzepatide: '보라색 뚜껑이 달린 주사펜 예시',
    semaglutide: '파란색 뚜껑이 달린 주사펜 예시',
    insulin: '인슐린 주사펜과 약병 예시',
    other: '냉장 주사제 약병과 포장 예시',
}
const coolerPhotoAlts = {
    none: '단열재가 없는 천 가방',
    ice: '보냉백 옆에 놓인 아이스팩',
    medical: '지퍼형 의료용 파우치와 젤 냉매',
    custom: '냉매 팩과 온도계, 타이머',
}
const quantityLimits = { min: 1, max: 99 }

async function loadWeather() {
    const sequence = ++weatherSequence
    weatherController?.abort()
    weatherController = new AbortController()
    const targetDate = date.value
    weatherFailed.value = false
    const entries = await Promise.allSettled(Object.keys(cityCards).map(async code => {
        const weather = await loadCityWeather(code, targetDate, weatherController.signal)
        return [code, weather]
    }))
    if (sequence !== weatherSequence) return
    const next = {}
    for (const entry of entries) {
        if (entry.status === 'fulfilled') next[entry.value[0]] = entry.value[1]
    }
    weatherByCity.value = next
    weatherFailed.value = entries.some(entry => entry.status === 'rejected')
}

watch(date, loadWeather, { immediate: true })
onBeforeUnmount(() => { weatherSequence++; weatherController?.abort() })

function changeQuantity(by) {
    draft.plan.quantity = Math.min(quantityLimits.max, Math.max(quantityLimits.min, draft.plan.quantity + by))
}

function openEndpoint(target, pin = false) {
    pinMode.value = pin
    endpointTarget.value = target
    endpointDialogOpen.value = true
}

function selectEndpoint(place) {
    draft.plan[endpointTarget.value] = place
    endpointDialogOpen.value = false
}

</script>

<template>
    <div v-if="step === 1" class="travel-question">
        <div v-if="!reviewing" class="entry-switch" role="group" aria-label="여행 조건 입력 방식">
            <button type="button" :aria-pressed="!manual" @click="chooseMode(false)">AI와 대화하기</button>
            <button type="button" :aria-pressed="manual" @click="chooseMode(true)">직접 설정하기</button>
        </div>
        <QuickSetup v-show="!manual" @manual="chooseMode(true)" @reviewing="reviewing = $event; emit('reviewing', $event)" @apply="emit('quick-setup', $event)" />

        <div v-if="manual" class="manual-trip">
            <section v-if="draft.aiImported" class="travel-panel travel-ai-saved" aria-labelledby="ai-saved-title">
                <div class="travel-ai-saved-head">
                    <div class="travel-ai-saved-title">
                        <span class="travel-ai-saved-badge">✓ 저장됨</span>
                        <strong id="ai-saved-title">AI가 확인한 조건을 불러왔어요</strong>
                    </div>
                    <button type="button" class="travel-ai-saved-clear" @click="draft.clearAiImported()">표시 지우기</button>
                </div>
                <p>{{ draft.aiImported.summary }}</p>
                <div v-if="draft.aiImported.fields?.length" class="travel-ai-saved-fields" aria-label="저장된 조건">
                    <span v-for="field in draft.aiImported.fields" :key="field.label">{{ field.label }} · {{ field.value }}</span>
                </div>
                <div class="travel-ai-saved-actions">
                    <button type="button" @click="chooseMode(false)">AI 대화로 돌아가기</button>
                </div>
            </section>
            <section class="travel-panel manual-city">
            <h2>어느 도시의 기온을 기준으로 할까요?</h2>
            <p class="travel-caption">선택한 도시의 현지 시간과 예상 기온으로 계산해요.</p>
            <div class="travel-city-grid">
                <button v-for="(card, code) in cityCards" :key="code" type="button" class="travel-card travel-city-card"
                        :aria-pressed="draft.plan.cityCode === code" @click="draft.setCity(code)">
                    <img v-if="card.image" :src="card.image" :alt="cities[code] + ' 전경'">
                    <div v-else class="travel-city-placeholder" aria-hidden="true">{{ cities[code] }}</div>
                    <span v-if="draft.plan.cityCode === code" class="travel-choice-check" aria-hidden="true">✓</span>
                    <span class="travel-city-meta">
                        <span><strong>{{ cities[code] }}</strong><small>{{ card.country }}</small></span>
                        <span v-if="weatherByCity[code]" class="travel-weather" :title="weatherByCity[code].degradedMode ? '외부 조회 실패로 대체 기온 사용' : '현지 최고 예보'">☀ {{ formatTemp(weatherByCity[code].temperatureCelsius) }}℃<small v-if="weatherByCity[code].degradedMode"> 대체</small></span>
                        <span v-else class="travel-weather">날씨 확인 중</span>
                    </span>
                </button>
            </div>

            <p class="travel-caption">{{ weatherFailed ? '일부 도시의 기온을 불러오지 못했어요.' : '대체로 표시된 기온은 예보가 없을 때 쓰는 추정값이에요.' }}</p>
            </section>
            <section class="travel-panel travel-time">
                <div class="travel-quick-head">
                    <div><strong>언제 출발하세요?</strong><p class="travel-caption">{{ cities[draft.plan.cityCode] }} 현지 시각 기준</p></div>
                    <label>출발 날짜 <input type="date" :value="date" @change="draft.setDeparture($event.target.value, time)"></label>
                </div>
                <div class="travel-time-options">
                    <button v-for="value in timeOptions" :key="value" type="button" class="travel-card"
                            :aria-pressed="time === value" @click="draft.setDeparture(date, value)">{{ value }}</button>
                    <label>직접 선택 <input type="time" :value="time" @change="draft.setDeparture(date, $event.target.value)"></label>
                </div>
            </section>
            <section class="travel-panel travel-endpoints" aria-labelledby="travel-endpoints-title">
                <div class="travel-quick-head">
                    <h2 id="travel-endpoints-title">약을 들고 이동할 구간</h2>
                    <button type="button" class="swap-route" :disabled="!draft.plan.origin && !draft.plan.destination"
                            @click="reverseTrip">⇅ 방향 바꾸기</button>
                </div>
                <p class="travel-caption">출발할 곳과 약을 다시 보관할 곳을 골라 주세요. 경유지는 지도 단계에서 추가할 수 있어요.</p>
                <div class="travel-endpoint-grid">
                    <div v-for="endpoint in endpointOptions" :key="endpoint.key" class="endpoint-row">
                    <button type="button"
                            class="travel-card travel-endpoint-choice"
                            :class="{ selected: draft.plan[endpoint.key], missing: props.highlightMissing && !draft.plan[endpoint.key] }"
                            :aria-label="endpoint.label + (draft.plan[endpoint.key] ? ' 변경: ' + displayPlaceTitle(draft.plan[endpoint.key].title) : ' 선택')"
                            @click="openEndpoint(endpoint.key)">
                        <span class="travel-endpoint-label">{{ endpoint.label }}</span>
                        <span v-if="draft.plan[endpoint.key]" class="travel-choice-check travel-choice-check-inline" aria-hidden="true">✓</span>
                        <strong>{{ draft.plan[endpoint.key] ? displayPlaceTitle(draft.plan[endpoint.key].title) : endpoint.emptyTitle }}</strong>
                        <small>{{ draft.plan[endpoint.key]?.address ? displayPlaceAddress(draft.plan[endpoint.key].address) : endpoint.detail }}</small>
                        <span class="travel-endpoint-action">{{ draft.plan[endpoint.key] ? '변경' : '검색' }}</span>
                    </button>
                    <div class="endpoint-actions">
                        <button type="button" class="pin-action" :aria-label="endpoint.label + ' 지도에서 지정'" @click="openEndpoint(endpoint.key, true)">
                            <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><path d="M20 10c0 5-8 12-8 12S4 15 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="3"/></svg>
                            지도
                        </button>
                        <button v-if="draft.plan[endpoint.key]" type="button" class="endpoint-clear"
                                :aria-label="endpoint.label + ' 지우기'" @click="draft.plan[endpoint.key] = null">지우기</button>
                    </div>
                    </div>
                </div>
            </section>
        </div>
    </div>

    <div v-else-if="step === 2" class="travel-question travel-mode-grid">
        <button v-for="option in modeOptions" :key="option.id" type="button" class="travel-card travel-mode-card"
                :aria-pressed="draft.plan.mode === option.id" @click="draft.setMode(option.id)">
            <div class="travel-option-media">
                <img class="travel-option-photo" :src="`/images/explore/${option.photo}.webp`" :alt="option.photoAlt"
                     width="388" height="388" loading="lazy">
                <span v-if="draft.plan.mode === option.id" class="travel-choice-check" aria-hidden="true">✓</span>
            </div>
            <div class="travel-option-copy">
                <strong>{{ option.title }}</strong>
                <span>{{ option.description }}</span>
            </div>
        </button>
    </div>

    <div v-else-if="step === 3" class="travel-question">
        <div class="travel-choice-grid">
            <button v-for="medicine in medicines" :key="medicine.id" type="button" class="travel-card travel-med-card"
                    :aria-pressed="draft.plan.medicine === medicine.id" @click="draft.plan.medicine = medicine.id">
                <div class="travel-option-media">
                    <img class="travel-option-photo" :src="`/images/explore/${medicine.id}.webp`" :alt="medicinePhotoAlts[medicine.id]"
                         width="388" height="388" loading="lazy">
                    <span v-if="draft.plan.medicine === medicine.id" class="travel-choice-check" aria-hidden="true">✓</span>
                </div>
                <div class="travel-option-copy">
                    <strong>{{ medicine.name }}</strong>
                    <span>{{ medicine.detail }}</span>
                </div>
            </button>
        </div>
        <section class="travel-panel travel-medicine-options">
            <fieldset>
                <legend>약 개봉 여부</legend>
                <div class="travel-segment">
                    <button type="button" :aria-pressed="!draft.plan.opened" @click="draft.plan.opened = false">아직 안 뜯은 새 약</button>
                    <button type="button" :aria-pressed="draft.plan.opened" @click="draft.plan.opened = true">이미 쓰던 약 (개봉)</button>
                </div>
            </fieldset>
            <fieldset>
                <legend>가져갈 수량</legend>
                <div class="travel-counter">
                    <button type="button" aria-label="수량 줄이기" :disabled="draft.plan.quantity <= quantityLimits.min" @click="changeQuantity(-1)">−</button>
                    <strong>{{ draft.plan.quantity }}개</strong>
                    <button type="button" aria-label="수량 늘리기" :disabled="draft.plan.quantity >= quantityLimits.max" @click="changeQuantity(1)">+</button>
                </div>
            </fieldset>
        </section>
        <p class="travel-caption">약 정보는 여행 계획에 표시합니다. 시뮬레이션은 제품별 보관 지침 대신 설정한 2~8°C 모형을 기준으로 계산합니다.</p>
    </div>

    <div v-else class="travel-question travel-choice-grid travel-cooler-grid">
        <article v-for="option in coolerChoices" :key="option.id" class="travel-card travel-cooler-option"
                 :class="{ 'travel-cooler-option-selected': draft.plan.cooler === option.id }">
            <button type="button" class="travel-cooler-select-surface" :aria-label="option.name + ' 선택'"
                    :aria-pressed="draft.plan.cooler === option.id"
                    :aria-controls="option.id === customCooler.id ? 'travel-custom-cooling' : undefined"
                    @click="draft.setCooler(option.id)"></button>
            <div class="travel-cooler-card travel-cooler-content">
                <div class="travel-option-media">
                    <img class="travel-option-photo" :src="'/images/explore/' + option.id + '.webp'" :alt="coolerPhotoAlts[option.id]"
                         width="388" height="388" loading="lazy">
                    <span v-if="draft.plan.cooler === option.id" class="travel-choice-check" aria-hidden="true">✓</span>
                </div>
                <div class="travel-option-copy">
                    <strong>{{ option.name }}</strong>
                    <template v-if="option.id === customCooler.id">
                        <fieldset id="travel-custom-cooling" class="travel-custom-cooling" @focusin="draft.setCooler(option.id)">
                            <legend class="sr-only">직접 설정한 냉매 조건</legend>
                            <label>
                                <span>유지 시간 (분)</span>
                                <input v-model.number="customPackMinutes" type="number" min="0" :max="maxTripMinutes" step="1" required>
                            </label>
                            <label>
                                <span>냉매 온도 (°C)</span>
                                <input v-model.number="customPackC" type="number" step="any" required>
                            </label>
                            <small class="travel-custom-assumption">계산 가정 · 온도 차 절반 {{ customCooler.half }}분</small>
                        </fieldset>
                    </template>
                    <template v-else>
                        <span>{{ option.detail }}</span>
                        <small>계산 가정 · 냉매 {{ option.minutes }}분<span v-if="option.minutes"> · {{ option.temp }}°C</span></small>
                    </template>
                </div>
            </div>
        </article>
    </div>
<PlaceAddDialog route-entry :start-on-map="pinMode" :open="endpointDialogOpen" :city-code="draft.plan.cityCode"
                :title="endpointTarget === 'origin' ? '출발지 선택' : '도착지 선택'"
                @close="endpointDialogOpen = false" @add="selectEndpoint" />
</template>
