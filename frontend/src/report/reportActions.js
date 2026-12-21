import { kindOf } from '../explore/placeKind.js'

const MIN_OUTDOOR_MINUTES = 10

export function findOutdoorTrimTarget(stops) {
    return [...(stops ?? [])]
        .filter(stop => kindOf(stop.place) === 'OUTDOOR' && stop.stayMinutes > MIN_OUTDOOR_MINUTES)
        .sort((left, right) => right.stayMinutes - left.stayMinutes)[0]
}

export function trimOutdoorMinutes(action, stops) {
    if (action?.kind !== 'trim_outdoor') return 0
    const target = findOutdoorTrimTarget(stops)
    if (!target) return 0
    const requested = Number(action.payload)
    const requestedMinutes = Number.isFinite(requested) && requested > 0 ? requested : 60
    return Math.max(0, Math.min(requestedMinutes, target.stayMinutes - MIN_OUTDOOR_MINUTES))
}

export function reportActionLabel(action, stops) {
    const minutes = trimOutdoorMinutes(action, stops)
    return minutes > 0 ? '야외 관광 시간 ' + minutes + '분 줄이기' : action.label
}
