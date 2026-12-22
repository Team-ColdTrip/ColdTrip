import { cityCenter, travelCity } from '../explore/travelCities.js'

export const hotplaceCategories = {
    MEDICAL: '병원·약국',
    STAY: '숙소',
    AIRPORT: '공항',
    ATTRACTION: '관광지',
    SHOPPING: '쇼핑',
    FOOD: '음식점',
}

const placeTypeCategories = {
    AIRPORT: 'AIRPORT',
    HOTEL: 'STAY',
    STAY: 'STAY',
    MEDICAL: 'MEDICAL',
    PICKUP: 'MEDICAL',
    ATTRACTION: 'ATTRACTION',
    SHOPPING: 'SHOPPING',
    FOOD: 'FOOD',
}

const presetTypeCategories = { airport: 'AIRPORT', clinic: 'MEDICAL', hotel: 'STAY', outdoor: 'ATTRACTION' }
const cityNameCodes = { 도쿄: 'TOKYO', 오사카: 'OSAKA', 후쿠오카: 'FUKUOKA', 방콕: 'BANGKOK', 파리: 'PARIS', 부산: 'BUSAN' }

/** 장소 상세 → 핫플레이스 등록 폼으로 넘기는 쿼리 키. 목록 필터(city/category)와 겹치지 않게 prefixed 키를 쓴다. */
export const HOTPLACE_PREFILL_KEYS = [
    'new', 'prefillTitle', 'prefillDescription', 'prefillCity', 'prefillCategory', 'prefillLat', 'prefillLng', 'prefillImage',
]

export function emptyHotplaceFields() {
    return { cityCode: 'BUSAN', title: '', description: '', category: 'ATTRACTION', lat: 35.1796, lng: 129.0756, imageUrl: '' }
}

export function hotplaceCategoryForType(type) {
    return placeTypeCategories[String(type ?? '').toUpperCase()] ?? 'ATTRACTION'
}

function finiteNumber(value) {
    if (value === undefined || value === null || value === '') return null
    const number = Number(value)
    return Number.isFinite(number) ? number : null
}

/** 장소 상세의 현재 장소를 핫플레이스 등록 폼 프리필 쿼리로 바꾼다. */
export function hotplaceQueryFromPlace(place, preset) {
    if (!place) return {}
    const cityCode = travelCity(place.cityCode) || cityNameCodes[preset?.city] || 'BUSAN'
    const center = cityCenter(cityCode)
    const lat = finiteNumber(place.lat) ?? center?.lat
    const lng = finiteNumber(place.lng) ?? center?.lng
    const query = {
        new: '1',
        prefillTitle: String(place.title ?? '').slice(0, 180),
        prefillCity: cityCode,
        prefillCategory: hotplaceCategoryForType(place.placeType ?? presetTypeCategories[preset?.type]),
    }
    if (lat !== null && lat !== undefined) query.prefillLat = String(lat)
    if (lng !== null && lng !== undefined) query.prefillLng = String(lng)
    const image = place.imageUrl || place.photo?.url
    if (image) query.prefillImage = String(image).slice(0, 2048)
    return query
}

/** 라우터 쿼리에서 핫플레이스 등록 폼 초기값을 복원한다. */
export function fieldsFromHotplaceQuery(query = {}, base = emptyHotplaceFields()) {
    const cityCode = travelCity(String(query.prefillCity ?? '')) || base.cityCode
    const center = cityCenter(cityCode)
    const category = String(query.prefillCategory ?? '')
    const lat = finiteNumber(query.prefillLat)
    const lng = finiteNumber(query.prefillLng)
    return {
        cityCode,
        title: String(query.prefillTitle ?? '').slice(0, 180),
        description: String(query.prefillDescription ?? '').slice(0, 2000),
        category: Object.hasOwn(hotplaceCategories, category) ? category : base.category,
        lat: lat ?? center?.lat ?? base.lat,
        lng: lng ?? center?.lng ?? base.lng,
        imageUrl: String(query.prefillImage ?? '').slice(0, 2048),
    }
}

/** 등록 폼을 닫을 때 프리필 쿼리만 지우고 목록 필터는 유지한다. */
export function hotplaceQueryWithoutPrefill(query = {}) {
    const next = { ...query }
    for (const key of HOTPLACE_PREFILL_KEYS) delete next[key]
    return next
}

/** 핫플레이스 탭: 후기 수가 많은 순으로 정렬한다. 후기 수가 같으면 원래 순서를 유지한다. */
export function sortByReviewCount(places, countOf) {
    return places
        .map((place, index) => ({ place, index, count: Number(countOf(place)) || 0 }))
        .sort((a, b) => b.count - a.count || a.index - b.index)
        .map(item => item.place)
}
