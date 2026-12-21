import {
    FREEZE_LIMIT_C,
    SAFE_MAX_C,
    SAFE_MIN_C,
    buildTemperatureAxis,
    buildTimeAxis,
    describeSeries,
    formatDuration,
    normalizeSeries,
} from './temperatureAxes.js'

// SVG의 기준 좌표계. 모든 점과 축 위치는 이 값에서 계산한다.
const WIDTH = 720
const HEIGHT = 320
const MARGIN = Object.freeze({ top: 28, right: 36, bottom: 54, left: 58 })
const PLOT_WIDTH = WIDTH - MARGIN.left - MARGIN.right
const PLOT_HEIGHT = HEIGHT - MARGIN.top - MARGIN.bottom
const PLOT_RIGHT = MARGIN.left + PLOT_WIDTH
const PLOT_BOTTOM = MARGIN.top + PLOT_HEIGHT
const AXIS_CENTER_X = MARGIN.left + PLOT_WIDTH / 2
const AXIS_CENTER_Y = MARGIN.top + PLOT_HEIGHT / 2

export const CHART_FRAME = Object.freeze({
    width: WIDTH,
    height: HEIGHT,
    viewBox: '0 0 ' + WIDTH + ' ' + HEIGHT,
    plotLeft: MARGIN.left,
    plotTop: MARGIN.top,
    plotRight: PLOT_RIGHT,
    plotBottom: PLOT_BOTTOM,
    yLabelX: MARGIN.left - 10,
    yTitleX: 18,
    yTitleY: AXIS_CENTER_Y,
    yTitleTransform: 'rotate(-90 18 ' + AXIS_CENTER_Y + ')',
    tickMarkBottom: PLOT_BOTTOM + 5,
    xLabelY: PLOT_BOTTOM + 24,
    xTitleX: AXIS_CENTER_X,
    xTitleY: HEIGHT - 8,
})

const ZONES = Object.freeze([
    { key: 'warm', minimum: SAFE_MAX_C, maximum: null, label: '8°C 초과 따뜻해짐' },
    { key: 'safe', minimum: SAFE_MIN_C, maximum: SAFE_MAX_C, label: '냉장 기준 2~8°C' },
    { key: 'transition', minimum: FREEZE_LIMIT_C, maximum: SAFE_MIN_C, label: '0~2°C 냉각 구간' },
    { key: 'freeze', minimum: null, maximum: FREEZE_LIMIT_C, label: '0°C 이하 동결 위험' },
])

const REFERENCES = Object.freeze([
    { key: 'warm', value: SAFE_MAX_C, label: '8°C' },
    { key: 'safe', value: SAFE_MIN_C, label: '2°C' },
    { key: 'freeze', value: FREEZE_LIMIT_C, label: '0°C' },
])

// 경과 시간(분)을 SVG 가로 위치(px)로 바꾼다.
export function toChartX(minutes, timeAxis) {
    return MARGIN.left + ((minutes - timeAxis.minimum) / (timeAxis.maximum - timeAxis.minimum)) * PLOT_WIDTH
}

// 섭씨 온도를 SVG 세로 위치(px)로 바꾼다. SVG는 아래로 갈수록 y가 커진다.
export function toChartY(temperature, temperatureAxis) {
    const ratio = (temperatureAxis.maximum - temperature) / (temperatureAxis.maximum - temperatureAxis.minimum)
    return MARGIN.top + ratio * PLOT_HEIGHT
}

function roundCoordinate(value) {
    return Number(value.toFixed(2))
}

function buildLinePath(points) {
    return points
        .map((point, index) => (index === 0 ? 'M ' : 'L ') + point.x + ' ' + point.y)
        .join(' ')
}

function positionPoints(series, label, temperatureAxis, timeAxis) {
    return series.map((sample) => ({
        ...sample,
        x: roundCoordinate(toChartX(sample.elapsedMinutes, timeAxis)),
        y: roundCoordinate(toChartY(sample.temperatureC, temperatureAxis)),
        label: label + ' · ' + formatDuration(sample.elapsedMinutes) + ', ' + sample.temperatureC.toFixed(1) + '°C',
    }))
}

function buildAreaPath(points, linePath) {
    if (points.length < 2) return ''
    const first = points[0]
    const last = points[points.length - 1]
    return linePath + ' L ' + last.x + ' ' + PLOT_BOTTOM + ' L ' + first.x + ' ' + PLOT_BOTTOM + ' Z'
}

function buildXTicks(timeAxis) {
    const lastIndex = timeAxis.ticks.length - 1
    return timeAxis.ticks.map((tick, index) => ({
        ...tick,
        x: roundCoordinate(toChartX(tick.value, timeAxis)),
        textAnchor: index === 0 ? 'start' : index === lastIndex ? 'end' : 'middle',
    }))
}

function buildYTicks(temperatureAxis) {
    return temperatureAxis.ticks.map((tick) => ({
        ...tick,
        y: roundCoordinate(toChartY(tick.value, temperatureAxis)),
    }))
}

function buildBands(temperatureAxis) {
    return ZONES.map(({ minimum, maximum, ...zone }) => {
        const upper = Math.min(maximum ?? temperatureAxis.maximum, temperatureAxis.maximum)
        const lower = Math.max(minimum ?? temperatureAxis.minimum, temperatureAxis.minimum)
        if (upper <= lower) return null
        const y = roundCoordinate(toChartY(upper, temperatureAxis))
        const bottom = roundCoordinate(toChartY(lower, temperatureAxis))
        return { ...zone, y, height: roundCoordinate(bottom - y) }
    }).filter(Boolean)
}

function buildReferences(temperatureAxis) {
    const visible = []
    return REFERENCES
        .filter((reference) => reference.value >= temperatureAxis.minimum && reference.value <= temperatureAxis.maximum)
        .map((reference) => {
            const y = roundCoordinate(toChartY(reference.value, temperatureAxis))
            const showLabel = visible.every((other) => Math.abs(other.y - y) >= 13)
            if (showLabel) visible.push({ y })
            return { ...reference, y, showLabel }
        })
}

function buildDescription(current, previous) {
    const entries = []
    if (current.length > 0) entries.push(describeSeries('변경 후', current))
    if (previous.length > 0) entries.push(describeSeries('변경 전', previous))
    entries.push('배경은 2~8°C 냉장 기준 구간이며 0°C 이하와 8°C 초과은 각각 동결 위험과 따뜻해짐 구간입니다.')
    entries.push('그래프를 가리키거나 좌우 화살표 키로 시간대별 온도를 확인할 수 있습니다.')
    return entries.join(' ')
}

/** 샘플을 SVG가 바로 그릴 수 있는 점·선·눈금·구간 모델로 바꾼다. 표시할 값이 없으면 null이다. */
export function buildChart(samples, before) {
    const current = normalizeSeries(samples)
    const previous = normalizeSeries(before)
    if (current.length === 0 && previous.length === 0) return null

    const temperatureAxis = buildTemperatureAxis([current, previous])
    const timeAxis = buildTimeAxis([current, previous])
    const currentPoints = positionPoints(current, '변경 후', temperatureAxis, timeAxis)
    const previousPoints = positionPoints(previous, '변경 전', temperatureAxis, timeAxis)
    const currentPath = currentPoints.length > 1 ? buildLinePath(currentPoints) : ''
    // 두 동선의 길이가 달라도 한쪽 끝에 남은 시간까지 선택할 수 있다.
    const byMinute = new Map()
    for (const point of [...previousPoints, ...currentPoints]) {
        byMinute.set(point.elapsedMinutes, point)
    }
    const cursorPoints = [...byMinute.values()].sort((a, b) => a.elapsedMinutes - b.elapsedMinutes)
    const previousPath = previousPoints.length > 1 ? buildLinePath(previousPoints) : ''

    return {
        frame: CHART_FRAME,
        currentPoints,
        previousPoints,
        currentPath,
        previousPath,
        areaPath: buildAreaPath(currentPoints, currentPath),
        bands: buildBands(temperatureAxis),
        references: buildReferences(temperatureAxis),
        yTicks: buildYTicks(temperatureAxis),
        xTicks: buildXTicks(timeAxis),
        cursorPoints, cursorTimes: cursorPoints.map((point) => point.elapsedMinutes),
        description: buildDescription(current, previous),
        showCurrentDots: currentPoints.length <= 24,
        showPreviousDots: previousPoints.length <= 24,
    }
}
