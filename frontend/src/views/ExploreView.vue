<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import NewsList from '../news/NewsList.vue'
import { travelCity } from '../explore/travelCities.js'
import ExploreQuestions from '../explore/ExploreQuestions.vue'
import ExploreRoute from '../explore/ExploreRoute.vue'
import ExploreSchedule from '../explore/ExploreSchedule.vue'
import { useExploreReport } from '../explore/useExploreReport.js'
import { saveTrip } from '../api/trips.js'
import { cities, missingCoordinates, simulationRequest, validateCoolingConditions, validateStep } from '../explore/plan.js'
import { clearExploreDraft, restoreExploreDraft, saveExploreDraft } from '../explore/exploreDraft.js'
import { useExplorePlan } from '../explore/useExplorePlan.js'
import { useAuthStore } from '../stores/auth.js'
import { writeCurrentReport } from '../simulator/currentReport.js'
import '../explore/travel-check.css'

const steps = [
    { label: '여행지 · 시각', title: '약을 어디서부터 어디까지 들고 가세요?', detail: '집에서 호텔까지, 병원에서 숙소까지처럼 약을 들고 이동하는 한 구간만 알려 주세요.' },
    { label: '약 준비 방식', title: '약은 어떻게 준비하실 예정인가요?', detail: '약을 지참하는지 현지에서 수령하는지에 맞춰 보냉이 필요한 구간을 계산해요.' },
    { label: '약 종류 · 상태', title: '어떤 약을, 어떤 상태로 가져가시나요?', detail: '여행 계획에 약 종류와 개봉 여부를 기록해 주세요.' },
    { label: '보냉 파우치', title: '어떤 보냉 가방을 쓰실 계획인가요?', detail: '사용할 보냉 장비를 선택하면 시뮬레이션 조건을 채워 드려요.' },
    { label: '지도 · 동선' },
]
const draft = useExplorePlan()
const auth = useAuthStore()
const shownStep = computed(() => steps[draft.step - 1])
const validation = ref('')
const highlightMissing = ref(false)
const highlightPickup = ref(false)
const blockerBar = ref(null)
const blockerPulse = ref(false)
const routeEditor = ref(null)
let pulseTimer

function pulseBlockers() {
    blockerPulse.value = false
    clearTimeout(pulseTimer)
    void nextTick(() => {
        blockerPulse.value = true
        blockerBar.value?.scrollIntoView?.({ behavior: 'smooth', block: 'nearest' })
        pulseTimer = setTimeout(() => { blockerPulse.value = false }, 1200)
    })
}

onBeforeUnmount(() => clearTimeout(pulseTimer))
const calculation = useExploreReport(() => draft.plan)
const { report, failed, needsLogin } = calculation
const busy = computed(() => saving.value || calculation.busy.value)
const showSchedule = ref(false)
const reportContext = computed(() => ({
    plan: simulationRequest(draft.plan),
    medicine: draft.plan.medicine,
    opened: draft.plan.opened,
    quantity: draft.plan.quantity,
    cooler: draft.plan.cooler,
}))

const route = useRoute()
const router = useRouter()
const startEndpoint = route.query.start === 'destination' && travelCity(route.query.city)
    ? 'destination' : ''
const restoredReportDraft = route.query.resume === 'report' && Boolean(auth.accessToken) && restoreExploreDraft(draft)
if (!restoredReportDraft) clearExploreDraft()
draft.step = restoredReportDraft ? 5 : 1
const saving = ref(false)

watch(() => route.query.city, city => {
    const code = travelCity(city)
    if (code && code !== draft.plan.cityCode) draft.setCity(code)
}, { immediate: true })

if (!draft.plan.cityCode) draft.setCity('TOKYO')

watch(() => draft.plan.cityCode, city => {
    if (city !== travelCity(route.query.city)) {
        router.replace({ query: { ...route.query, city }, hash: route.hash })
    }
})

watch(() => draft.plan, () => {
    validation.value = ''
    if (draft.plan.origin && draft.plan.destination) highlightMissing.value = false
    if (draft.plan.pickupId) highlightPickup.value = false
}, { deep: true })

const step5Blockers = computed(() => {
    const items = []
    if (!draft.plan.origin) items.push({ key: 'origin', label: '출발지 선택', fix: () => routeEditor.value?.openCatalog('origin') })
    if (!draft.plan.destination) items.push({ key: 'destination', label: '도착지 선택', fix: () => routeEditor.value?.openCatalog('destination') })
    const filledStops = draft.plan.waypoints.filter(stop => stop.place)
    if (draft.plan.mode === 'PICKUP_RETURN' && !filledStops.length) {
        items.push({ key: 'pickup-add', label: '약 수령 경유지 추가', fix: () => routeEditor.value?.addPickupSlot() })
    } else if (draft.plan.mode === 'PICKUP_RETURN' && !filledStops.some(stop => stop.id === draft.plan.pickupId)) {
        items.push({ key: 'pickup-select', label: '수령지 지정', fix: () => { highlightPickup.value = true; routeEditor.value?.openRouteTab() } })
    }
    const missing = missingCoordinates(draft.plan)
    if (missing.length) items.push({ key: 'coords', label: '좌표 확인 (' + missing.join(', ') + ')', fix: () => routeEditor.value?.openRouteTab() })
    const step4Error = validateStep(4, draft.plan)
    if (step4Error) items.push({ key: 'schedule', label: '출발·항공·보냉 조건 확인', fix: () => { showSchedule.value = true; validation.value = step4Error } })
    return items
})

const quickSteps = ref(null)
const reviewing = ref(false)
const manualEntry = ref(false)
// AI가 동선을 확정하면 지도 화면을 거치지 않고 곧바로 리포트를 만든다.
const reportPending = ref(false)

async function applyQuickSetup(steps) {
    quickSteps.value = steps
    if (steps[0] === 5 && steps[1] !== 'edit') {
        reportPending.value = true
        try {
            await openStep(5)
            await calculate()
        } finally {
            reportPending.value = false
        }
        return
    }
    await openStep(steps[0])
}

function advance() {
    if (draft.step === 1 && (!draft.plan.origin || !draft.plan.destination)) {
        highlightMissing.value = true
        const missingNames = [!draft.plan.origin && '출발지', !draft.plan.destination && '도착지'].filter(Boolean).join('와 ')
        validation.value = missingNames + '를 먼저 선택해 주세요. 아래 검색이나 지도 버튼으로 지정할 수 있어요.'
        return
    }
    if (draft.step === 1 && !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(draft.plan.departureAt ?? '')) {
        validation.value = '출발 날짜와 시각을 모두 입력해 주세요.'
        return
    }
    highlightMissing.value = false
    const target = draft.step + 1
    openStep(target)
}

async function openStep(target) {
    if (target === 5 && draft.step === 4) {
        validation.value = validateCoolingConditions(draft.plan)
        if (validation.value) return
    }
    draft.step = target
    validation.value = ''
    calculation.invalidate()
    await nextTick()
    document.querySelector('.travel-progress-top button[aria-current="step"]')?.scrollIntoView?.({ inline: 'center', block: 'nearest' })
    document.getElementById('travel-step-heading')?.focus({ preventScroll: true })
    window.scrollTo({ top: 0 })
}

function saveReportDraft() {
    return saveExploreDraft({
        plan: draft.plan,
        nextWaypointId: draft.nextWaypointId,
        automaticPickup: draft.automaticPickup,
        aiImported: draft.aiImported,
    })
}

async function goToLoginForReport() {
    if (!saveReportDraft()) {
        validation.value = '일정을 임시 보관할 수 없어요. 브라우저 저장소를 허용한 뒤 다시 시도해 주세요.'
        return
    }
    await router.push({ name: 'login', query: { intent: 'report' } })
}

async function calculate() {
    if (busy.value) return
    // 비어 있는 선택 칸은 실제 방문지가 아니다.
    const filled = draft.plan.waypoints.filter(stop => stop.place)
    const pruned = filled.length !== draft.plan.waypoints.length
    if (pruned) draft.plan.waypoints = filled
    const coolingError = validateCoolingConditions(draft.plan)
    if (draft.plan.cooler === 'custom' && coolingError) {
        await openStep(4)
        await nextTick()
        validation.value = coolingError
        return
    }
    for (const index of [1, 2, 3, 4]) {
        const priors = validateStep(index, draft.plan)
        if (priors) {
            if (index === 1) await openStep(1)
            if (index === 2 && (!draft.plan.origin || !draft.plan.destination)) {
                await routeEditor.value?.openCatalog(draft.plan.origin ? 'destination' : 'origin')
            } else if (index === 2 && draft.plan.mode === 'PICKUP_RETURN' && !draft.plan.waypoints.length) {
                routeEditor.value?.addPickupSlot()
            }
            if (index === 3) {
                if (draft.plan.mode === 'PICKUP_RETURN' && !draft.plan.waypoints.some(({ id }) => id === draft.plan.pickupId)) {
                    highlightPickup.value = true
                    routeEditor.value?.openRouteTab()
                } else if (draft.plan.mode === 'BRING_RETURN' && (!Number.isInteger(draft.plan.carriedMinutes) || draft.plan.carriedMinutes < 0)) {
                    showSchedule.value = true
                } else {
                    routeEditor.value?.openRouteTab()
                }
            }
            if (index === 4) showSchedule.value = true
            await nextTick()
            validation.value = priors
            if (index >= 2) pulseBlockers()
            return
        }
    }
    const missing = missingCoordinates(draft.plan)
    if (missing.length) {
        validation.value = '이동 시간을 계산하려면 좌표가 필요해요. 장소 검색에서 좌표가 있는 후보를 선택해 주세요. · ' + missing.join(', ')
        pulseBlockers()
        return
    }

    validation.value = ''
    if (!auth.accessToken) {
        await goToLoginForReport()
        return
    }
    if (restoredReportDraft) {
        saving.value = true
        const { plan, ...personalization } = reportContext.value
        try {
            const saved = await saveTrip(cities[plan.cityCode] + ' 콜드트립 일정', plan, personalization)
            clearExploreDraft()
            if (route.name === 'explore') {
                await router.replace({ path: '/simulator', query: { planId: String(saved.id) } })
            }
        } catch (error) {
            if ([401, 403].includes(error.response?.status)) await goToLoginForReport()
            else validation.value = '일정 저장을 확인하지 못했어요. 내 일정을 확인한 뒤 다시 시도해 주세요.'
        } finally {
            saving.value = false
        }
        return
    }
    if (await calculation.calculate(auth.accessToken)) {
        const stored = writeCurrentReport({
            request: reportContext.value.plan,
            report: report.value,
            personalization: {
                medicine: reportContext.value.medicine,
                opened: reportContext.value.opened,
                quantity: reportContext.value.quantity,
                cooler: reportContext.value.cooler,
            },
        })
        if (!stored) {
            validation.value = '현재 리포트를 열지 못했어요. 브라우저 저장소를 허용한 뒤 다시 시도해 주세요.'
            return
        }
        clearExploreDraft()
        await router.push({ path: '/simulator', query: { current: '1' } })
    } else if (needsLogin.value) {
        await goToLoginForReport()
    }
}

onMounted(async () => {
    if (!restoredReportDraft || !auth.accessToken) return
    await router.replace({ name: 'explore', query: { city: draft.plan.cityCode } })
    await calculate()
})
</script>

<template>
    <main class="travel-check">
        <nav class="travel-progress" aria-label="여행 안전 체크 단계">
            <div class="travel-progress-inner">
                <div class="travel-progress-top">
                    <ol>
                        <li v-for="(item, index) in steps" :key="item.label">
                            <button type="button" :aria-current="index + 1 === draft.step ? 'step' : undefined"
                                    :class="{ complete: index + 1 < draft.step }" :disabled="busy || reviewing" @click="openStep(index + 1)">
                                <span v-if="index + 1 < draft.step" aria-hidden="true">✓</span> {{ item.label }}
                            </button>
                        </li>
                    </ol>
                    <span class="travel-progress-count">{{ draft.step }} / {{ steps.length }}</span>
                </div>
                <div class="travel-progress-track" aria-hidden="true"><span :style="{ width: draft.step / steps.length * 100 + '%' }"></span></div>
            </div>
        </nav>

        <div v-if="draft.step < 5" class="travel-step-body">
            <header class="travel-step-heading">
                <h1 id="travel-step-heading" tabindex="-1">{{ shownStep.title }}</h1>
                <p>{{ shownStep.detail }}</p>
            </header>
            <p v-if="quickSteps" class="travel-question travel-panel mb-4" role="status">
                조건을 적용했어요. {{ draft.step === 1 ? '여행지와 출발 시각, 출발지와 도착지를 확인해 주세요.' : '다음 항목을 확인해 주세요. ' + shownStep.label }}
            </p>
            <ExploreQuestions :step="draft.step" :highlight-missing="highlightMissing" :start-endpoint="startEndpoint"
                              @manual="manualEntry = $event; validation = ''; quickSteps = null; highlightMissing = false"
                              @quick-setup="applyQuickSetup" @reviewing="reviewing = $event"/>
            <p v-if="validation" role="alert" class="travel-alert">{{ validation }}</p>
        </div>

        <div v-else class="travel-route-body" :inert="saving">
            <section v-if="reportPending" class="travel-report-pending" role="status" aria-live="polite">
                <span class="travel-report-pending-spinner" aria-hidden="true"></span>
                <strong>안전 리포트를 만들고 있어요…</strong>
                <p>확정한 동선으로 구간별 예상 온도를 계산하는 중입니다. 잠시만 기다려 주세요.</p>
            </section>
            <template v-else>
                <ExploreRoute ref="routeEditor" :highlight-pickup="highlightPickup" @toggle-schedule="showSchedule = !showSchedule"/>
                <section v-if="showSchedule" class="travel-route-settings" aria-label="항공편 · 세부 설정">
                    <h2 class="font-semibold">항공편 · 세부 설정</h2>
                    <ExploreSchedule v-model="draft.plan"/>
                    <label v-if="draft.plan.mode === 'BRING_RETURN'" class="travel-carry-label">
                        동선 출발 전 이미 지참한 시간 (분)
                        <input v-model.number="draft.plan.carriedMinutes" type="number" min="0" step="1">
                    </label>
                </section>
                <p v-if="validation && !step5Blockers.length" role="alert" class="travel-alert">{{ validation }}</p>
                <p v-if="failed" role="alert" class="travel-alert">계산 결과를 가져오지 못했어요. 잠시 후 다시 시도해 주세요.</p>
            </template>
        </div>

        <div v-if="draft.step === 5 && !reportPending && step5Blockers.length" ref="blockerBar"
             class="travel-blocker-bar" :class="{ 'is-pulsing': blockerPulse }" role="alert" aria-live="assertive">
            <span>리포트를 열려면 다음 항목이 필요해요:</span>
            <button v-for="item in step5Blockers" :key="item.key" type="button" @click="item.fix">{{ item.label }}</button>
        </div>
        <p v-else-if="draft.step === 5 && !reportPending && !auth.accessToken" class="travel-login-hint">
            로그인 후 이 일정이 계정에 저장되고 안전 리포트가 바로 열려요.
        </p>

        <div v-if="draft.step !== 1 || manualEntry" class="travel-navigation">
            <div>
                <button type="button" class="travel-secondary" :disabled="draft.step === 1 || busy"
                        @click="openStep(draft.step - 1)">← 이전 질문</button>
                <button v-if="draft.step < 5" type="button" class="travel-primary" :disabled="reviewing" @click="advance">다음으로 →</button>
                <button v-else type="button" class="travel-primary travel-report-button" :disabled="busy || reportPending" @click="calculate">
                    {{ saving ? '일정 저장 중…' : busy || reportPending ? '리포트 만드는 중…' : '내 맞춤 안전 리포트 보기 →' }}
                </button>
            </div>
        </div>

        <NewsList :city-code="draft.plan.cityCode"/>
    </main>
</template>
