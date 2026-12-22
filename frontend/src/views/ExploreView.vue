<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import NewsList from '../news/NewsList.vue'
import { travelCity } from '../explore/travelCities.js'
import ReportPanel from '../components/ReportPanel.vue'
import ExploreQuestions from '../explore/ExploreQuestions.vue'
import ExploreRoute from '../explore/ExploreRoute.vue'
import ExploreSchedule from '../explore/ExploreSchedule.vue'
import { useExploreReport } from '../explore/useExploreReport.js'
import { missingCoordinates, simulationRequest, validateStep } from '../explore/plan.js'
import { findOutdoorTrimTarget } from '../report/reportActions.js'
import { removeWaypoint } from '../explore/waypointActions.js'
import { clearExploreDraft, restoreExploreDraft, saveExploreDraft } from '../explore/exploreDraft.js'
import { useExplorePlan } from '../explore/useExplorePlan.js'
import { readCoolerPreference } from '../explore/coolerPreference.js'
import { useAuthStore } from '../stores/auth.js'
import '../explore/travel-check.css'

const steps = [
    { label: '여행지 · 시각', title: '어디로, 몇 시쯤 출발하시나요?', detail: '여행지 기온과 비행·이동 시간을 바탕으로 약 온도를 미리 계산해 드려요.' },
    { label: '약 준비 방식', title: '약은 어떻게 준비하실 예정인가요?', detail: '약을 지참하는지 현지에서 수령하는지에 맞춰 보냉이 필요한 구간을 계산해요.' },
    { label: '약 종류 · 상태', title: '어떤 약을, 어떤 상태로 가져가시나요?', detail: '여행 계획에 약 종류와 개봉 여부를 기록해 주세요.' },
    { label: '보냉 파우치', title: '어떤 보냉 가방을 쓰실 계획인가요?', detail: '사용할 보냉 장비를 선택하면 시뮬레이션 조건을 채워 드려요.' },
    { label: '지도 · 동선' },
]
const draft = useExplorePlan()
const auth = useAuthStore()
const shownStep = computed(() => steps[draft.step - 1])
const validation = ref('')
const routeEditor = ref(null)
const calculation = useExploreReport(() => draft.plan)
const { report, busy, failed, needsLogin } = calculation
const resultSection = ref(null)
const showSchedule = ref(false)
const reportContext = computed(() => ({
    plan: simulationRequest(draft.plan),
    medicine: draft.plan.medicine,
    opened: draft.plan.opened,
    quantity: draft.plan.quantity,
    cooler: draft.plan.cooler,
}))
const reportStops = computed(() => draft.plan.waypoints.map(stop => ({
    id: stop.id, place: stop.place, stayMinutes: stop.stayMinutes,
})))

const route = useRoute()
const router = useRouter()
const restoredReportDraft = restoreExploreDraft(draft)

// 로그인 사용자가 설정한 기본 보냉 키트를, 직접 바꾸지 않았고 복원된 초안도 없을 때만 적용한다.
watch(() => auth.profile?.email, email => {
    if (!email || restoredReportDraft || draft.coolerTouched) return
    draft.applyCoolerPreference(readCoolerPreference(email))
}, { immediate: true })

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
}, { deep: true })

async function openStep(target) {
    draft.step = target
    validation.value = ''
    calculation.invalidate()
    await nextTick()
    document.getElementById('travel-step-heading')?.focus({ preventScroll: true })
    window.scrollTo({ top: 0 })
}

async function recalculate() {
    if (busy.value) return
    const invalid = validateStep(3, draft.plan)
    if (invalid) {
        calculation.invalidate()
        validation.value = invalid
        return
    }
    if (await calculation.calculate(auth.accessToken)) {
        await nextTick()
    }
}

async function changeCooler(id) {
    if (draft.plan.cooler === id) return
    draft.setCooler(id)
    await recalculate()
}

async function trimOutdoor(minutes) {
    const target = findOutdoorTrimTarget(draft.plan.waypoints)
    if (!target) return
    target.stayMinutes = Math.max(10, target.stayMinutes - minutes)
    await recalculate()
}

async function moveStop({ index, delta }) {
    const stops = draft.plan.waypoints
    const target = index + delta
    if (target < 0 || target >= stops.length) return
    const [moved] = stops.splice(index, 1)
    stops.splice(target, 0, moved)
    await recalculate()
}

async function removeStop(index) {
    if (!removeWaypoint(draft.plan, index)) return
    await recalculate()
}

async function changeStay({ index, delta }) {
    const stop = draft.plan.waypoints[index]
    if (!stop) return
    stop.stayMinutes = Math.max(0, stop.stayMinutes + delta)
    await recalculate()
}

async function addPlace(place) {
    if (!Number.isFinite(place?.lat) || !Number.isFinite(place?.lng)) return
    draft.plan.waypoints.push({ id: ++draft.nextWaypointId, place, stayMinutes: 30 })
    await recalculate()
}

async function changeScenario(patch) {
    draft.plan.modifiers = {
        flightDelayHours: 0,
        heatwaveDeltaC: 0,
        securityDelayMinutes: 0,
        ...draft.plan.modifiers,
        ...patch,
    }
    await recalculate()
}

function restart() {
    clearExploreDraft()
    openStep(1)
}

function saveReportDraft() {
    saveExploreDraft({
        plan: draft.plan,
        nextWaypointId: draft.nextWaypointId,
        automaticPickup: draft.automaticPickup,
    })
}

async function goToLoginForReport() {
    saveReportDraft()
    await router.push({ name: 'login', query: { intent: 'report' } })
}

async function calculate() {
    if (busy.value) return
    for (const index of [1, 2, 3, 4]) {
        const priors = validateStep(index, draft.plan)
        if (priors) {
            if (index === 1) await openStep(1)
            if (index === 2 && (!draft.plan.origin || !draft.plan.destination)) {
                await routeEditor.value?.openCatalog(draft.plan.origin ? 'destination' : 'origin')
            }
            if (index >= 3) showSchedule.value = true
            validation.value = priors
            return
        }
    }
    const missing = missingCoordinates(draft.plan)
    if (missing.length) {
        validation.value = '이동 시간을 계산하려면 좌표가 필요해요. 장소 검색에서 좌표가 있는 후보를 선택해 주세요. · ' + missing.join(', ')
        return
    }

    validation.value = ''
    if (!auth.accessToken) {
        await goToLoginForReport()
        return
    }
    if (await calculation.calculate(auth.accessToken)) {
        clearExploreDraft()
        await nextTick()
        if (report.value) {
            resultSection.value?.scrollIntoView({ block: 'start' })
            resultSection.value?.focus({ preventScroll: true })
        }
    } else if (needsLogin.value) {
        await goToLoginForReport()
    }
}

onMounted(async () => {
    if (!restoredReportDraft || !auth.accessToken) return
    await nextTick()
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
                                    :class="{ complete: index + 1 < draft.step }" :disabled="busy" @click="openStep(index + 1)">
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
            <ExploreQuestions :step="draft.step" @quick-setup="openStep(5)"/>
        </div>

        <div v-else class="travel-route-body">
            <ExploreRoute ref="routeEditor" @toggle-schedule="showSchedule = !showSchedule"/>
            <section v-if="showSchedule" class="travel-route-settings" aria-label="공항 수속·귀가 시각과 계산 조건">
                <h2 class="font-semibold">공항 수속·귀가 시각과 계산 조건</h2>
                <ExploreSchedule v-model="draft.plan"/>
                <label v-if="draft.plan.mode === 'BRING_RETURN'" class="travel-carry-label">
                    동선 출발 전 이미 지참한 시간 (분)
                    <input v-model.number="draft.plan.carriedMinutes" type="number" min="0" step="1">
                </label>
            </section>
            <p v-if="validation" role="alert" class="travel-alert">{{ validation }}</p>
            <p v-if="failed" role="alert" class="travel-alert">계산 결과를 가져오지 못했어요. 잠시 후 다시 시도해 주세요.</p>
        </div>

        <div class="travel-navigation">
            <div>
                <button type="button" class="travel-secondary" :disabled="draft.step === 1 || busy"
                        @click="openStep(draft.step - 1)">← 이전 질문</button>
                <button v-if="draft.step < 5" type="button" class="travel-primary" @click="openStep(draft.step + 1)">다음으로 →</button>
                <button v-else type="button" class="travel-primary travel-report-button" :disabled="busy" @click="calculate">
                    {{ busy ? '계산 중…' : '내 맞춤 안전 리포트 보기 →' }}
                </button>
            </div>
        </div>
        <div v-if="draft.step === 5 && report" ref="resultSection" class="travel-report-body" tabindex="-1" aria-live="polite">
            <ReportPanel :report="report" :context="reportContext" :stops="reportStops" :editable="true"
                         :show-save="true" :save-request="reportContext.plan"
                         @change-cooler="changeCooler" @trim-outdoor="trimOutdoor"
                         @move-stop="moveStop" @remove-stop="removeStop" @change-stay="changeStay"
                         @add-place="addPlace" @scenario-change="changeScenario" @restart="restart" />
        </div>
        <NewsList/>
    </main>
</template>
