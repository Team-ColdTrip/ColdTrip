<script setup>
import { computed, ref, watch } from 'vue'
import { cities, modes } from '../explore/plan.js'
import { coolers, defaultPhotoFor, medicines } from '../explore/prototypeOptions.js'
import { customCooler } from '../explore/coolers.js'
import { reviewsApi } from '../api/reviews.js'
import { listNews } from '../api/news.js'
import places from '../reviews/places.json'
import { reportActionLabel, trimOutdoorMinutes } from '../report/reportActions.js'
import { useReportAdvice } from '../report/useReportAdvice.js'
import SaveTrip from './SaveTrip.vue'
import TemperatureCurve from './TemperatureCurve.vue'
import AirportDeadlineNotice from './AirportDeadlineNotice.vue'
import PlaceAddDialog from './PlaceAddDialog.vue'

const props = defineProps({
    report: { type: Object, required: true },
    context: { type: Object, required: true },
    stops: { type: Array, default: () => [] },
    editable: { type: Boolean, default: false },
    showSave: { type: Boolean, default: false },
    saveRequest: { type: Object, default: null },
    savedPlan: { type: Object, default: null },
})
const emit = defineEmits(['change-cooler', 'trim-outdoor', 'move-stop', 'remove-stop', 'change-stay',
    'add-place', 'scenario-change', 'restart'])

const hasPersonalization = computed(() => Boolean(
    props.context?.plan && props.context?.medicine
    && Number.isInteger(props.context?.quantity) && props.context.quantity > 0
    && typeof props.context?.opened === 'boolean',
))
const { advice, busy, error, answers, asking, answerError, load, ask, reset } =
    useReportAdvice(() => (hasPersonalization.value ? props.context : null))
const includesFlight = computed(() => Boolean(props.context?.plan?.schedule))
const prompts = computed(() => [
    '이 동선에서 가장 먼저 바꿀 점은?',
    '도착 후 무엇을 확인해야 하나요?',
    includesFlight.value ? '비행 전 어떤 준비가 필요한가요?' : '이동이 길어지면 무엇을 점검하나요?',
])
const question = ref('')
const reviewWarnings = ref([])
const advisories = ref([])
const addDialogOpen = ref(false)

watch(() => props.report, () => {
    if (hasPersonalization.value) load()
    else reset()
}, { immediate: true })

const cityName = computed(() => cities[props.context?.plan?.cityCode] ?? props.context?.plan?.cityCode ?? '')
const medicineName = computed(() => medicines.find(item => item.id === props.context?.medicine)?.name
    ?? (props.context?.medicine ? '냉장 주사제' : ''))
const customCooling = computed(() => props.context?.cooler === customCooler.id ? props.context.plan?.conditions : null)
const coolerName = computed(() => customCooling.value ? '직접 설정한 냉매'
    : (coolers.find(item => item.id === props.context?.cooler)?.name ?? props.context?.cooler ?? ''))
const modeLabel = computed(() => modes[props.context?.plan?.mode] ?? '')
const verdictLabels = { SAFE: '양호', CAUTION: '주의', DANGER: '위험' }
const verdictLabel = computed(() => verdictLabels[props.report?.verdict] ?? props.report?.verdict ?? '확인 필요')
const verdictClass = computed(() => ({
    SAFE: 'bg-[#CCFBF1] text-[#0F766E]',
    CAUTION: 'bg-[#FEF3C7] text-[#92400E]',
    DANGER: 'bg-[#FEF2F2] text-[#B91C1C]',
}[props.report?.verdict] ?? 'bg-slate-200 text-slate-900'))
const tempRange = computed(() => Number.isFinite(props.report?.minTempC) && Number.isFinite(props.report?.maxTempC)
    ? props.report.minTempC.toFixed(1) + ' ~ ' + props.report.maxTempC.toFixed(1) + '℃'
    : '—')

const diagnosisText = computed(() => {
    if (!hasPersonalization.value) return '저장 당시 약 정보가 없어 AI 진단을 새로 만들지 않았어요.'
    if (advice.value?.diagnosis) return advice.value.diagnosis
    if (busy.value) return 'AI 진단을 준비하고 있어요…'
    if (error.value) return 'AI 진단을 불러오지 못했어요.'
    return 'AI 진단을 준비하고 있어요…'
})
const diagnosisBadge = computed(() => advice.value ? (advice.value.status === 'OK' ? 'AI 한 줄 요약' : '계산 요약') : '여정 요약')
const gearOptions = computed(() => advice.value?.gear?.options ?? [])
const actions = computed(() => advice.value?.actions ?? [])
const checklist = computed(() => advice.value?.checklist ?? [])
const currentGear = computed(() => gearOptions.value.find(option => option.id === props.context?.cooler) ?? null)
const currentModifiers = computed(() => ({
    flightDelayHours: 0,
    heatwaveDeltaC: 0,
    securityDelayMinutes: 0,
    ...props.context?.plan?.modifiers,
}))
const factMetrics = computed(() => {
    const metrics = advice.value?.metrics
    const totalMinutes = metrics?.totalMinutes ?? props.report?.samples?.at(-1)?.elapsedMinutes ?? 0
    const above8Minutes = metrics?.above8Minutes ?? 0
    const freezeMinutes = metrics?.freezeMinutes ?? 0
    return {
        totalMinutes,
        above8Minutes,
        freezeMinutes,
        customsCompliant: metrics?.customsCompliant ?? props.report?.customsCompliant,
    }
})
const savePersonalization = computed(() => hasPersonalization.value ? {
    medicine: props.context.medicine,
    opened: props.context.opened,
    quantity: props.context.quantity,
    cooler: props.context.cooler,
} : null)

const placeSearchCenter = computed(() => {
    const itinerary = props.context?.plan?.route?.itinerary
    const location = itinerary?.start ?? itinerary?.stops?.[0]?.location
    return Number.isFinite(location?.latitude) && Number.isFinite(location?.longitude)
        ? { lat: location.latitude, lng: location.longitude }
        : null
})
const aiDataItems = computed(() => [
    `여행지 · ${cityName.value}`,
    `예상 약 온도 · ${tempRange.value}`,
    `보냉 장비 · ${coolerName.value}`,
    `약 휴대 시간 · ${formatMinutes(factMetrics.value.totalMinutes)}`,
])
const answerIndex = ref(0)
watch(answers, () => { answerIndex.value = 0 })
const aiSourceCount = computed(() => advice.value?.sources?.length ?? 0)
function canApply(action) {
    if (!props.editable) return false
    if (action.kind === 'switch_gear') return true
    if (action.kind === 'trim_outdoor') return trimOutdoorMinutes(action, props.stops) > 0
    return false
}

function applyAction(action) {
    if (!canApply(action)) return
    if (action.kind === 'switch_gear') emit('change-cooler', action.payload)
    if (action.kind === 'trim_outdoor') emit('trim-outdoor', trimOutdoorMinutes(action, props.stops))
}

function actionLabel(action) {
    return reportActionLabel(action, props.stops)
}

function toggleScenario(key, value) {
    if (!props.editable) return
    emit('scenario-change', { [key]: currentModifiers.value[key] === value ? 0 : value })
}

function formatMinutes(value) {
    const hours = Math.floor(value / 60)
    const minutes = value % 60
    return hours ? `${hours}시간 ${minutes}분` : `${minutes}분`
}

function stopTitle(stop) {
    return stop.place?.title ?? stop.title ?? '경유지'
}

function stopPhoto(stop) {
    return stop.photo || defaultPhotoFor(stop.place ?? { title: stop.title, kind: stop.kind })
}

async function loadReviewWarnings() {
    try {
        const summaries = await reviewsApi.summaries()
        const byId = new Map((summaries ?? []).map(item => [item.placeId, item]))
        reviewWarnings.value = places.filter(place => place.city === cityName.value)
            .map(place => ({ place, summary: byId.get(place.id) }))
            .filter(item => item.summary && item.summary.count > 0)
            .slice(0, 3)
            .map(item => ({
                id: item.place.id, placeName: item.place.name,
                content: item.summary.latestContent, count: item.summary.count,
            }))
    } catch {
        reviewWarnings.value = []
    }
}

async function loadAdvisories() {
    try {
        advisories.value = await listNews(props.context?.plan?.cityCode, undefined, 3)
    } catch {
        advisories.value = []
    }
}

function formatDate(value) {
    if (!value) return ''
    const date = new Date(value.endsWith?.('Z') ? value : value + 'Z')
    return Number.isNaN(date.getTime()) ? '' : new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium' }).format(date)
}

async function submitQuestion() {
    const text = question.value.trim()
    if (text.length < 2 || asking.value) return
    if (await ask(text)) question.value = ''
}

async function askPreset(text) {
    if (!asking.value) await ask(text)
}

watch(cityName, loadReviewWarnings, { immediate: true })
watch(() => props.context?.plan?.cityCode, loadAdvisories, { immediate: true })
</script>

<template>
    <article class="report-panel mt-8 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6" aria-labelledby="report-title">
        <header class="flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-4">
            <div>
                <p class="text-xs font-bold tracking-[0.16em] text-[#0F4C81]">MY SAFE REPORT</p>
                <h2 id="report-title" class="mt-1 text-2xl font-bold text-slate-900">{{ cityName }} 여행 맞춤 안전 리포트</h2>
                <p v-if="hasPersonalization" class="mt-1 text-sm text-slate-600">
                    <span class="font-semibold text-[#0F4C81]">{{ medicineName }}</span>
                    · {{ context.opened ? '사용 중인 약' : '미개봉 새 약' }} {{ context.quantity }}개
                    · {{ modeLabel }} · {{ coolerName }}
                </p>
                <p v-else class="mt-1 text-sm text-slate-600">{{ modeLabel }} · {{ coolerName }}</p>
            </div>
            <button v-if="editable" type="button" class="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-700" @click="emit('restart')">
                조건 다시 고르기
            </button>
        </header>

        <p v-if="report.degradedMode || report.before?.degradedMode"
           class="mt-4 rounded-xl bg-amber-50 px-4 py-3 text-sm leading-relaxed text-amber-950" role="status">
            일부 데이터에 대체값을 사용했습니다.
        </p>
        <p v-if="report.weather" class="mt-2 text-sm text-slate-600">계산에 사용한 현지 최고기온 {{ report.weather.temperatureCelsius.toFixed(1) }}℃<span v-if="report.weather.degradedMode"> · 대체값</span></p>

        <div class="report-layout">
            <div class="report-main-column">
                <section class="rounded-xl border border-slate-200 bg-slate-50 p-4" aria-labelledby="report-ai-title">
                    <div class="flex flex-wrap items-center justify-between gap-2">
                        <div class="flex flex-wrap items-center gap-2">
                            <span class="rounded-full px-3 py-1 text-xs font-bold" :class="verdictClass">{{ verdictLabel }}</span>
                            <span class="text-sm font-bold text-slate-900">예상 약 온도 {{ tempRange }}</span>
                        </div>
                        <button v-if="hasPersonalization" type="button" class="text-xs font-bold text-[#0F4C81] underline disabled:opacity-60" :disabled="busy" @click="load">
                            {{ busy ? '진단 중…' : '다시 평가' }}
                        </button>
                    </div>
                    <h3 id="report-ai-title" class="sr-only">AI 여정 진단</h3>
                    <template v-if="hasPersonalization">
                        <p class="mt-3 text-sm leading-relaxed text-slate-700" aria-live="polite">
                            <span class="mr-2 rounded bg-[#EFF6FF] px-2 py-0.5 text-xs font-bold text-[#0F4C81]">{{ diagnosisBadge }}</span>{{ diagnosisText }}
                        </p>
                        <p v-if="error" role="alert" class="mt-2 text-sm text-[#B91C1C]">{{ error }}</p>
                        <ul v-if="advice?.sources?.length" class="mt-3 space-y-1 text-xs text-slate-600">
                            <li v-for="source in advice.sources" :key="source.id">
                                출처 ·
                                <a class="font-semibold underline" :href="source.url" target="_blank" rel="noreferrer">{{ source.title }}</a>
                                <span v-if="source.verifiedOn"> ({{ source.verifiedOn }})</span>
                            </li>
                        </ul>
                    </template>
                    <template v-else>
                        <p class="mt-3 text-sm leading-relaxed text-slate-700" aria-live="polite">{{ diagnosisText }}</p>
                        <RouterLink class="mt-3 inline-flex rounded-lg border border-[#0F4C81] px-3 py-2 text-sm font-bold text-[#0F4C81]"
                                    :to="{ path: '/explore', query: { city: context?.plan?.cityCode } }">
                            약 정보를 입력해 다시 확인하기
                        </RouterLink>
                    </template>
                </section>

                <section v-if="hasPersonalization" aria-labelledby="report-gear-title">
                    <h3 id="report-gear-title" class="text-lg font-bold">가장 추천 보냉 장비 비교</h3>
                    <p v-if="advice?.gear?.summary" class="mt-1 text-sm text-slate-600">{{ advice.gear.summary }}</p>
                    <div v-if="gearOptions.length" class="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
                        <button v-for="option in gearOptions" :key="option.id" type="button"
                                class="rounded-lg border border-slate-200 bg-white p-3 text-left disabled:cursor-not-allowed disabled:opacity-50"
                                :class="option.id === context.cooler ? 'border-[#0F4C81] bg-[#EFF6FF]' : ''"
                                :disabled="!editable" :aria-pressed="option.id === context.cooler"
                                @click="emit('change-cooler', option.id)">
                            <strong class="block text-sm">{{ option.shortName ?? option.name }}</strong>
                            <span class="mt-1 block text-xs text-slate-600">{{ option.badge }}<template v-if="option.recommended"> · 추천</template></span>
                        </button>
                    </div>
                    <p v-if="currentGear" class="mt-2 text-xs text-slate-600">{{ currentGear.prosCons }}</p>
                </section>

                <section aria-label="약 휴대 구간 온도 곡선">
                    <AirportDeadlineNotice v-if="includesFlight" :report="report" />
                    <p v-if="customCooling" class="mb-2 text-sm text-slate-600">
                        냉매 계산 조건 · {{ customCooling.packMinutes }}분 · {{ customCooling.packC }}°C
                    </p>
                    <TemperatureCurve :samples="report.samples ?? []" :before="report.before?.samples ?? []" />
                </section>

                <section aria-labelledby="report-scenario-title">
                    <h3 id="report-scenario-title" class="text-lg font-bold">만약에?</h3>
                    <div class="mt-3 flex flex-wrap gap-2">
                        <button v-if="includesFlight" type="button" :disabled="!editable" :aria-pressed="currentModifiers.flightDelayHours === 2"
                                class="rounded-full border px-3 py-2 text-sm font-semibold" :class="currentModifiers.flightDelayHours === 2 ? 'border-[#0F4C81] bg-[#EFF6FF] text-[#0F4C81]' : 'border-slate-300 bg-white'"
                                @click="toggleScenario('flightDelayHours', 2)">비행기 2시간 연착 시</button>
                        <button type="button" :disabled="!editable" :aria-pressed="currentModifiers.heatwaveDeltaC === 5"
                                class="rounded-full border px-3 py-2 text-sm font-semibold" :class="currentModifiers.heatwaveDeltaC === 5 ? 'border-[#92400E] bg-[#FEF3C7] text-[#92400E]' : 'border-slate-300 bg-white'"
                                @click="toggleScenario('heatwaveDeltaC', 5)">날씨가 5℃ 더 더울 시</button>
                        <button v-if="includesFlight" type="button" :disabled="!editable" :aria-pressed="currentModifiers.securityDelayMinutes === 40"
                                class="rounded-full border px-3 py-2 text-sm font-semibold" :class="currentModifiers.securityDelayMinutes === 40 ? 'border-[#92400E] bg-[#FEF3C7] text-[#92400E]' : 'border-slate-300 bg-white'"
                                @click="toggleScenario('securityDelayMinutes', 40)">보안검색 40분 대기 시</button>
                    </div>
                </section>

                <dl class="report-facts">
                    <div><dt>약 휴대 시간</dt><dd>{{ formatMinutes(factMetrics.totalMinutes) }}</dd></div>
                    <div><dt>계산 범위</dt><dd>{{ includesFlight ? '항공편과 귀가 포함' : '도착지까지' }}</dd></div>
                    <div v-if="includesFlight"><dt>면세 기준</dt><dd>{{ factMetrics.customsCompliant === false ? '재확인 필요' : '현재 조건 충족' }}</dd></div>
                </dl>

                <section aria-labelledby="report-timeline-title">
                    <div class="flex flex-wrap items-center justify-between gap-3">
                        <h3 id="report-timeline-title" class="text-lg font-bold">내 이동 순서 조절하기</h3>
                        <button v-if="editable" type="button" class="rounded-lg border border-[#0F4C81] px-3 py-2 text-sm font-bold text-[#0F4C81]" @click="addDialogOpen = true">장소 바로 추가</button>
                    </div>
                    <ol v-if="stops.length" class="mt-3 space-y-2">
                        <li v-for="(stop, index) in stops" :key="stop.id ?? index" class="report-timeline-row">
                            <img :src="stopPhoto(stop)" alt="" class="h-12 w-12 rounded-lg object-cover">
                            <div class="min-w-0 flex-1">
                                <p class="break-words text-sm font-bold text-slate-900">{{ stopTitle(stop) }}</p>
                                <p class="text-xs text-slate-600">체류 {{ stop.stayMinutes }}분</p>
                            </div>
                            <template v-if="editable">
                                <div class="report-stay-controls" aria-label="체류 시간 조절">
                                    <button type="button" :aria-label="stopTitle(stop) + ' 30분 줄이기'" @click="emit('change-stay', { index, delta: -30 })">−30분</button>
                                    <button type="button" :aria-label="stopTitle(stop) + ' 30분 늘리기'" @click="emit('change-stay', { index, delta: 30 })">+30분</button>
                                </div>
                                <div class="report-order-controls">
                                    <button type="button" :disabled="index === 0" :aria-label="stopTitle(stop) + ' 위로 이동'" @click="emit('move-stop', { index, delta: -1 })">↑</button>
                                    <button type="button" :disabled="index === stops.length - 1" :aria-label="stopTitle(stop) + ' 아래로 이동'" @click="emit('move-stop', { index, delta: 1 })">↓</button>
                                    <button type="button" class="text-[#B91C1C]" :aria-label="stopTitle(stop) + ' 삭제'" @click="emit('remove-stop', index)">삭제</button>
                                </div>
                            </template>
                        </li>
                    </ol>
                    <p v-else class="mt-3 text-sm text-slate-600">저장된 경유지가 없어요. 장소를 추가해 동선을 완성해 주세요.</p>
                </section>
            </div>

            <aside class="report-side-column" aria-label="AI 안전 가이드">
                <section v-if="hasPersonalization" class="rounded-xl border border-slate-200 p-4" aria-labelledby="report-guide-title">
                    <div class="flex flex-wrap items-center justify-between gap-2">
                        <h3 id="report-guide-title" class="text-lg font-bold">ColdTrip AI 안전 가이드</h3>
                        <span v-if="advice" class="rounded-full bg-[#EFF6FF] px-2 py-1 text-xs font-bold text-[#0F4C81]">
                            {{ advice.status === 'OK' ? 'AI 생성' : '대체 문구' }}
                        </span>
                    </div>
                    <p v-if="busy" role="status" class="mt-3 text-sm">동선과 보냉 조건을 살펴보고 있어요…</p>
                    <p v-else-if="advice?.guide" class="mt-3 text-sm leading-6 text-slate-800" aria-live="polite">{{ advice.guide }}</p>
                    <p v-else class="mt-3 text-sm text-slate-600">AI 맞춤 안내가 없어 계산 결과와 준비 사항을 표시해요.</p>
                    <ul v-if="actions.length" class="mt-3 space-y-2">
                        <li v-for="action in actions" :key="action.id">
                            <button type="button" class="w-full rounded-lg border border-slate-200 px-3 py-2 text-left text-sm font-bold text-[#0F4C81] disabled:opacity-50"
                                    :disabled="!canApply(action)" @click="applyAction(action)">{{ actionLabel(action) }}</button>
                            <span class="mt-1 block text-xs text-slate-600">{{ action.impactPreview }}</span>
                        </li>
                    </ul>
                    <details class="report-ai-details">
                        <summary>사용 데이터와 판정 방식</summary>
                        <p>온도·시간·안전 여부는 서버의 Java 계산으로 판정하고, AI는 그 결과와 공식 출처 안에서 쉬운 설명을 만듭니다.</p>
                        <ul>
                            <li v-for="item in aiDataItems" :key="item">{{ item }}</li>
                        </ul>
                        <p>연결된 공식 출처 {{ aiSourceCount }}건</p>
                        <p>모델 오류, 제한 시간 초과, 근거에 없는 수치·출처가 확인되면 대체 문구를 표시합니다.</p>
                    </details>
                    <div class="mt-4 border-t border-slate-200 pt-3">
                        <h4 class="text-sm font-bold">출발 전 꼭 챙길 체크리스트</h4>
                        <ul v-if="checklist.length" class="mt-3 space-y-2 text-sm">
                            <li v-for="item in checklist" :key="item.id" class="flex gap-2">
                                <span aria-hidden="true">{{ item.urgent ? '❗' : '☑' }}</span>
                                <span :class="item.urgent ? 'font-semibold text-[#92400E]' : 'text-slate-700'">{{ item.text }}</span>
                            </li>
                        </ul>
                        <p v-else class="mt-2 text-sm text-slate-600">{{ busy ? '체크리스트를 불러오는 중이에요.' : '다시 평가를 눌러 준비 사항을 확인해 주세요.' }}</p>
                    </div>
                </section>

                <section class="rounded-xl border border-slate-200 p-4" aria-labelledby="report-review-title">
                    <h3 id="report-review-title" class="text-lg font-bold">다녀온 여행자 주의 제보</h3>
                    <ul v-if="reviewWarnings.length" class="mt-3 space-y-2 text-sm">
                        <li v-for="warning in reviewWarnings" :key="warning.id">
                            <span class="font-semibold text-[#92400E]">{{ warning.placeName }}</span>
                            <span class="block text-slate-700">{{ warning.content }}</span>
                        </li>
                    </ul>
                    <p v-else class="mt-2 text-sm text-slate-600">아직 이 도시의 주의 제보가 없어요. 다녀온 뒤 후기를 남겨 주세요.</p>
                </section>

                <section class="rounded-xl border border-slate-200 p-4" aria-labelledby="report-advisory-title">
                    <h3 id="report-advisory-title" class="text-lg font-bold">최근 현지 처방 · 반입 안내</h3>
                    <ul v-if="advisories.length" class="mt-3 space-y-3">
                        <li v-for="item in advisories" :key="item.id" class="text-sm">
                            <a :href="item.url" target="_blank" rel="noreferrer" class="font-bold text-[#0F4C81] underline underline-offset-2">{{ item.title }}</a>
                            <p class="mt-1 text-xs text-slate-600">{{ item.source }}<span v-if="formatDate(item.publishedAt)"> · {{ formatDate(item.publishedAt) }}</span></p>
                        </li>
                    </ul>
                    <p v-else class="mt-2 text-sm text-slate-600">현재 도시의 최신 안내가 없어요. 여행 규정 소식에서 전체 안내를 확인할 수 있습니다.</p>
                </section>

                <section v-if="hasPersonalization" class="rounded-xl border border-slate-200 p-4" aria-labelledby="report-qna-title">
                    <h3 id="report-qna-title" class="text-lg font-bold">궁금한 점 AI에게 물어보기</h3>
                    <div class="mt-3 flex flex-wrap gap-2">
                        <button v-for="preset in prompts" :key="preset"
                                type="button" class="rounded-full bg-slate-50 px-3 py-1.5 text-xs font-semibold text-[#0F4C81]" :disabled="asking" @click="askPreset(preset)">{{ preset }}</button>
                    </div>
                    <p class="mt-2 text-xs leading-relaxed text-slate-600">현재 리포트의 Java 계산 결과와 공식 출처를 사용해 답변합니다.</p>
                    <form class="report-question-form" @submit.prevent="submitQuestion">
                        <label for="report-question">질문 내용</label>
                        <textarea id="report-question" v-model="question" maxlength="300" rows="3" :disabled="asking"
                                  placeholder="예: 숙소에 도착하면 어떤 점을 확인해야 할까요?"
                                  @keydown.ctrl.enter.prevent="submitQuestion" @keydown.meta.enter.prevent="submitQuestion"></textarea>
                        <div class="report-question-actions">
                            <span>{{ question.length }} / 300자</span>
                            <button type="submit" class="rounded-lg bg-[#0F4C81] px-4 py-2 text-sm font-bold text-white disabled:opacity-60"
                                    :disabled="asking || question.trim().length < 2">{{ asking ? '답변 중…' : '질문 보내기' }}</button>
                        </div>
                    </form>
                    <p v-if="answerError" role="alert" class="mt-2 text-sm text-[#B91C1C]">{{ answerError }}</p>
                    <nav v-if="answers.length > 1" class="mt-4 flex items-center justify-between text-sm" aria-label="답변 기록">
                        <button type="button" class="disabled:opacity-40" :disabled="!answerIndex" @click="answerIndex--">← 다음 답변</button>
                        <span>{{ answerIndex + 1 }} / {{ answers.length }}</span>
                        <button type="button" class="disabled:opacity-40" :disabled="answerIndex >= answers.length - 1" @click="answerIndex++">이전 답변 →</button>
                    </nav>
                    <ul v-if="answers.length" class="mt-3" aria-live="polite">
                        <li v-for="item in answers.slice(answerIndex, answerIndex + 1)" :key="item.question" class="rounded-xl border border-blue-100 bg-slate-50 p-4 text-sm leading-6 shadow-sm">
                            <p class="font-bold text-slate-900">Q. {{ item.question }}</p>
                            <p class="mt-1 text-slate-700">
                                <span class="mr-2 rounded bg-[#EFF6FF] px-1.5 py-0.5 text-xs font-bold text-[#0F4C81]">{{ item.status === 'OK' ? 'AI 답변' : '대체 문구' }}</span>{{ item.answer }}
                            </p>
                            <a v-for="source in item.sources" :key="source.id" :href="source.url" target="_blank" rel="noreferrer" class="mt-2 block text-xs underline">{{ source.title }} · {{ source.verifiedOn }}</a>
                        </li>
                    </ul>
                </section>
            </aside>
        </div>

        <SaveTrip v-if="showSave && saveRequest" :request="saveRequest" :personalization="savePersonalization"
                  :initial-title="savedPlan?.title ?? ''" :trip-id="savedPlan?.id ?? null" :trip-version="savedPlan?.version ?? null" />
        <PlaceAddDialog :open="addDialogOpen" :city-code="context.plan.cityCode" :center="placeSearchCenter" @close="addDialogOpen = false" @add="place => emit('add-place', place)" />
    </article>
</template>

<style scoped>
.report-layout { display: grid; gap: 24px; margin-top: 24px; align-items: start; }
.report-ai-details { margin-top: 16px; border-top: 1px solid #E2E8F0; padding-top: 12px; color: #475569; font-size: 12px; line-height: 1.6; }
.report-ai-details summary { color: #0F4C81; cursor: pointer; font-weight: 700; }
.report-ai-details p { margin-top: 8px; }
.report-ai-details ul { margin: 8px 0 0; padding-left: 18px; }
.report-question-form { display: grid; gap: 8px; margin-top: 12px; }
.report-question-form label { color: #334155; font-size: 13px; font-weight: 700; }
.report-question-form textarea { width: 100%; min-height: 88px; resize: vertical; border: 1px solid #CBD5E1; border-radius: 8px; padding: 10px 12px; line-height: 1.6; }
.report-question-actions { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.report-question-actions span { color: #64748B; font-size: 12px; font-variant-numeric: tabular-nums; }.report-main-column, .report-side-column { display: grid; min-width: 0; gap: 20px; }
.report-main-column > *, .report-side-column > * { min-width: 0; max-width: 100%; }
.report-facts { display: grid; gap: 12px; margin: 0; }
.report-facts > div { padding: 16px; border: 1px solid #E2E8F0; border-radius: 12px; }
.report-facts dt { color: #475569; font-size: 12px; }
.report-facts dd { margin: 4px 0 0; color: #0F172A; font-size: 20px; font-weight: 700; font-variant-numeric: tabular-nums; }
.report-timeline-row { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; padding: 12px; border: 1px solid #E2E8F0; border-radius: 12px; }
.report-stay-controls, .report-order-controls { display: flex; flex-wrap: wrap; gap: 6px; }
.report-stay-controls button, .report-order-controls button { padding: 6px 8px; border: 1px solid #CBD5E1; border-radius: 8px; background: #FFFFFF; font-size: 12px; font-weight: 700; }
.report-order-controls button:disabled { opacity: .4; }
@media (min-width: 640px) { .report-facts { grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); } }
@media (min-width: 1024px) { .report-layout { grid-template-columns: minmax(0, 1fr) 340px; } }
</style>