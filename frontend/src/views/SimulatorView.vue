<script setup>
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import AirportDeadlineNotice from '../components/AirportDeadlineNotice.vue'
import RouteCoach from '../components/RouteCoach.vue'
import ReportPanel from '../components/ReportPanel.vue'
import SaveTrip from '../components/SaveTrip.vue'
import TemperatureCurve from '../components/TemperatureCurve.vue'
import SimulationComparison from '../components/SimulationComparison.vue'
import { routeCoachExample } from '../simulator/routeCoachExample.js'
import { useSimulator } from '../simulator/useSimulator.js'

const { stay, report, comparedRequest, busy, error, example, scenario, beforeMinutes, afterMinutes, clearReport,
    loadingPlan, savedPlan, coachIndex, canSave, compare, loadTokyoExample, loadBusanExample, loadSavedPlan,
    applyAlternative } = useSimulator()
const route = useRoute()
const busan = computed(() => scenario.value === 'BUSAN')
const tokyoExampleActive = computed(() => !savedPlan.value && scenario.value === 'TOKYO')
const busanExampleActive = computed(() => !savedPlan.value && busan.value)
const cityNames = { BUSAN: '부산', TOKYO: '도쿄', FUKUOKA: '후쿠오카', OSAKA: '오사카', BANGKOK: '방콕', PARIS: '파리' }
const heading = computed(() => savedPlan.value?.title ?? (busan.value ? '부산 실내 대안 비교' : '체류 시간에 따른 온도 변화'))
const description = computed(() => savedPlan.value
    ? `내 저장 계획 v${savedPlan.value.version} · ${cityNames[scenario.value] ?? scenario.value}`
    : busan.value ? '부산 예시 일정 · 해운대 야외 체류를 실내 장소로 교체' : '도쿄 예시 일정 · 12월 16일 현지 수령 · 13시 출발편')
const coachPlanId = computed(() => savedPlan.value?.id ?? routeCoachExample.planId)
const coachPlanVersion = computed(() => savedPlan.value?.version ?? routeCoachExample.planVersion)
function coolerFromConditions(conditions) {
    const minutes = conditions?.packMinutes
    if (minutes === 0) return 'none'
    if (minutes === 600) return 'medical'
    if (minutes === 480) return 'tumbler'
    return 'ice'
}

const reportContext = computed(() => comparedRequest.value ? {
    plan: comparedRequest.value,
    medicine: 'other',
    opened: false,
    quantity: 1,
    cooler: coolerFromConditions(comparedRequest.value.conditions),
} : null)
const coachQuestion = computed(() => savedPlan.value
    ? `${cityNames[scenario.value] ?? scenario.value}에서 야외 체류를 줄이고 싶어요`
    : routeCoachExample.question)

watch(() => route.query.planId, value => {
    const planId = Number(value)
    if (Number.isInteger(planId) && planId > 0) loadSavedPlan(planId)
}, { immediate: true })
</script>

<template>
    <main class="min-h-screen bg-linear-to-b from-teal-50 to-white text-slate-900">
        <article class="mx-auto max-w-3xl px-5 py-10">
            <nav class="flex items-center justify-between font-bold text-teal-800">
                <RouterLink to="/">← ColdTrip</RouterLink>
                <RouterLink to="/my-trips">내 안전 일정 →</RouterLink>
            </nav>
            <h1 class="mt-10 text-3xl font-bold tracking-tight">{{ heading }}</h1>
            <p class="mt-3 text-slate-600">{{ description }}</p>
            <div class="mt-5 flex flex-wrap gap-2" aria-label="예시 시나리오">
                <button type="button" class="rounded-lg border px-3 py-1.5 text-sm font-bold" :class="tokyoExampleActive ? 'border-teal-800 bg-teal-800 text-white' : 'border-slate-300 bg-white'" :aria-pressed="tokyoExampleActive" @click="loadTokyoExample">도쿄 온도 비교</button>
                <button type="button" class="rounded-lg border px-3 py-1.5 text-sm font-bold" :class="busanExampleActive ? 'border-teal-800 bg-teal-800 text-white' : 'border-slate-300 bg-white'" :aria-pressed="busanExampleActive" @click="loadBusanExample">부산 실내 대안</button>
            </div>
            <form class="my-7 flex flex-wrap items-end gap-4 border-y border-teal-800/25 py-5" @submit.prevent="compare">
                <label>기존 {{ beforeMinutes }}분에서
                    <input v-model.number="stay" type="number" min="1" max="120" required
                        class="w-20 rounded border bg-white p-2 text-center font-bold"
                        :disabled="busy || loadingPlan" @input="clearReport"> 분으로 변경
                </label>
                <button class="rounded-lg bg-teal-800 px-5 py-3 font-bold text-white disabled:opacity-60" :disabled="busy || loadingPlan">
                    {{ loadingPlan ? '계획 불러오는 중…' : busy ? '계산 중…' : '변경 전후 비교' }}
                </button>
            </form>
            <p v-if="error" role="alert">{{ error }}</p>
            <p v-if="loadingPlan" class="rounded-xl bg-teal-50 px-4 py-3 text-sm font-semibold text-teal-900" role="status">저장한 계획과 동선을 불러오는 중…</p>
            <section v-if="report" aria-live="polite">
                <p v-if="report.degradedMode || report.before?.degradedMode" class="mb-4 text-amber-900">일부 데이터에 대체값을 사용했습니다.</p>
                <p v-if="example" class="mb-3 font-semibold text-teal-900">화면 예시 · 실제 계산 전입니다.</p>
                <AirportDeadlineNotice :report="report" />
                <TemperatureCurve :samples="report.samples" :before="report.before?.samples ?? []" />
                <SimulationComparison :report="report" :stay="afterMinutes"
                    :before-label="'기존 ' + beforeMinutes + '분'" :after-label="'변경 ' + afterMinutes + '분'" />
                <SaveTrip v-if="comparedRequest && canSave" :request="comparedRequest"
                    :initial-title="savedPlan?.title ?? ''" :trip-id="savedPlan?.id ?? null"
                    :trip-version="savedPlan?.version ?? null" />
            </section>
            <ReportPanel v-if="report && reportContext" :report="report" :context="reportContext" :editable="false" />
            <RouteCoach v-if="coachIndex >= 0 && !loadingPlan"
                :key="coachPlanId + '-' + coachPlanVersion"
                :city="scenario"
                :plan-id="coachPlanId"
                :plan-version="coachPlanVersion"
                :replace-stop-index="coachIndex"
                :initial-question="coachQuestion"
                :plan-request="savedPlan?.request ?? null"
                :saved-plan="Boolean(savedPlan)"
                :plan-title="savedPlan?.title ?? ''"
                :apply-alternative="applyAlternative" />
            <p class="mt-6 text-sm text-slate-600">보관 기준 2~8°C를 가정한 모의 계산입니다. 실제 보관은 제품별 안내를 따르세요.</p>
        </article>
    </main>
</template>
