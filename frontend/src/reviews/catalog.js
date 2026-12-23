import places from './places.json'

export { places }
const examples = new Map(places.map(place => [place.id, place.exampleReview]))
export const exampleFor = id => examples.get(id)
export const cities = ['도쿄', '오사카', '방콕', '파리', '부산', '후쿠오카']
export const types = { clinic: '병원 · 약국', hotel: '숙소 냉장고', airport: '공항 보안검색', outdoor: '야외 일정' }
export function assessment(place) {
    if (place.type === 'airport') return ['검색대 사전 고지 시 원활', '보안검색대에서 "냉장 주사제와 보냉팩"이라고 먼저 말하면 빠르게 통과해요']
    if (place.type === 'clinic') return ['사전 확인 후 방문 추천', '외국인 초진·영문 소견서 지참 여부를 출발 전 먼저 확인해 주세요']
    if (place.type === 'outdoor') return ['야외 체류 시간 조절 필요', '햇볕이 강한 낮에는 실내 그늘 휴식과 보냉 가방 지퍼 관리를 신경 써주세요']
    return place.warning
        ? ['냉장고 위치 주의 필요', '객실 냉장고 안쪽 벽이 차가울 수 있어 문 쪽 선반 보관이 좋아요']
        : ['보관 환경 양호', '객실 냉장 보관 및 접근성이 무난한 숙소예요']
}
