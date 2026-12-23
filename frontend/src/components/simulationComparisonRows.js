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


function duration(result) {
    const minutes = result.samples?.at(-1)?.elapsedMinutes
    return Number.isFinite(minutes) ? minutes + '분' : '—'
}

function formatPresence(isPresent) {
    return isPresent ? '있음' : '없음'
}

function formatCustoms(result) {
    if (!result.customsApplicable) return '해당 없음'
    return result.customsCompliant ? '충족' : '초과'
}

// 저장한 계획의 스냅샷에는 비교 전 결과(before)가 없으므로 변경 후 값만 채운다.
export function buildComparisonRows(before, after) {
    return [
        { label: '종합 판정', before: before ? formatVerdict(before) : null, after: formatVerdict(after) },
        { label: '온도 범위', before: before ? formatTemperatureRange(before) : null, after: formatTemperatureRange(after) },
        { label: '약 휴대 시간', before: before ? duration(before) : null, after: duration(after) },
        { label: '동결 위험', before: before ? formatPresence(before.freezeRisk) : null, after: formatPresence(after.freezeRisk) },
        { label: '상한 초과', before: before ? formatPresence(before.heatRisk) : null, after: formatPresence(after.heatRisk) },
        { label: '면세 기준', before: before ? formatCustoms(before) : null, after: formatCustoms(after) },
    ]
}
