<script setup>
import { computed, toRaw, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import RouteCoach from '../components/RouteCoach.vue'
import ReportPanel from '../components/ReportPanel.vue'
import { coolers } from '../explore/prototypeOptions.js'
import { routeCoachExample } from '../simulator/routeCoachExample.js'
import { createBusanRequest } from '../simulator/busanExample.js'
import { createTokyoRequest } from '../simulator/tokyoExample.js'
import { useSimulator } from '../simulator/useSimulator.js'

const { stay, report, comparedRequest, error, scenario,
    loadingPlan, savedPlan, dirty, coachIndex, canSave, personalization, recalculateCurrent,
    loadSavedPlan, loadCurrentReport, applyAlternative } = useSimulator()
const route = useRoute()
const router = useRouter()
const busan = computed(() => scenario.value === 'BUSAN')
const cityNames = { BUSAN: '부산', TOKYO: '도쿄', FUKUOKA: '후쿠오카', OSAKA: '오사카', BANGKOK: '방콕', PARIS: '파리' }
const coachPlanId = computed(() => savedPlan.value?.id ?? routeCoachExample.planId)
const coachPlanVersion = computed(() => savedPlan.value?.version ?? routeCoachExample.planVersion)
function coolerFromConditions(conditions) {
    const minutes = conditions?.packMinutes
    if (minutes === 0) return 'none'
    if (minutes === 600) return 'medical'
    if (minutes === 480) return 'tumbler'
    return 'ice'
}

const activeRequest = computed(() => comparedRequest.value ?? (busan.value
    ? createBusanRequest(stay.value)
    : createTokyoRequest(stay.value)))
const reportContext = computed(() => ({
    plan: activeRequest.value,
    medicine: personalization.value?.medicine ?? null,
    opened: personalization.value?.opened ?? null,
    quantity: personalization.value?.quantity ?? null,
    cooler: personalization.value?.cooler ?? coolerFromConditions(activeRequest.value?.conditions),
}))
const reportStops = computed(() => (activeRequest.value?.route?.itinerary?.stops ?? []).map((stop, index) => ({
    id: stop.placeId ?? index,
    stayMinutes: stop.stayMinutes,
    photo: stop.imageUrl,
    place: {
        title: stop.title ?? `경유지 ${index + 1}`,
        kind: stop.placeType ?? 'OUTDOOR',
        placeId: stop.placeId,
    },
})))
const coachQuestion = computed(() => savedPlan.value
    ? `${cityNames[scenario.value] ?? scenario.value}에서 야외 체류를 줄이고 싶어요`
    : routeCoachExample.question)

async function editRequest(mutator) {
    const request = structuredClone(toRaw(comparedRequest.value ?? activeRequest.value))
    mutator(request)
    error.value = ''
    return recalculateCurrent(request)
}

async function changeCooler(id) {
    const gear = coolers.find(item => item.id === id)
    if (!gear) return false
    const changed = await editRequest(request => {
        request.conditions = { ...request.conditions, packMinutes: gear.minutes, packC: gear.temp, halfMinutes: gear.half }
    })
    if (changed) personalization.value = { ...(personalization.value ?? {}), cooler: id }
    return changed
}

function trimOutdoor(minutes) {
    const index = reportStops.value.findIndex(stop => stop.place.kind === 'OUTDOOR' || stop.place.placeType === 'OUTDOOR')
    if (index < 0) return Promise.resolve(false)
    return changeStay({ index, delta: -minutes })
}

function moveStop({ index, delta }) {
    return editRequest(request => {
        const stops = request.route.itinerary.stops
        const target = index + delta
        if (target < 0 || target >= stops.length) return
        const pickup = request.mode === 'PICKUP_RETURN' ? stops[request.route.pickupIndex] : null
        const [moved] = stops.splice(index, 1)
        stops.splice(target, 0, moved)
        if (pickup) request.route.pickupIndex = stops.indexOf(pickup)
    })
}

function removeStop(index) {
    if (activeRequest.value.mode === 'PICKUP_RETURN' && index === activeRequest.value.route.pickupIndex) {
        error.value = '수령지는 삭제하기 전에 다른 경유지를 수령지로 지정해 주세요.'
        return Promise.resolve(false)
    }
    return editRequest(request => {
        request.route.itinerary.stops.splice(index, 1)
        if (request.route.pickupIndex != null && index < request.route.pickupIndex) request.route.pickupIndex -= 1
    })
}

function changeStay({ index, delta }) {
    return editRequest(request => {
        const stop = request.route.itinerary.stops[index]
        if (stop) stop.stayMinutes = Math.max(0, stop.stayMinutes + delta)
    })
}

function addPlace(place) {
    if (!Number.isFinite(place?.lat) || !Number.isFinite(place?.lng)) return Promise.resolve(false)
    return editRequest(request => {
        request.route.itinerary.stops.push({
            location: { latitude: place.lat, longitude: place.lng },
            stayMinutes: 30,
            placeId: Number.isInteger(place.placeId) ? place.placeId : null,
            title: place.title,
            placeType: place.kind ?? place.placeType ?? place.category ?? null,
            imageUrl: place.photo?.url ?? place.imageUrl ?? null,
        })
    })
}

function changeScenario(patch) {
    return editRequest(request => {
        request.modifiers = {
            flightDelayHours: 0,
            heatwaveDeltaC: 0,
            securityDelayMinutes: 0,
            ...request.modifiers,
            ...patch,
        }
    })
}

function restart() {
    return router.push({ path: '/explore', query: { city: scenario.value } })
}

function handleSaved(saved) {
    if (!saved?.id) return
    savedPlan.value = {
        id: saved.id,
        title: saved.title,
        version: saved.version,
        request: structuredClone(toRaw(comparedRequest.value ?? activeRequest.value)),
    }
    dirty.value = false
    if (String(route.query.planId) !== String(saved.id)) {
        void router.replace({ path: '/simulator', query: { planId: String(saved.id) } })
    }
}

watch(() => [route.query.planId, route.query.current], ([planIdValue, current]) => {
    if (current === '1') {
        loadCurrentReport()
        return
    }
    const planId = Number(planIdValue)
    if (Number.isInteger(planId) && planId > 0) {
        if (savedPlan.value?.id === planId && report.value && !dirty.value) return
        loadSavedPlan(planId)
    }
}, { immediate: true })
</script>

<template>
    <main class="min-h-screen bg-[#F8FAFC] text-slate-900">
        <article class="mx-auto max-w-6xl px-4 py-10 lg:px-8">
            <nav class="report-top-nav" aria-label="리포트 이동">
                <RouterLink to="/" class="report-top-nav-button">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                        <path d="M14.5 5.5 8 12l6.5 6.5" />
                    </svg>
                    ColdTrip
                </RouterLink>
                <RouterLink to="/my-trips" class="report-top-nav-button">
                    내 콜드트립 일정
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                        <path d="M9.5 5.5 16 12l-6.5 6.5" />
                    </svg>
                </RouterLink>
            </nav>
            <p v-if="error" class="mt-4 rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm font-semibold text-amber-900" role="alert">{{ error }}</p>
            <p v-if="loadingPlan" class="rounded-xl bg-[#EFF6FF] px-4 py-3 text-sm font-semibold text-[#0F4C81]" role="status">저장한 계획과 동선을 불러오는 중…</p>

            <ReportPanel v-if="report" :report="report" :context="reportContext" :stops="reportStops" :editable="true"
                :show-save="canSave" :save-request="comparedRequest" :saved-plan="savedPlan"
                @change-cooler="changeCooler" @trim-outdoor="trimOutdoor" @move-stop="moveStop"
                @remove-stop="removeStop" @change-stay="changeStay" @add-place="addPlace"
                @scenario-change="changeScenario" @restart="restart" @saved="handleSaved" />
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

<style scoped>
.report-top-nav {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
}

.report-top-nav-button {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    height: 38px;
    padding: 0 15px;
    border: 1px solid var(--line);
    border-radius: 999px;
    background: var(--surface);
    color: var(--ink-muted);
    font-size: var(--fs-small);
    font-weight: var(--fw-semibold);
    line-height: 1;
    letter-spacing: normal;
    white-space: nowrap;
    box-shadow: 0 1px 2px rgb(15 23 42 / 5%);
    transition: color 140ms ease, border-color 140ms ease, background-color 140ms ease, box-shadow 140ms ease;
}

.report-top-nav-button svg {
    width: 15px;
    height: 15px;
    flex: none;
    transition: transform 140ms ease;
}

.report-top-nav-button:hover {
    border-color: var(--brand);
    background: var(--brand-soft);
    color: var(--brand);
    box-shadow: 0 2px 6px rgb(15 76 129 / 12%);
}

.report-top-nav-button:first-child:hover svg { transform: translateX(-2px); }
.report-top-nav-button:last-child:hover svg { transform: translateX(2px); }
</style>
