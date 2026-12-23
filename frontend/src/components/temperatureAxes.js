// 축 계산과 숫자 변환은 Vue나 화면 상태와 무관한 순수 함수로 둔다.
export const FREEZE_LIMIT_C = 0
export const SAFE_MIN_C = 2
export const SAFE_MAX_C = 8
const REFERENCE_TEMPERATURES = [FREEZE_LIMIT_C, SAFE_MIN_C, SAFE_MAX_C]
const DURATION_STEPS = [5, 10, 15, 30, 60, 120, 180, 240, 360, 480, 720, 1440, 2880, 4320, 7200, 10080, 20160, 43200]

function toFiniteNumber(value) {
    if (value === null || value === undefined || value === '') return Number.NaN
    const number = Number(value)
    return Number.isFinite(number) ? number : Number.NaN
}

// API에서 받은 샘플을 시간 오름차순으로 정리하고 잘못된 값은 제외한다.
export function normalizeSeries(list) {
    if (!Array.isArray(list)) return []
    return list
        .map((sample) => ({
            elapsedMinutes: toFiniteNumber(sample?.elapsedMinutes),
            temperatureC: toFiniteNumber(sample?.temperatureC),
        }))
        .filter((sample) => (
            Number.isFinite(sample.elapsedMinutes)
            && sample.elapsedMinutes >= 0
            && Number.isFinite(sample.temperatureC)
        ))
        .sort((left, right) => left.elapsedMinutes - right.elapsedMinutes)
}

// 1, 2, 2.5, 5처럼 눈금 사이 간격을 읽기 쉬운 숫자로 맞춘다.
function niceStep(rawStep) {
    if (!Number.isFinite(rawStep) || rawStep <= 0) return 1
    const exponent = Math.floor(Math.log10(rawStep))
    const fraction = rawStep / (10 ** exponent)
    let niceFraction = 10
    if (fraction <= 1) niceFraction = 1
    else if (fraction <= 2.2) niceFraction = 2
    else if (fraction <= 2.5) niceFraction = 2.5
    else if (fraction <= 5) niceFraction = 5
    return Number((niceFraction * (10 ** exponent)).toPrecision(12))
}

function decimalPlaces(value) {
    const dotIndex = String(value).indexOf('.')
    return dotIndex === -1 ? 0 : String(value).length - dotIndex - 1
}

function normalizeZero(value, digits) {
    const rounded = Number(value.toFixed(digits))
    return Object.is(rounded, -0) ? 0 : rounded
}

// 세로축: 0·2·8°C 보관 기준선을 항상 포함하고, 샘플 바깥에는 숨 쉴 여백을 둔다.
export function buildTemperatureAxis(seriesCollection) {
    const temperatures = seriesCollection.flatMap((series) => series.map((sample) => sample.temperatureC))
    const extentValues = [...temperatures, ...REFERENCE_TEMPERATURES]
    const minimum = Math.min(...extentValues)
    const maximum = Math.max(...extentValues)
    const rawSpan = maximum - minimum
    const padding = rawSpan === 0 ? 0.5 : rawSpan * 0.08
    const paddedMinimum = minimum - padding
    const paddedMaximum = maximum + padding
    const step = niceStep((paddedMaximum - paddedMinimum) / 4.5)
    const digits = decimalPlaces(step)
    const axisMinimum = Number((Math.floor(paddedMinimum / step + 1e-9) * step).toFixed(10))
    const axisMaximum = Number((Math.ceil(paddedMaximum / step - 1e-9) * step).toFixed(10))
    const ticks = []

    for (let index = 0; index < 20; index += 1) {
        const value = normalizeZero(axisMinimum + index * step, 10)
        if (value > axisMaximum + step * 1e-7) break
        ticks.push({ value, label: normalizeZero(value, digits).toFixed(digits) })
    }
    return { minimum: axisMinimum, maximum: axisMaximum, ticks }
}

export function formatDuration(minutes) {
    const totalMinutes = Math.max(0, Math.round(minutes))
    if (totalMinutes < 60) return totalMinutes + '분'
    const hours = Math.floor(totalMinutes / 60)
    const remainingMinutes = totalMinutes % 60
    return remainingMinutes === 0 ? hours + '시간' : hours + '시간 ' + remainingMinutes + '분'
}

// 가로축: 실제 경과 시간 범위에 맞춰 끝이 잘리지 않게 표시한다.
export function buildTimeAxis(seriesCollection) {
    const elapsedTimes = seriesCollection.flatMap((series) => series.map((sample) => sample.elapsedMinutes))
    const minimum = Math.min(...elapsedTimes)
    const maximum = Math.max(...elapsedTimes)
    const rawSpan = maximum - minimum
    let axisMinimum
    let axisMaximum
    const ticks = []

    if (rawSpan < 1) {
        const step = 15
        axisMinimum = Math.max(0, Math.floor((minimum - step) / step) * step)
        axisMaximum = Math.ceil((maximum + step) / step) * step
        for (let index = 0; index < 30; index += 1) {
            const value = normalizeZero(axisMinimum + index * step, 10)
            if (value > axisMaximum + step * 1e-7) break
            ticks.push({ value, label: formatDuration(value) })
        }
        return { minimum: axisMinimum, maximum: axisMaximum, ticks }
    }

    axisMinimum = Math.max(0, minimum)
    axisMaximum = maximum
    if (axisMaximum <= axisMinimum) axisMaximum = axisMinimum + 1

    const span = axisMaximum - axisMinimum
    const rawStep = span / 4
    const step = span <= 12
        ? Math.max(1, Math.round(rawStep))
        : (DURATION_STEPS.find((candidate) => span / candidate <= 5) ?? niceStep(rawStep))

    ticks.push({ value: axisMinimum, label: formatDuration(axisMinimum) })
    const firstMultiple = Math.floor(axisMinimum / step + 1) * step
    for (let value = firstMultiple; value < axisMaximum; value += step) {
        const rounded = normalizeZero(value, 10)
        // 끝 눈금과 너무 가까우면 라벨 겹침을 막기 위해 생략한다.
        if (rounded - axisMinimum < step * 0.35 || axisMaximum - rounded < step * 0.35) continue
        ticks.push({ value: rounded, label: formatDuration(rounded) })
        if (ticks.length >= 28) break
    }
    ticks.push({ value: axisMaximum, label: formatDuration(axisMaximum) })
    return { minimum: axisMinimum, maximum: axisMaximum, ticks }
}

export function describeSeries(label, series) {
    const temperatures = series.map((sample) => sample.temperatureC)
    return label + ' 동선은 샘플 ' + series.length + '개이며 최저 '
        + Math.min(...temperatures).toFixed(1) + '°C, 최고 '
        + Math.max(...temperatures).toFixed(1) + '°C입니다.'
}
