import { computed, ref, watch } from 'vue'
import { formatDuration } from './temperatureAxes.js'

// 포인터·터치·키보드가 같은 '선택된 시간 인덱스' 하나를 공유한다.
export function useChartCursor(chart) {
    const activeIndex = ref(null)
    const times = computed(() => chart.value?.cursorTimes ?? [])
    const selection = computed(() => selectChartTime(chart.value, activeIndex.value))

    // 입력이나 여행 조건이 바뀌어 새 그래프가 오면 이전 선택은 지운다.
    watch(times, () => {
        activeIndex.value = null
    })

    function clearSelection() {
        activeIndex.value = null
    }

    function selectNearest(event) {
        if (!chart.value || times.value.length === 0 || !event.currentTarget) return
        const bounds = event.currentTarget.getBoundingClientRect()
        if (bounds.width === 0) return
        const chartX = ((event.clientX - bounds.left) / bounds.width) * chart.value.frame.width
        activeIndex.value = findNearestTime(chart.value, chartX)
    }

    function handlePointer(event) {
        if (event.pointerType === 'touch' && event.type === 'pointermove' && event.buttons === 0) return
        selectNearest(event)
    }

    function handleLeave(event) {
        // 손가락을 뗀 뒤에도 선택한 온도를 읽을 수 있게 둔다.
        if (event.pointerType !== 'touch') clearSelection()
    }

    function handleKeydown(event) {
        const count = times.value.length
        if (count === 0) return
        const current = activeIndex.value
        const moves = {
            ArrowRight: () => (current === null ? 0 : Math.min(current + 1, count - 1)),
            ArrowLeft: () => (current === null ? count - 1 : Math.max(current - 1, 0)),
            Home: () => 0,
            End: () => count - 1,
        }
        if (event.key === 'Escape') {
            clearSelection()
            return
        }
        if (!moves[event.key]) return
        event.preventDefault()
        activeIndex.value = moves[event.key]()
    }

    return { selection, handlePointer, handleLeave, handleKeydown, clearSelection }
}

/** 선택한 시간과 같은 시각의 전후 온도를 찾는다. 비교 데이터에 같은 시각이 없으면 해당 선은 null이다. */
export function selectChartTime(chart, index) {
    if (!chart || !Number.isInteger(index) || index < 0 || index >= chart.cursorTimes.length) return null
    const elapsedMinutes = chart.cursorTimes[index]
    const current = chart.currentPoints.find((point) => point.elapsedMinutes === elapsedMinutes) ?? null
    const previous = chart.previousPoints.find((point) => point.elapsedMinutes === elapsedMinutes) ?? null
    const anchor = current ?? previous
    return { index, elapsedMinutes, timeLabel: formatDuration(elapsedMinutes), current, previous, x: anchor.x, y: anchor.y }
}

/** 포인터의 SVG 가로 좌표와 가장 가까운 샘플 인덱스를 계산한다. */
export function findNearestTime(chart, chartX) {
    if (!chart?.cursorTimes.length) return null
    const points = chart.cursorPoints
    return points.reduce((nearest, point, index) => (
        Math.abs(point.x - chartX) < Math.abs(points[nearest].x - chartX) ? index : nearest
    ), 0)
}
