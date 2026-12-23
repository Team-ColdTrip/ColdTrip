export const cities = {
    BUSAN: '부산', FUKUOKA: '후쿠오카', TOKYO: '도쿄', OSAKA: '오사카', BANGKOK: '방콕', PARIS: '파리',
}

export const modes = { BRING_RETURN: '지참', PICKUP_RETURN: '수령' }
export const maxStops = 50
export const maxTripMinutes = 31 * 24 * 60

function validMinutes(value, min = 0) {
    return Number.isInteger(value) && value >= min && value <= maxTripMinutes
}

export function validateCoolingConditions(plan) {
    if (!validMinutes(plan.packMinutes)) {
        return '냉매 유지 시간은 0분부터 44,640분까지 정수로 입력해 주세요.'
    }
    if (!Number.isFinite(plan.packC)) {
        return '냉매 온도를 숫자로 입력해 주세요.'
    }
    return ''
}

function localTimestamp(value) {
    if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) return NaN
    // 현지 시각끼리의 순서와 차이만 확인한다. 브라우저 시간대와 DST를 적용하지 않는다.
    return Date.parse(value + ':00Z')
}

export function validateStep(step, plan) {
    if (step === 1 && (!Object.hasOwn(cities, plan.cityCode) || !Object.hasOwn(modes, plan.mode))) {
        return '여행 도시와 운반 방식을 선택해 주세요.'
    }
    if (step === 2) {
        if (!plan.origin || !plan.destination) return '출발지와 목적지를 선택해 주세요.'
        if (plan.waypoints.length > maxStops || plan.waypoints.some((stop) => !stop.place)) {
            return '비어 있는 경유지를 선택하거나 삭제해 주세요.'
        }
        if (plan.mode === 'PICKUP_RETURN' && !plan.waypoints.length) {
            return '수령할 장소를 경유지로 하나 이상 추가해 주세요.'
        }
    }
    if (step === 3) {
        if (plan.waypoints.some(({ stayMinutes }) => !validMinutes(stayMinutes))) {
            return '체류 시간은 0분 이상의 정수로 입력해 주세요.'
        }
        if (plan.mode === 'PICKUP_RETURN' && !plan.waypoints.some(({ id }) => id === plan.pickupId)) {
            return '약을 받을 경유지를 선택해 주세요.'
        }
        if (plan.mode === 'BRING_RETURN' && !validMinutes(plan.carriedMinutes)) {
            return '이미 지참한 시간은 0분 이상의 정수로 입력해 주세요.'
        }
    }
    if (step === 4) {
        const [departure, recommended, deadline, flight] = [
            plan.departureAt, plan.recommendedArrival, plan.checkInDeadline, plan.flightAt,
        ].map(localTimestamp)
        if (!Number.isFinite(departure)) return '출발 시각을 입력해 주세요.'
        if (plan.includeFlight !== false && !(departure < flight && recommended < deadline && deadline < flight)) {
            return '일정을 모두 입력하고 권장 도착 → 수속 마감 → 항공편 출발 순서를 확인해 주세요.'
        }
        if (plan.includeFlight !== false && !validMinutes(plan.flightToHomeMinutes, 1)) {
            return '항공편 출발부터 귀가까지는 1분 이상 입력해 주세요.'
        }
        const coolingError = validateCoolingConditions(plan)
        if (coolingError) return coolingError
        if ([plan.totalUsd, plan.additionalJpy].some((amount) => !Number.isFinite(amount) || amount < 0)) {
            return '구매액은 0 이상의 숫자로 입력해 주세요.'
        }
        const exposureStart = plan.mode === 'BRING_RETURN' ? departure - plan.carriedMinutes * 60_000 : departure
        if (plan.includeFlight !== false && (flight - exposureStart) / 60_000 + plan.flightToHomeMinutes > maxTripMinutes) {
            return '출발부터 귀가까지의 일정을 31일 이내로 입력해 주세요.'
        }
    }
    return ''
}

export function hasCoordinates(place) {
    return Number.isFinite(place?.lat) && Math.abs(place.lat) <= 90
        && Number.isFinite(place.lng) && Math.abs(place.lng) <= 180
}

export function missingCoordinates(plan) {
    return [plan.origin, ...plan.waypoints.map(({ place }) => place), plan.destination]
        .filter((place) => place && !hasCoordinates(place))
        .map(({ title }) => title)
}

export function simulationRequest(plan) {
    const includeFlight = plan.includeFlight !== false
    const pickup = plan.mode === 'PICKUP_RETURN'
    const location = (place) => ({ latitude: place.lat, longitude: place.lng })
    return {
        cityCode: plan.cityCode,
        mode: plan.mode,
        departureAt: plan.departureAt,
        schedule: includeFlight ? { recommendedArrival: plan.recommendedArrival, checkInDeadline: plan.checkInDeadline } : null,
        flightAt: includeFlight ? plan.flightAt : null,
        flightToHomeMinutes: includeFlight ? plan.flightToHomeMinutes : 0,
        carriedMinutes: pickup ? 0 : plan.carriedMinutes,
        conditions: { initialC: 5, lowerC: 2, upperC: 8, packC: plan.packC ?? 5, packMinutes: plan.packMinutes, halfMinutes: plan.halfMinutes ?? 60 },
        purchases: { totalUsd: plan.totalUsd, additionalJpy: plan.additionalJpy },
        modifiers: { flightDelayHours: 0, heatwaveDeltaC: 0, securityDelayMinutes: 0, ...plan.modifiers,
            ...(!includeFlight && { flightDelayHours: 0, securityDelayMinutes: 0 }) },
        route: {
            pickupIndex: pickup ? plan.waypoints.findIndex(({ id }) => id === plan.pickupId) : null,
            itinerary: {
                start: location(plan.origin),
                stops: plan.waypoints.map(({ place, stayMinutes }) => ({
                    location: location(place),
                    stayMinutes,
                    placeId: Number.isInteger(place.placeId) ? place.placeId : null,
                    title: place.title ?? null,
                    placeType: place.kind ?? place.placeType ?? place.category ?? null,
                    imageUrl: place.photo?.url ?? place.imageUrl ?? null,
                })),
                airport: location(plan.destination),
            },
        },
    }
}
