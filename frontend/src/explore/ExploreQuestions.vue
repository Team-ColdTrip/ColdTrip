<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { cities, maxTripMinutes } from './plan.js'
import { customCooler } from './coolers.js'
import { cityCards, coolers, medicines } from './prototypeOptions.js'
import { useExplorePlan } from './useExplorePlan.js'
import { loadCityWeather } from '../api/places.js'
import { parseQuickSetup, quickSetupSteps } from './quickSetup.js'
import PlaceAddDialog from '../components/PlaceAddDialog.vue'

defineProps({ step: { type: Number, required: true } })
const emit = defineEmits(['quick-setup'])
const draft = useExplorePlan()
const timeOptions = ['08:00', '11:00', '13:00', '16:00']
const examples = ['도쿄 가는데 마운자로 2개랑 일반 아이스팩 챙겨요', '파리 가는데 인슐린 3개 보냉 텀블러에 담아요']
const sentence = ref('')
const summary = ref('')
const weatherByCity = ref({})
const weatherFailed = ref(false)
const endpointDialogOpen = ref(false)
const endpointTarget = ref('origin')
const endpointOptions = [
    { key: 'origin', label: '출발지', emptyTitle: '출발지 선택', detail: '여행을 시작하는 장소를 검색하거나 지도에서 지정해 주세요.' },
    { key: 'destination', label: '도착지', emptyTitle: '도착지 선택', detail: '귀국 공항이나 동선의 마지막 장소를 지정해 주세요.' },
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
    { id: 'BRING_RETURN', photo: 'bring', photoAlt: '약 파우치를 넣은 여행 가방', title: '집에서 쓰던 약 챙겨가기', description: '집에서 챙긴 약을 들고 이동하는 일정입니다. 이미 지참한 시간도 입력할 수 있어요.' },
    { id: 'PICKUP_RETURN', photo: 'pickup', photoAlt: '약국에서 약 봉투를 건네는 모습', title: '현지 병원·약국에서 받아오기', description: '현지에서 약을 받는 경유지를 지정하고 수령 후부터 귀가까지의 보냉 시간을 확인해요.' },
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

function openEndpoint(target) {
    endpointTarget.value = target
    endpointDialogOpen.value = true
}

function selectEndpoint(place) {
    draft.plan[endpointTarget.value] = place
    endpointDialogOpen.value = false
}

function fillFromText(input) {
    const result = parseQuickSetup(input, {
        cityCatalog: cities, medicineCatalog: medicines, coolerCatalog: coolers,
    })
    if (result.city) draft.setCity(result.city)
    if (result.medicine) draft.plan.medicine = result.medicine
    if (result.cooler) draft.setCooler(result.cooler)
    if (result.mode) draft.setMode(result.mode)
    if (result.quantity) draft.plan.quantity = result.quantity

    const steps = quickSetupSteps(result)
    const applied = []
    if (result.city) applied.push(result.cityLabel)
    if (result.mode) applied.push(result.mode === 'PICKUP_RETURN' ? '현지 수령' : '지참')
    if (result.medicine) applied.push(result.medicineLabel)
    if (result.quantity) applied.push(result.quantity + '개')
    if (result.cooler) applied.push(result.coolerLabel)
    const missing = steps.filter(item => !item.recognized)
    if (!applied.length) {
        summary.value = '인식한 조건이 없어요. 도시나 약 이름을 넣어 다시 입력해 주세요.'
        return
    }
    summary.value = missing.length
        ? '적용한 항목 · ' + applied.join(' / ') + ' · 추가로 확인 · ' + missing.map(item => item.label).join(' / ')
        : '모든 조건을 적용했어요. ' + applied.join(' / ')
    const target = missing[0]?.step ?? 5
    emit('quick-setup', target)
}
</script>

<template>
    <div v-if="step === 1" class="travel-question">
        <form class="travel-panel travel-quick-form" @submit.prevent="fillFromText(sentence)">
            <div class="travel-quick-head">
                <strong>✧ 한 문장으로 여행 조건 설정하기</strong>
                <div class="travel-examples">
                    <button v-for="example in examples" :key="example" type="button" @click="fillFromText(example)">{{ example }}</button>
                </div>
            </div>
            <div class="travel-input-row">
                <input v-model="sentence" aria-label="한 문장 여행 조건" type="text"
                       placeholder="예: 도쿄 가는데 마운자로 2개랑 보냉백 챙겨가요">
                <button type="submit" class="travel-primary" :disabled="!sentence.trim()">✧ 한 번에 설정</button>
            </div>
        </form>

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

        <section class="travel-panel travel-time">
            <div class="travel-quick-head">
                <div><strong>동선 출발 시각</strong><p class="travel-caption">여행지의 현지 날짜와 가까운 시간대를 선택해 주세요.</p></div>
                <label>출발 날짜 <input type="date" :value="date" @change="draft.setDeparture($event.target.value, time)"></label>
            </div>
            <div class="travel-time-options">
                <button v-for="value in timeOptions" :key="value" type="button" class="travel-card"
                        :aria-pressed="time === value" @click="draft.setDeparture(date, value)">{{ value }}</button>
                <label>직접 선택 <input type="time" :value="time" @change="draft.setDeparture(date, $event.target.value)"></label>
            </div>
            <p class="travel-caption">도시 카드 기온은 백엔드 예보 조회값이며, 실패 시 대체 기온으로 표시합니다.<span v-if="weatherFailed"> 일부 도시는 대체값이에요.</span></p>
        </section>
        <section class="travel-panel travel-endpoints" aria-labelledby="travel-endpoints-title">
            <strong id="travel-endpoints-title">출발지와 도착지</strong>
            <p class="travel-caption">장소를 검색하거나 지도에서 직접 위치를 지정할 수 있어요.</p>
            <div class="travel-endpoint-grid">
                <button v-for="endpoint in endpointOptions" :key="endpoint.key" type="button"
                        class="travel-card travel-endpoint-choice" :class="{ selected: draft.plan[endpoint.key] }"
                        :aria-label="endpoint.label + (draft.plan[endpoint.key] ? ' 변경: ' + draft.plan[endpoint.key].title : ' 선택')"
                        @click="openEndpoint(endpoint.key)">
                    <span class="travel-endpoint-label">{{ endpoint.label }}</span>
                    <span v-if="draft.plan[endpoint.key]" class="travel-choice-check travel-choice-check-inline" aria-hidden="true">✓</span>
                    <strong>{{ draft.plan[endpoint.key]?.title ?? endpoint.emptyTitle }}</strong>
                    <small>{{ draft.plan[endpoint.key]?.address ?? endpoint.detail }}</small>
                    <span class="travel-endpoint-action">{{ draft.plan[endpoint.key] ? '변경' : '장소 찾기' }}</span>
                </button>
            </div>
        </section>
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
<p v-if="summary" class="travel-caption quick-setup-summary" role="status">{{ summary }}</p>
<PlaceAddDialog :open="endpointDialogOpen" :city-code="draft.plan.cityCode"
                :title="endpointTarget === 'origin' ? '출발지 선택' : '도착지 선택'"
                @close="endpointDialogOpen = false" @add="selectEndpoint" />
</template>
