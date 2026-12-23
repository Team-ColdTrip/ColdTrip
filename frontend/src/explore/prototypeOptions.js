import tokyo from '../assets/cities/tokyo.jpg'
import osaka from '../assets/cities/osaka.jpg'
import bangkok from '../assets/cities/bangkok.jpg'
import paris from '../assets/cities/paris.jpg'
import busan from '../assets/cities/busan.jpg'
import fukuoka from '../assets/cities/fukuoka.jpg'
import airportPhoto from '../assets/places/airport.jpg'
import clinicPhoto from '../assets/places/clinic.jpg'
import hotelPhoto from '../assets/places/hotel.jpg'
import attractionPhoto from '../assets/places/attraction.jpg'
import curatedPlaces from '../data/curated-places.json' with { type: 'json' }
import { kindOf } from './placeKind.js'

export const cityCards = {
    TOKYO: { country: '일본', image: tokyo },
    OSAKA: { country: '일본', image: osaka },
    BANGKOK: { country: '태국', image: bangkok },
    PARIS: { country: '프랑스', image: paris },
    BUSAN: { country: '대한민국', image: busan },
    FUKUOKA: { country: '일본', image: fukuoka },
}

export const medicines = [
    { id: 'tirzepatide', name: '마운자로 · 젭바운드', detail: '티르제파타이드', terms: /마운자로|젭바운드/ },
    { id: 'semaglutide', name: '위고비 · 오젬픽', detail: '세마글루타이드', terms: /위고비|오젬픽/ },
    { id: 'insulin', name: '인슐린 주사펜 (노보래피드 · 란투스)', detail: '인슐린 주사펜', terms: /인슐린|노보래피드|란투스/ },
    { id: 'other', name: '기타 냉장 주사제 (항체·면역 주사)', detail: '휴미라 · 듀피젠트 등', terms: /휴미라|듀피젠트/ },
]

export { coolers } from './coolers.js'

export const placeKinds = {
    MEDICAL: { label: '병원·약국', color: '#328a83', icon: '+' },
    STAY: { label: '숙소', color: '#224775', icon: '▤' },
    AIRPORT: { label: '공항·허브', color: '#7140c1', icon: '✈' },
    OUTDOOR: { label: '관광·야외', color: '#bc7025', icon: '◇' },
}

const examplePhotos = { AIRPORT: airportPhoto, MEDICAL: clinicPhoto, STAY: hotelPhoto, OUTDOOR: attractionPhoto }

const presetPlaces = {
    TOKYO: [
        ['도쿄 하네다 국제공항 (T3)', '도쿄 오타구 하네다공항', 35.5494, 139.7798, 'AIRPORT'],
        ['신주쿠 프린스 호텔', '도쿄 신주쿠구 가부키초', 35.6954, 139.7011, 'STAY'],
        ['시부야 스크램블 교차로', '도쿄 시부야구', 35.6595, 139.7006, 'OUTDOOR'],
        ['도쿄 국립박물관', '도쿄 다이토구 우에노 공원', 35.7188, 139.7765, 'OUTDOOR'],
        ['우에노 공원', '도쿄 다이토구 우에노 공원', 35.7155, 139.7741, 'OUTDOOR'],
    ],
    OSAKA: [
        ['간사이 국제공항', '오사카부 이즈미사노시', 34.4347, 135.2441, 'AIRPORT'],
        ['도톤보리 강변', '오사카 주오구', 34.669, 135.5019, 'OUTDOOR'],
        ['오사카 역사박물관', '오사카 주오구', 34.6827, 135.5204, 'OUTDOOR'],
    ],
    BANGKOK: [
        ['수완나품 공항', '사뭇쁘라깐 방플리', 13.69, 100.75, 'AIRPORT'],
        ['시암 파라곤', '방콕 파툼완', 13.7463, 100.5347, 'OUTDOOR'],
        ['짜뚜짝 주말시장', '방콕 짜뚜짝', 13.7998, 100.5507, 'OUTDOOR'],
    ],
    PARIS: [
        ['샤를드골 공항', '파리 북동부 루아시', 49.0097, 2.5479, 'AIRPORT'],
        ['튈르리 정원', '파리 1구', 48.8636, 2.327, 'OUTDOOR'],
        ['루브르 박물관', '파리 1구', 48.8606, 2.3376, 'OUTDOOR'],
    ],
    BUSAN: [
        ['김해국제공항', '부산 강서구 공항진입로', 35.171, 128.946, 'AIRPORT'],
        ['해운대해수욕장', '부산 해운대구 해운대해변로', 35.1587, 129.1604, 'OUTDOOR'],
        ['부평깡통시장', '부산 중구 부평동', 35.1019, 129.0269, 'OUTDOOR'],
    ],
    FUKUOKA: [
        ['후쿠오카 공항', '후쿠오카시 하카타구', 33.5859, 130.4507, 'AIRPORT'],
        ['오호리 공원', '후쿠오카시 주오구', 33.5859, 130.3763, 'OUTDOOR'],
        ['캐널시티 하카타', '후쿠오카시 하카타구', 33.5897, 130.4109, 'OUTDOOR'],
    ],
}

export function catalogFor(city) {
    const preset = presetPlaces[city] ?? []
    const curated = curatedPlaces[city] ?? []
    const seen = new Set()
    const merged = []
    for (const entry of [...preset, ...curated]) {
        const key = String(entry[0] ?? '').normalize('NFKC').toLowerCase().replace(/[\s·\-()]/g, '')
        if (!key || seen.has(key)) continue
        seen.add(key)
        merged.push(entry)
    }
    return merged.map(([title, address, lat, lng, kind], index) => ({
        title, address, lat, lng, kind, source: 'PRESET', externalId: city + '-' + index,
    }))
}

export { kindOf }


export function placeKey(place) {
    return place.source + ':' + (place.externalId ?? place.placeId ?? place.title)
}

export function defaultPhotoFor(place) {
    return examplePhotos[kindOf(place)] ?? attractionPhoto
}
