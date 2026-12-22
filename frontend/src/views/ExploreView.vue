<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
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
import { readCoolerPreference } from '../explore/coolerPreference.js'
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
const routeEditor = ref(null)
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
const restoredReportDraft = route.query.resume === 'report' && Boolean(auth.accessToken) && restoreExploreDraft(draft)
if (!restoredReportDraft) clearExploreDraft()
draft.step = restoredReportDraft ? 5 : 1
const saving = ref(false)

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

const quickSteps = ref(null)
const reviewing = ref(false)
const manualEntry = ref(false)

async function applyQuickSetup(steps) {
    quickSteps.value = steps
    await openStep(steps[0])
    if (draft.step === 5 && steps[1] !== 'edit') await calculate()
}

function advance() {
    if (draft.step === 1 && (!draft.plan.origin || !draft.plan.destination)) {
        validation.value = '약을 들고 이동할 출발지와 도착지를 모두 지정해 주세요.'
        return
    }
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
    document.getElementById('travel-step-heading')?.focus({ preventScroll: true })
    window.scrollTo({ top: 0 })
}

function saveReportDraft() {
    return saveExploreDraft({
        plan: draft.plan,
        nextWaypointId: draft.nextWaypointId,
        automaticPickup: draft.automaticPickup,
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
    draft.plan.waypoints = draft.plan.waypoints.filter(stop => stop.place)
    const coolingError = validateCoolingConditions(draft.plan)
    if (draft.plan.cooler === 'custom' && coolingError) {
        await openStep(4)
        validation.value = coolingError
        return
    }
    for (const index of [1, 2, 3, 4]) {
        const priors = validateStep(index, draft.plan)
        if (priors) {
            if (index === 1) await openStep(1)
            if (index === 2 && (!draft.plan.origin || !draft.plan.destination)) {
                await routeEditor.value?.openCatalog(draft.plan.origin ? 'destination' : 'origin')
            }
            if (index === 4) showSchedule.value = true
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
            <ExploreQuestions :step="draft.step" @manual="manualEntry = $event; validation = ''; quickSteps = null" @quick-setup="applyQuickSetup" @reviewing="reviewing = $event"/>
            <p v-if="validation" role="alert" class="travel-alert">{{ validation }}</p>
        </div>

        <div v-else class="travel-route-body" :inert="saving">
            <ExploreRoute ref="routeEditor" @toggle-schedule="showSchedule = !showSchedule"/>
            <section v-if="showSchedule" class="travel-route-settings" aria-label="항공편 · 세부 설정">
                <h2 class="font-semibold">항공편 · 세부 설정</h2>
                <ExploreSchedule v-model="draft.plan"/>
                <label v-if="draft.plan.mode === 'BRING_RETURN'" class="travel-carry-label">
                    동선 출발 전 이미 지참한 시간 (분)
                    <input v-model.number="draft.plan.carriedMinutes" type="number" min="0" step="1">
                </label>
            </section>
            <p v-if="validation" role="alert" class="travel-alert">{{ validation }}</p>
            <p v-if="failed" role="alert" class="travel-alert">계산 결과를 가져오지 못했어요. 잠시 후 다시 시도해 주세요.</p>
        </div>

        <div v-if="draft.step !== 1 || manualEntry" class="travel-navigation">
            <div>
                <button type="button" class="travel-secondary" :disabled="draft.step === 1 || busy"
                        @click="openStep(draft.step - 1)">← 이전 질문</button>
                <button v-if="draft.step < 5" type="button" class="travel-primary" :disabled="reviewing" @click="advance">다음으로 →</button>
                <button v-else type="button" class="travel-primary travel-report-button" :disabled="busy" @click="calculate">
                    {{ saving ? '일정 저장 중…' : busy ? '계산 중…' : '내 맞춤 안전 리포트 보기 →' }}
                </button>
            </div>
        </div>

        <NewsList/>
    </main>
</template>
