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
