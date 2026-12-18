<script setup>
defineProps({
    report: { type: Object, required: true },
})
</script>

<template>
    <p
        v-if="report.airportRisk === 'DANGER' || report.before?.airportRisk === 'DANGER'"
        class="mt-4 rounded-xl bg-amber-50 px-4 py-3 text-sm leading-relaxed text-amber-950"
        role="note"
    >
        수속 마감을 놓친 동선은 대체 항공편을 기다리는 시간을 온도 곡선에 포함하지 않았어요.
    </p>
</template>
