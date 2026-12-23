<script setup>
defineProps({
    bands: { type: Array, default: () => [] },
    references: { type: Array, default: () => [] },
    frame: { type: Object, required: true },
})
</script>

<template>
    <g aria-hidden="true" class="temperature-curve__bands">
        <rect v-for="band in bands" :key="band.key"
            class="temperature-curve__band" :class="'temperature-curve__band--' + band.key"
            :x="frame.plotLeft" :y="band.y" :width="frame.plotRight - frame.plotLeft" :height="band.height" />
    </g>
    <g aria-hidden="true" class="temperature-curve__references">
        <line v-for="reference in references" :key="reference.key"
            class="temperature-curve__threshold" :class="'temperature-curve__threshold--' + reference.key"
            :x1="frame.plotLeft" :x2="frame.plotRight" :y1="reference.y" :y2="reference.y" />
        <template v-for="reference in references" :key="'label-' + reference.key">
            <text v-if="reference.showLabel" class="temperature-curve__threshold-label"
                :class="'temperature-curve__threshold-label--' + reference.key"
                :x="frame.plotRight + 4" :y="reference.y + 3.5">{{ reference.label }}</text>
        </template>
    </g>
</template>

<style scoped>
.temperature-curve__band--warm { fill: #fffbeb; }
.temperature-curve__band--safe { fill: #ccfbf1; opacity: 0.78; }
.temperature-curve__band--transition { fill: #f0f9ff; }
.temperature-curve__band--freeze { fill: #e0f2fe; }
.temperature-curve__threshold { stroke-width: 1.25; }
.temperature-curve__threshold--warm { stroke: #d97706; stroke-dasharray: 4 4; }
.temperature-curve__threshold--safe { stroke: #0d9488; }
.temperature-curve__threshold--freeze { stroke: #0369a1; stroke-dasharray: 4 4; }
.temperature-curve__threshold-label { font-size: var(--fs-caption); font-weight: var(--fw-bold); }
.temperature-curve__threshold-label--warm { fill: #b45309; }
.temperature-curve__threshold-label--safe { fill: #0f766e; }
.temperature-curve__threshold-label--freeze { fill: #0369a1; }
</style>
