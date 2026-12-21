<script setup>
import { computed } from 'vue'

// 부모 화면이 넘겨준 계산 결과와 변경 후 체류 시간을 받습니다.
const props = defineProps({
    report: {
        type: Object,
        required: true,
    },
    stay: {
        type: Number,
        required: true,
    },
    beforeLabel: {
        type: String,
        default: '기존 동선',
    },
    afterLabel: {
        type: String,
        default: '',
    },
})

const verdictLabels = {
    SAFE: '양호',
    CAUTION: '주의',
    DANGER: '위험',
}

function formatVerdict(result) {
    return verdictLabels[result.verdict] ?? result.verdict
}

function formatTemperatureRange(result) {
    return result.minTempC.toFixed(1) + ' ~ ' + result.maxTempC.toFixed(1) + ' °C'
}

function formatAirportMargin(result) {
    return result.airportMarginMin + '분'
}

function formatPresence(isPresent) {
    return isPresent ? '있음' : '없음'
}

function formatCustoms(result) {
    if (!result.customsApplicable) return '해당 없음'
    return result.customsCompliant ? '충족' : '초과'
}

// API 값의 의미를 화면 문구로 바꿉니다. 같은 규칙을 행마다 반복하지 않도록 함수로 나눴습니다.
function buildComparisonRows(before, after) {
    return [
        { label: '종합 판정', before: formatVerdict(before), after: formatVerdict(after) },
        { label: '온도 범위', before: formatTemperatureRange(before), after: formatTemperatureRange(after) },
        { label: '공항 여유', before: formatAirportMargin(before), after: formatAirportMargin(after) },
        { label: '동결 위험', before: formatPresence(before.freezeRisk), after: formatPresence(after.freezeRisk) },
        { label: '상한 초과', before: formatPresence(before.heatRisk), after: formatPresence(after.heatRisk) },
        { label: '면세 기준', before: formatCustoms(before), after: formatCustoms(after) },
    ]
}

// report가 바뀔 때만 표의 행을 다시 계산합니다.
const comparisonRows = computed(() => buildComparisonRows(props.report.before, props.report))
</script>

<template>
    <table class="mt-6 w-full text-right text-sm tabular-nums">
        <thead>
            <tr>
                <th class="text-left">예상 결과</th>
                <th>{{ beforeLabel }}</th>
                <th>{{ afterLabel || '변경 ' + stay + '분' }}</th>
            </tr>
        </thead>
        <tbody>
            <tr v-for="row in comparisonRows" :key="row.label" class="border-t border-slate-200">
                <th scope="row" class="py-3 text-left">{{ row.label }}</th>
                <td>{{ row.before }}</td>
                <td class="font-bold">{{ row.after }}</td>
            </tr>
        </tbody>
    </table>
</template>
