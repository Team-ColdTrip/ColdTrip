/**
 * 관광 데이터의 배열 순서와 무관하게 안정 ID와 유형으로 출발지·수령지·공항을 고른다.
 * 앱의 실제 라우터에 연결하기 전에 계약만 검증하는 예제다.
 */
export function selectRoutePlaces(places, { cityCode, originId, pickupId, airportId } = {}) {
    const cityPlaces = (places || []).filter((place) => place.cityCode === cityCode)
    const byId = (id) => id == null ? null : cityPlaces.find((place) => place.id === id) || null
    const airports = cityPlaces.filter((place) => place.kind === 'AIRPORT')
    const airport = byId(airportId) || (airports.length === 1 ? airports[0] : null)
    return { origin: byId(originId), pickup: byId(pickupId), airport }
}

export function assertRoutePlaces(selection) {
    const missing = ['origin', 'pickup', 'airport'].filter((key) => !selection?.[key])
    if (missing.length) throw new Error('경로 선택이 필요합니다: ' + missing.join(', '))
    return selection
}
