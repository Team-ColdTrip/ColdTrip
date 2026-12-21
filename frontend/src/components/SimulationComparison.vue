<script setup>
import { computed } from 'vue'
import { buildComparisonRows } from './simulationComparisonRows.js'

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

const hasBefore = computed(() => Boolean(props.report.before))
// report가 바뀔 때만 표의 행을 다시 계산합니다.
const comparisonRows = computed(() => buildComparisonRows(props.report.before, props.report))
</script>

<template>
    <table class="mt-6 w-full text-right text-sm tabular-nums">
        <thead>
            <tr>
                <th class="text-left">예상 결과</th>
                <th v-if="hasBefore">{{ beforeLabel }}</th>
                <th>{{ hasBefore ? (afterLabel || '변경 ' + stay + '분') : '저장 당시' }}</th>
            </tr>
        </thead>
        <tbody>
            <tr v-for="row in comparisonRows" :key="row.label" class="border-t border-slate-200">
                <th scope="row" class="py-3 text-left">{{ row.label }}</th>
                <td v-if="hasBefore">{{ row.before }}</td>
                <td class="font-bold">{{ row.after }}</td>
            </tr>
        </tbody>
    </table>
</template>
