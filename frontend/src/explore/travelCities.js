export const cities = [
    { value: '', label: '전체' },
    { value: 'BUSAN', label: '부산' },
    { value: 'TOKYO', label: '도쿄' },
    { value: 'FUKUOKA', label: '후쿠오카' },
    { value: 'OSAKA', label: '오사카' },
    { value: 'BANGKOK', label: '방콕' },
    { value: 'PARIS', label: '파리' },
]

export function travelCity(code) {
    return cities.some(city => city.value === code) ? code : ''
}

const cityCenters = {
    BUSAN: { lat: 35.1796, lng: 129.0756 },
    TOKYO: { lat: 35.6762, lng: 139.6503 },
    FUKUOKA: { lat: 33.5904, lng: 130.4017 },
    OSAKA: { lat: 34.6937, lng: 135.5023 },
    BANGKOK: { lat: 13.7563, lng: 100.5018 },
    PARIS: { lat: 48.8566, lng: 2.3522 },
}

export function cityCenter(code) {
    return cityCenters[code] ?? null
}
