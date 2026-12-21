<script setup>
import AirportDeadlineNotice from '../components/AirportDeadlineNotice.vue'
import SaveTrip from '../components/SaveTrip.vue'
import TemperatureCurve from '../components/TemperatureCurve.vue'
import SimulationComparison from '../components/SimulationComparison.vue'
import { useSimulator } from '../simulator/useSimulator.js'

const { stay, report, comparedRequest, busy, error, example, clearReport, compare } = useSimulator()
</script>

<template>
    <main class="min-h-screen bg-linear-to-b from-teal-50 to-white text-slate-900">
        <article class="mx-auto max-w-3xl px-5 py-10">
            <nav class="flex items-center justify-between font-bold text-teal-800">
                <RouterLink to="/">← ColdTrip</RouterLink>
                <RouterLink to="/my-trips">내 안전 일정 →</RouterLink>
            </nav>
            <h1 class="mt-10 text-3xl font-bold tracking-tight">체류 시간에 따른 온도 변화</h1>
            <p class="mt-3 text-slate-600">도쿄 예시 일정 · 12월 16일 현지 수령 · 13시 출발편</p>
            <form class="my-7 flex flex-wrap items-end gap-4 border-y border-teal-800/25 py-5" @submit.prevent="compare">
                <label>기존 60분에서
                    <input v-model.number="stay" type="number" min="1" max="120" required
                        class="w-20 rounded border bg-white p-2 text-center font-bold"
                        :disabled="busy" @input="clearReport"> 분으로 변경
                </label>
                <button class="rounded-lg bg-teal-800 px-5 py-3 font-bold text-white disabled:opacity-60" :disabled="busy">
                    {{ busy ? '계산 중…' : '변경 전후 비교' }}
                </button>
            </form>
            <p v-if="error" role="alert">{{ error }}</p>
            <section v-if="report" aria-live="polite">
                <p v-if="report.degradedMode || report.before.degradedMode" class="mb-4 text-amber-900">일부 데이터에 대체값을 사용했습니다.</p>
                <p v-if="example" class="mb-3 font-semibold text-teal-900">화면 예시 · 실제 계산 전입니다.</p>
                <AirportDeadlineNotice :report="report" />
                <TemperatureCurve :samples="report.samples" :before="report.before.samples" />
                <SimulationComparison :report="report" :stay="stay" />
                <SaveTrip v-if="comparedRequest" :request="comparedRequest" />
            </section>
            <p class="mt-6 text-sm text-slate-600">보관 기준 2~8°C를 가정한 모의 계산입니다. 실제 보관은 제품별 안내를 따르세요.</p>
        </article>
    </main>
</template>
