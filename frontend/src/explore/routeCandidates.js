import { cities, hasCoordinates } from './plan.js'
import { cityCenter } from './travelCities.js'

const normalize = text => (text ?? '').normalize('NFKC').toLowerCase().replace(/[\s·-]/g, '')
export function displayPlaceTitle(title) {
    const text = String(title ?? '').trim()
    return text ? text.split(/[;；]/)[0].trim() : ''
}
export function displayPlaceAddress(address) {
    const text = String(address ?? '').trim()
    if (!text) return ''
    return text.split(',').map(part => part.split(/[;；]/)[0].trim()).filter(Boolean).join(', ')
}
// 공식 약도 https://mil-clinic.com/clinic/access
const mil = { title: 'MIL CLINIC OSAKA', address: '大阪府大阪市中央区西心斎橋1-5-27 福太郎心斎橋ビル 7F',
    lat: 34.672491, lng: 135.499895, source: 'PRESET', externalId: 'mil-clinic-osaka',
    cityCode: 'OSAKA', category: 'MEDICAL', kind: 'MEDICAL' }
export function verifiedPlaces(name, city) {
    if (city && city !== 'OSAKA' && city !== 'ETC') return []
    const word = normalize(name).replace(/^밀/, 'mil').replace('클리닉', 'clinic').replace('오사카', 'osaka')
    return word.length >= 3 && (normalize(mil.title).includes(word) || (word.includes('西心斎橋') && normalize(mil.address).includes(word)))
        ? [{ ...mil }] : []
}
const distance = (a, b) => 111 * Math.hypot(a.lat - b.lat,
    (a.lng - b.lng) * Math.cos(a.lat * Math.PI / 180))


const aliases = /^(?:우리|내|저희|예약한|묵는)?(?:집|자택|본가|숙소|숙박시설|호텔|리조트|회사|직장|병원|의원|약국|공항|역|터미널|학교|집근처|숙소근처)$/
const timePart = /^(?:(?:오전|오후|새벽|저녁|아침|낮|밤)?(?:\d{1,2}|한|두|세|네|다섯|여섯|일곱|여덟|아홉|열|열한|열두)?(?:시(?:간)?(?:반|\d{1,2}분)?|분|:\d{2})|오전|오후|정오|자정|반|도착지|출발지|경유지|직행|없음|바로|직접|최종|에|에서|까지|쯤)(?:에|쯤|경)?$/

export function placeName(value) {
    const name = value?.trim()
    if (!name || timePart.test(normalize(name)) || /^\d+$/.test(name)) return null
    return name
}

export function placeHint(name) {
    const word = normalize(name)
    if (!placeName(name)) return '장소 이름을 입력해 주세요.'
    if (/^(우리|내|저희)?(집|자택|본가|집근처)$/.test(word)) return '집 주소 대신 가까운 역을 찾거나 지도에 표시해 주세요.'
    if (aliases.test(word)) return '정확한 장소 이름이나 근처 역을 입력하거나 지도에서 지정해 주세요.'
    if (word.length < 2) return '두 글자 이상으로 검색하거나 지도에서 지정해 주세요.'
    return ''
}

export function inCity(place, city) {
    const center = cityCenter(city)
    return hasCoordinates(place) && (!center || distance(center, place) <= 100)
}

// 장소 이름이 정확히 일치하고 같은 도시권에 후보가 하나인 경우에만 미리 선택한다.
export function rankPlaces(name, city, items) {
    if (placeHint(name)) return { selected: null, candidates: [] }
    const query = normalize(name)
    // '오사카 난바'처럼 도시 이름을 붙여 찾으면 도시 이름을 뗀 이름으로도 맞춘다.
    const cityName = normalize(cities[city] ?? '')
    const shortQuery = cityName && query.startsWith(cityName) ? query.slice(cityName.length) : ''
    const exactQueries = [query, shortQuery].filter(value => value.length >= 2)
    // '난바역'처럼 역 이름은 '역'을 뗀 제목('난바')도 같은 곳으로 본다.
    const relaxedQueries = exactQueries.filter(value => value.endsWith('역'))
        .map(value => value.slice(0, -1)).filter(value => value.length >= 2)
    const matchesQuery = value => exactQueries.some(q => value.includes(q)) || relaxedQueries.some(q => value.includes(q))
    const candidates = []
    const scored = items.filter(item => inCity(item, city) && item.title && matchesQuery(normalize(item.title)))
        .map(place => {
            const parts = normalize(place.title).split(/[;；]/)
            const exact = parts.every(part => exactQueries.includes(part))
            const relaxed = !exact && parts.every(part => relaxedQueries.includes(part))
            return { place, exact, relaxed }
        })
        .sort((a, b) => Number(b.exact) - Number(a.exact) || Number(b.relaxed) - Number(a.relaxed))
    for (const entry of scored) {
        if (candidates.some(other => normalize(other.place.title) === normalize(entry.place.title)
            && distance(other.place, entry.place) < 0.2)) continue
        candidates.push(entry)
    }
    const exactMatches = candidates.filter(item => item.exact)
    const matches = exactMatches.length ? exactMatches : candidates.filter(item => item.relaxed)
    const selected = matches.length === 1 && cityCenter(city)
        ? matches[0].place : null
    return { selected, candidates: candidates.slice(0, 4) }
}

export async function findRoutePlaces(rows, city, local, search, signal) {
    const queue = rows.filter(row => !row.place)
    const cache = new Map()
    const lookup = async name => {
        if (placeHint(name)) return { selected: null, candidates: [] }
        const verified = verifiedPlaces(name, city)
        if (verified.length) return { selected: null, candidates: verified.map(place => ({ place })) }
        const known = rankPlaces(name, city, local)
        if (known.selected) return known
        const items = []
        try {
            await search(name, signal, results => items.push(...results), null, cityCenter(city), city)
        } catch {
            // 일부 제공자만 응답해도 받은 후보는 유지한다.
        }
        const ranked = rankPlaces(name, city, items)
        const prefix = cities[city] + ' '
        if (ranked.candidates.length || !name.startsWith(prefix) || signal.aborted) return ranked
        // ‘오사카 난바역’의 도시명은 이미 검색 중심점에 반영되어 있다.
        const short = name.slice(prefix.length).trim()
        if (placeHint(short)) return ranked
        try {
            await search(short, signal, results => items.push(...results), null, cityCenter(city), city)
        } catch {
            // 첫 요청에서 받은 결과도 짧은 이름으로 다시 평가한다.
        }
        return rankPlaces(short, city, items)
    }
    for (const row of queue) row.loading = true
    async function run() {
        while (queue.length && !signal.aborted) {
            const row = queue.shift()
            if (!cache.has(row.name)) cache.set(row.name, lookup(row.name))
            const { selected, candidates } = await cache.get(row.name)
            if (signal.aborted) return
            if (!row.place) {
                row.candidates = candidates
                if (selected) row.place = { ...selected, title: selected.title.split(/[;；]/)[0], cityCode: city }
            }
            row.loading = false
        }
    }
    await Promise.all([run(), run(), run()])
}
