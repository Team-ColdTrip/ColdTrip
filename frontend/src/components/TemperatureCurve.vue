<script setup>
import { computed, useId } from 'vue'
import TemperatureBands from './TemperatureBands.vue'
import { buildChart } from './temperatureChart.js'
import { useChartCursor } from './useChartCursor.js'

const props = defineProps({
    samples: { type: Array, default: () => [] },
    before: { type: Array, default: () => [] },
})

const componentId = useId().replace(/[^a-zA-Z0-9_-]/g, '')
const titleId = 'temperature-curve-title-' + componentId
const descriptionId = 'temperature-curve-description-' + componentId
const gradientId = 'temperature-curve-fill-' + componentId

// Vue는 props가 바뀐 경우에만 순수 함수로 차트 모델을 다시 계산한다.
const chart = computed(() => buildChart(props.samples, props.before))
const { selection, handlePointer, handleLeave, handleKeydown, clearSelection } = useChartCursor(chart)

function formatTemperature(point) {
    return point.temperatureC.toFixed(1) + '°C'
}
</script>

<template>
    <section class="temperature-curve" aria-label="시간대별 온도 곡선">
        <template v-if="chart"><h2 class="mb-3 text-lg font-bold">여정 시간대별 약 온도 흐름</h2>
            <div class="temperature-curve__legend" aria-label="범례">
                <span v-if="chart.currentPoints.length > 0" class="temperature-curve__legend-item">
                    <span class="temperature-curve__swatch temperature-curve__swatch--current" aria-hidden="true"></span>
                    {{ chart.previousPoints.length > 0 ? '변경 후' : '예상 온도' }}
                </span>
                <span v-if="chart.previousPoints.length > 0" class="temperature-curve__legend-item">
                    <span class="temperature-curve__swatch temperature-curve__swatch--previous" aria-hidden="true"></span>
                    변경 전
                </span>
                <span v-for="band in chart.bands" :key="band.key" class="temperature-curve__legend-item">
                    <span class="temperature-curve__band-swatch" :class="'temperature-curve__band-swatch--' + band.key"
                        aria-hidden="true"></span>
                    {{ band.label }}
                </span>
            </div>

            <div class="temperature-curve__readout" :class="{ 'temperature-curve__readout--active': selection }" aria-live="polite">
                <template v-if="selection">
                    <strong class="temperature-curve__time">{{ selection.timeLabel }}</strong>
                    <span v-if="selection.current" class="temperature-curve__value temperature-curve__value--current">
                        변경 후 <strong>{{ formatTemperature(selection.current) }}</strong>
                    </span>
                    <span v-if="selection.previous" class="temperature-curve__value temperature-curve__value--previous">
                        변경 전 <strong>{{ formatTemperature(selection.previous) }}</strong>
                    </span>
                </template>
                <span v-else class="temperature-curve__hint">그래프를 누르거나 ← → 키로 시간별 온도를 확인하세요.</span>
            </div>

            <div class="temperature-curve__canvas">
                <svg class="temperature-curve__svg" :viewBox="chart.frame.viewBox" :width="chart.frame.width"
                    :height="chart.frame.height" role="img" tabindex="0"
                    :aria-labelledby="titleId + ' ' + descriptionId" @pointermove="handlePointer"
                    @pointerdown="handlePointer" @pointerleave="handleLeave" @keydown="handleKeydown" @blur="clearSelection">
                    <title :id="titleId">시간대별 온도 곡선</title>
                    <desc :id="descriptionId">{{ chart.description }}</desc>
                    <defs>
                        <linearGradient :id="gradientId" x1="0" y1="0" x2="0" y2="1">
                            <stop offset="0%" stop-color="#0f4c81" stop-opacity="0.13" />
                            <stop offset="100%" stop-color="#0f4c81" stop-opacity="0.01" />
                        </linearGradient>
                    </defs>

                    <TemperatureBands :bands="chart.bands" :references="chart.references" :frame="chart.frame" />

                    <g aria-hidden="true">
                        <line v-for="tick in chart.yTicks" :key="'grid-' + tick.value" class="temperature-curve__grid"
                            :x1="chart.frame.plotLeft" :x2="chart.frame.plotRight" :y1="tick.y" :y2="tick.y" />
                        <line class="temperature-curve__axis" :x1="chart.frame.plotLeft" :x2="chart.frame.plotLeft"
                            :y1="chart.frame.plotTop" :y2="chart.frame.plotBottom" />
                        <line class="temperature-curve__axis" :x1="chart.frame.plotLeft" :x2="chart.frame.plotRight"
                            :y1="chart.frame.plotBottom" :y2="chart.frame.plotBottom" />
                    </g>

                    <g aria-hidden="true">
                        <text v-for="tick in chart.yTicks" :key="'temperature-' + tick.value"
                            class="temperature-curve__tick-label" :x="chart.frame.yLabelX" :y="tick.y"
                            dy="0.32em" text-anchor="end">{{ tick.label }}°</text>
                        <text class="temperature-curve__axis-title" :x="chart.frame.yTitleX" :y="chart.frame.yTitleY"
                            :transform="chart.frame.yTitleTransform" text-anchor="middle">온도 (°C)</text>
                    </g>

                    <g aria-hidden="true">
                        <line v-for="tick in chart.xTicks" :key="'x-mark-' + tick.value" class="temperature-curve__tick-mark"
                            :x1="tick.x" :x2="tick.x" :y1="chart.frame.plotBottom" :y2="chart.frame.tickMarkBottom" />
                        <text v-for="tick in chart.xTicks" :key="'time-' + tick.value" class="temperature-curve__tick-label"
                            :x="tick.x" :y="chart.frame.xLabelY" :text-anchor="tick.textAnchor">{{ tick.label }}</text>
                        <text class="temperature-curve__axis-title" :x="chart.frame.xTitleX" :y="chart.frame.xTitleY"
                            text-anchor="middle">경과 시간</text>
                    </g>

                    <g v-if="chart.previousPoints.length > 0" aria-hidden="true">
                        <path v-if="chart.previousPath" class="temperature-curve__line temperature-curve__line--previous"
                            :d="chart.previousPath" />
                        <template v-if="chart.showPreviousDots">
                            <circle v-for="(point, index) in chart.previousPoints" :key="'previous-' + index"
                                class="temperature-curve__point temperature-curve__point--previous"
                                :cx="point.x" :cy="point.y" r="3.5"><title>{{ point.label }}</title></circle>
                        </template>
                    </g>

                    <g v-if="chart.currentPoints.length > 0" aria-hidden="true">
                        <path v-if="chart.areaPath" :d="chart.areaPath" :fill="'url(#' + gradientId + ')'" />
                        <path v-if="chart.currentPath" class="temperature-curve__line temperature-curve__line--current"
                            :d="chart.currentPath" />
                        <template v-if="chart.showCurrentDots">
                            <circle v-for="(point, index) in chart.currentPoints" :key="'current-' + index"
                                class="temperature-curve__point temperature-curve__point--current"
                                :cx="point.x" :cy="point.y" r="4"><title>{{ point.label }}</title></circle>
                        </template>
                    </g>

                    <g v-if="selection" class="temperature-curve__cursor" aria-hidden="true">
                        <line class="temperature-curve__cursor-line" :x1="selection.x" :x2="selection.x"
                            :y1="chart.frame.plotTop" :y2="chart.frame.plotBottom" />
                        <circle v-if="selection.previous" class="temperature-curve__cursor-point temperature-curve__cursor-point--previous"
                            :cx="selection.previous.x" :cy="selection.previous.y" r="6" />
                        <circle v-if="selection.current" class="temperature-curve__cursor-point temperature-curve__cursor-point--current"
                            :cx="selection.current.x" :cy="selection.current.y" r="7" />
                    </g>
                </svg>
            </div>
        </template>

        <div v-else class="temperature-curve__empty" role="status">
            <svg class="temperature-curve__empty-icon" viewBox="0 0 48 48" fill="none" aria-hidden="true">
                <rect x="7" y="10" width="34" height="28" rx="6" stroke="currentColor" stroke-width="2.5" />
                <path d="M13 29L20 23L26 26L35 18" stroke="currentColor" stroke-width="2.5"
                    stroke-linecap="round" stroke-linejoin="round" />
            </svg>
            <p class="temperature-curve__empty-title">표시할 온도 데이터가 없습니다</p>
            <p class="temperature-curve__empty-help">시뮬레이션을 실행하면 시간대별 온도 곡선이 여기에 표시됩니다.</p>
        </div>
    </section>
</template>

<style scoped src="./temperatureCurve.css"></style>
