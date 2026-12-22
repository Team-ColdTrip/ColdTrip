<script setup>
import { computed, ref, watch } from 'vue'
import { cities, modes } from '../explore/plan.js'
import { coolers, defaultPhotoFor, medicines } from '../explore/prototypeOptions.js'
import { reviewsApi } from '../api/reviews.js'
import places from '../reviews/places.json'
import { reportActionLabel, trimOutdoorMinutes } from '../report/reportActions.js'
import { useReportAdvice } from '../report/useReportAdvice.js'
import SaveTrip from './SaveTrip.vue'
import TemperatureCurve from './TemperatureCurve.vue'
import AirportDeadlineNotice from './AirportDeadlineNotice.vue'

const props = defineProps({
    report: { type: Object, required: true },
    context: { type: Object, required: true },
    stops: { type: Array, default: () => [] },
    editable: { type: Boolean, default: false },
    showSave: { type: Boolean, default: false },
    saveRequest: { type: Object, default: null },
    savedPlan: { type: Object, default: null },
})
const emit = defineEmits(['change-cooler', 'trim-outdoor', 'move-stop', 'remove-stop', 'restart'])

const hasPersonalization = computed(() => Boolean(
    props.context?.plan && props.context?.medicine
    && Number.isInteger(props.context?.quantity) && props.context.quantity > 0
    && typeof props.context?.opened === 'boolean',
))
const { advice, busy, error, answers, asking, answerError, load, ask, reset } =
    useReportAdvice(() => (hasPersonalization.value ? props.context : null))
const question = ref('')
const reviewWarnings = ref([])

watch(() => props.report, () => {
    if (hasPersonalization.value) load()
    else reset()
}, { immediate: true })

const cityName = computed(() => cities[props.context?.plan?.cityCode] ?? props.context?.plan?.cityCode ?? '')
const medicineName = computed(() => medicines.find(item => item.id === props.context?.medicine)?.name
    ?? (props.context?.medicine ? '냉장 주사제' : ''))
const coolerName = computed(() => coolers.find(item => item.id === props.context?.cooler)?.name ?? props.context?.cooler ?? '')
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
const diagnosisBadge = computed(() => advice.value ? (advice.value.status === 'OK' ? 'AI 진단' : '대체 문구') : 'AI 진단')
const gearOptions = computed(() => advice.value?.gear?.options ?? [])
const actions = computed(() => advice.value?.actions ?? [])
const checklist = computed(() => advice.value?.checklist ?? [])
const currentGear = computed(() => gearOptions.value.find(option => option.id === props.context?.cooler) ?? null)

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

async function submitQuestion() {
    const text = question.value.trim()
    if (text.length < 2 || asking.value) return
    if (await ask(text)) question.value = ''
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

watch(cityName, loadReviewWarnings, { immediate: true })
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

        <section class="mt-5 rounded-xl border border-slate-200 bg-slate-50 p-4" aria-labelledby="report-ai-title">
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

        <div class="mt-4">
            <AirportDeadlineNotice :report="report" />
            <TemperatureCurve :samples="report.samples ?? []" :before="report.before?.samples ?? []" />
        </div>

        <section v-if="hasPersonalization" class="mt-6" aria-labelledby="report-gear-title">
            <h3 id="report-gear-title" class="text-lg font-bold">가장 추천 보냉 장비 비교</h3>
            <p v-if="advice?.gear?.summary" class="mt-1 text-sm text-slate-600">{{ advice.gear.summary }}</p>
            <div v-if="gearOptions.length" class="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
                <button v-for="option in gearOptions" :key="option.id" type="button"
                        class="rounded-lg border px-3 py-2.5 text-left text-xs"
                        :class="option.id === context.cooler ? 'border-[#0F4C81] bg-[#0F4C81] text-white' : 'border-slate-200 bg-slate-50 text-slate-700'"
                        :disabled="!editable" :aria-pressed="option.id === context.cooler"
                        @click="emit('change-cooler', option.id)">
                    <span class="block font-bold">{{ option.shortName }}</span>
                    <span class="mt-0.5 block text-[11px]" :class="option.id === context.cooler ? 'text-[#EFF6FF]' : 'text-slate-600'">
                        {{ option.badge }}<template v-if="option.recommended"> · 추천</template>
                    </span>
                </button>
            </div>
            <p v-if="currentGear" class="mt-2 text-xs text-slate-600">{{ currentGear.prosCons }}</p>
        </section>

        <section v-if="hasPersonalization" class="mt-6 grid grid-cols-1 gap-4 lg:grid-cols-2">
            <div class="rounded-xl border border-slate-200 p-4">
                <h3 class="text-lg font-bold">AI 안전 가이드 · 원클릭 수정</h3>
                <p v-if="!actions.length" class="mt-2 text-sm text-slate-600">지금 조건은 안전해요. 아래 체크리스트만 확인해 주세요.</p>
                <ul v-else class="mt-3 space-y-2">
                    <li v-for="action in actions" :key="action.id">
                        <button type="button" class="w-full rounded-lg border border-[#0F4C81] px-3 py-2 text-left text-sm font-bold text-[#0F4C81] disabled:opacity-60"
                                :disabled="!canApply(action)" @click="applyAction(action)">
                            {{ actionLabel(action) }}
                            <span class="block text-xs font-normal text-slate-600">{{ action.impactPreview }}</span>
                        </button>
                    </li>
                </ul>
            </div>
            <div class="rounded-xl border border-slate-200 p-4">
                <h3 class="text-lg font-bold">출발 전 꼭 챙길 체크리스트</h3>
                <ul v-if="checklist.length" class="mt-3 space-y-2 text-sm">
                    <li v-for="item in checklist" :key="item.id" class="flex gap-2">
                        <span aria-hidden="true">{{ item.urgent ? '❗' : '☑' }}</span>
                        <span :class="item.urgent ? 'font-semibold text-[#92400E]' : 'text-slate-700'">{{ item.text }}</span>
                    </li>
                </ul>
                <p v-else class="mt-2 text-sm text-slate-600">체크리스트를 불러오는 중이에요.</p>
            </div>
        </section>

        <section v-if="stops.length" class="mt-6" aria-labelledby="report-timeline-title">
            <h3 id="report-timeline-title" class="text-lg font-bold">내 이동 순서 조절하기</h3>
            <ol class="mt-3 space-y-2">
                <li v-for="(stop, index) in stops" :key="stop.id ?? index" class="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-2.5">
                    <img :src="stopPhoto(stop)" alt="" class="h-12 w-12 rounded-lg object-cover">
                    <div class="min-w-0 flex-1">
                        <p class="truncate text-sm font-bold text-slate-900">{{ stop.place?.title ?? stop.title }}</p>
                        <p class="text-xs text-slate-600">체류 {{ stop.stayMinutes }}분</p>
                    </div>
                    <template v-if="editable">
                        <button type="button" class="rounded border px-2 py-1 text-xs disabled:opacity-40" :disabled="index === 0"
                                :aria-label="(stop.place?.title ?? stop.title) + ' 위로 이동'" @click="emit('move-stop', { index, delta: -1 })">↑</button>
                        <button type="button" class="rounded border px-2 py-1 text-xs disabled:opacity-40" :disabled="index === stops.length - 1"
                                :aria-label="(stop.place?.title ?? stop.title) + ' 아래로 이동'" @click="emit('move-stop', { index, delta: 1 })">↓</button>
                        <button type="button" class="rounded border px-2 py-1 text-xs text-[#B91C1C]"
                                :aria-label="(stop.place?.title ?? stop.title) + ' 삭제'" @click="emit('remove-stop', index)">✕</button>
                    </template>
                </li>
            </ol>
        </section>

        <section class="mt-6 rounded-xl border border-slate-200 p-4" aria-labelledby="report-review-title">
            <h3 id="report-review-title" class="text-lg font-bold">다녀온 여행자 주의 제보</h3>
            <ul v-if="reviewWarnings.length" class="mt-3 space-y-2 text-sm">
                <li v-for="warning in reviewWarnings" :key="warning.id">
                    <span class="font-semibold text-[#92400E]">{{ warning.placeName }}</span>
                    <span class="block text-slate-700">{{ warning.content }}</span>
                </li>
            </ul>
            <p v-else class="mt-2 text-sm text-slate-600">아직 이 도시의 주의 제보가 없어요. 다녀온 뒤 후기를 남겨 주세요.</p>
        </section>

        <section v-if="hasPersonalization" class="mt-6" aria-labelledby="report-qna-title">
            <h3 id="report-qna-title" class="text-lg font-bold">궁금한 점 AI에게 물어보기</h3>
            <form class="mt-3 flex gap-2" @submit.prevent="submitQuestion">
                <label class="sr-only" for="report-question">질문</label>
                <input id="report-question" v-model="question" maxlength="300" :disabled="asking"
                       class="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm"
                       placeholder="예: 위탁 수하물로 보내도 되나요?">
                <button type="submit" class="rounded-lg bg-[#0F4C81] px-4 py-2 text-sm font-bold text-white disabled:opacity-60"
                        :disabled="asking || question.trim().length < 2">{{ asking ? '답변 중…' : '질문' }}</button>
            </form>
            <p v-if="answerError" role="alert" class="mt-2 text-sm text-[#B91C1C]">{{ answerError }}</p>
            <ul v-if="answers.length" class="mt-3 space-y-3">
                <li v-for="(item, index) in answers" :key="index" class="rounded-xl bg-slate-50 p-3 text-sm">
                    <p class="font-bold text-slate-900">Q. {{ item.question }}</p>
                    <p class="mt-1 text-slate-700">
                        <span class="mr-2 rounded bg-[#EFF6FF] px-1.5 py-0.5 text-xs font-bold text-[#0F4C81]">{{ item.status === 'OK' ? 'AI 답변' : '대체 문구' }}</span>{{ item.answer }}
                    </p>
                </li>
            </ul>
        </section>

        <SaveTrip v-if="showSave && saveRequest" :request="saveRequest"
                  :initial-title="savedPlan?.title ?? ''" :trip-id="savedPlan?.id ?? null" :trip-version="savedPlan?.version ?? null" />
    </article>
</template>
