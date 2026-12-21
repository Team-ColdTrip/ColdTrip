<script setup>
import { maxTripMinutes } from './plan.js'

const plan = defineModel({ type: Object, required: true })
const dateFields = [
    { key: 'departureAt', label: '동선 출발' },
    { key: 'recommendedArrival', label: '공항 권장 도착' },
    { key: 'checkInDeadline', label: '공항 수속 마감' },
    { key: 'flightAt', label: '항공편 출발' },
]
const numericFields = [
    { key: 'flightToHomeMinutes', label: '항공편 출발부터 귀가까지 (분)', min: 1 },
    { key: 'packMinutes', label: '냉매 유지 시간 (분)', min: 0 },
]
const amountFields = [
    { key: 'totalUsd', label: '구매액 (USD)' },
    { key: 'additionalJpy', label: '추가 구매액 (JPY)' },
]
</script>

<template>
    <p class="mt-2 text-sm text-slate-600">날짜와 시간을 선택한 도시의 현지 시각으로 입력해 주세요.</p>
    <div class="mt-5 grid gap-4 sm:grid-cols-2">
        <label v-for="{ key, label } in dateFields" :key="key" class="grid min-w-0 gap-2 text-sm font-semibold text-slate-800">
            {{ label }}
            <input v-model="plan[key]" type="datetime-local" required
                   class="min-h-11 w-full min-w-0 rounded-lg border border-slate-300 px-2 py-2 font-normal">
        </label>
        <label v-for="{ key, label, min } in numericFields" :key="key" class="grid min-w-0 gap-2 text-sm font-semibold text-slate-800">
            {{ label }}
            <input v-model.number="plan[key]" type="number" :min="min" :max="maxTripMinutes" step="1" required
                   class="min-h-11 w-full min-w-0 rounded-lg border border-slate-300 px-3 py-2 font-normal">
        </label>
    </div>
    <details class="mt-5 rounded-lg bg-slate-50 px-4 py-3 text-sm text-slate-700">
        <summary class="cursor-pointer font-semibold">면세 확인용 구매액 입력</summary>
        <div class="mt-3 grid gap-3 sm:grid-cols-2">
            <label v-for="{ key, label } in amountFields" :key="key" class="grid min-w-0 gap-2">
                {{ label }}
                <input v-model.number="plan[key]" type="number" min="0" step="0.01"
                       class="min-h-11 w-full min-w-0 rounded-lg border border-slate-300 bg-white px-3 py-2">
            </label>
        </div>
    </details>
    <p class="mt-4 text-xs leading-relaxed text-slate-600">
        온도 계산에는 보관 범위 2~8°C, 시작 온도 5°C, 냉매 온도 {{ plan.packC }}°C, 주변과의 온도 차가 절반이 되는 시간 {{ plan.halfMinutes }}분을 가정합니다.
    </p>
</template>
