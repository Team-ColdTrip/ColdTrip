import { placeName, placeHint } from './routeCandidates.js'

/** 문장에서 알아낸 조건만 반환한다. 인식하지 못한 조건은 null로 유지한다. */
export function parseQuickSetup(input, { cityCatalog, medicineCatalog, coolerCatalog }, ai = {}) {
    const text = String(input ?? '').trim()
    // '방콕하다'의 방콕은 장소가 아니다. 같은 문장에 실제 방콕이 있으면 남겨 둔다.
    const locationText = text.replace(/방콕을?\s*(?:좀\s*)?(?=하(?:다|고|는|려|면|자|기|며|던)|했|해(?:요|서|도|야|\s|$)|(?:할|한|중)(?:\s|$))/g, ' ')
    const stayHomeOnly = locationText !== text && !locationText.includes('방콕')
    const routeText = locationText.replace(/(?:오전|오후)?\s*\d{1,2}(?:시(?:\s*\d{1,2}분|\s*반)?|:\d{2})(?:쯤|경)?에?/g, ' ')
    // 모델이 판단을 보류한 필드를 규칙으로 다시 채우면 잘못된 핀이 생긴다.
    const named = name => placeHint(name) || (stayHomeOnly && name?.trim() === '방콕') ? null : placeName(name)
    const origin = Object.hasOwn(ai, 'origin') ? named(ai.origin) : named(routeText.match(/(?:^|[\s,])([가-힣A-Za-z]+?)\s*(?:에서\s*)?출발/)?.[1])
    const destination = Object.hasOwn(ai, 'destination') ? named(ai.destination) : named(routeText.match(/(?:^|[\s,])([가-힣A-Za-z]+?)\s*(?:(?:에|까지)\s*)?도착/)?.[1])
    const stops = (Array.isArray(ai.stops) ? ai.stops : Array.from(routeText.matchAll(/([가-힣A-Za-z]+?)\s*(?:경유|경우)(?=\s|$)/g), m => m[1]))
        .map(named).filter(Boolean)
    const entries = Object.entries(cityCatalog).filter(([code]) => !stayHomeOnly || code !== 'BANGKOK')
    const candidates = entries.filter(([, name]) => locationText.includes(name) && name !== origin && !stops.includes(name))
    const city = entries.find(([, name]) => destination?.includes(name))
        ?? candidates.find(([code]) => code === ai.city)
        ?? entries.find(([code, name]) => code === ai.city && origin !== name && !stops.includes(name))
        ?? (candidates.length === 1 ? candidates[0] : null)
    const medicine = medicineCatalog.find(({ terms }) => terms.test(text))
        ?? medicineCatalog.find(item => item.id === ai.medicine)
    const normalized = text.replace(/보냉팩\s*일반|일반\s*보냉팩/g, '일반 아이스팩')
    const cooler = coolerCatalog.find(({ terms }) => terms.test(normalized))
        ?? coolerCatalog.find(item => item.id === ai.cooler)
    const quantityMatch = text.match(/(\d+)\s*개/)
    const parsedQuantity = Number(ai.quantity ?? quantityMatch?.[1])
    const quantity = Number.isInteger(parsedQuantity) && parsedQuantity >= 1 && parsedQuantity <= 99
        ? parsedQuantity
        : null
    const mode = ai.mode ?? (/수령|받아오|약(?:을)?\s*받으러/.test(text) ? 'PICKUP_RETURN'
        : /지참|챙겨|들고|가져/.test(text) ? 'BRING_RETURN'
        : null)
    const opened = ai.opened ?? (/미개봉|새 약/.test(text) ? false : /개봉|쓰던 약/.test(text) ? true : null)
    const clock = text.match(/(오전|오후)?\s*(\d{1,2})시(?:\s*(?:(\d{1,2})분|(반)))?/)
    const hour = clock ? Number(clock[2]) : 24
    const minutes = Number(clock?.[3] ?? (clock?.[4] ? 30 : 0))
    const localHour = clock?.[1] ? hour % 12 + (clock[1] === '오후' ? 12 : 0) : hour
    const spoken = hour < 24 && (!clock?.[1] || (hour > 0 && hour <= 12)) && minutes < 60
        ? [localHour, minutes].map(n => String(n).padStart(2, '0')).join(':') : null
    const onlyArrival = /도착/.test(text) && !/출발/.test(text)
    const time = onlyArrival ? null : Object.hasOwn(ai, 'time') ? ai.time : text.match(/\b(?:[01]\d|2[0-3]):[0-5]\d\b/)?.[0] ?? spoken
    return {
        origin, destination, stops, opened, time,
        city: city?.[0] ?? null,
        cityLabel: city?.[1] ?? null,
        medicine: medicine?.id ?? null,
        medicineLabel: medicine?.terms?.exec(text)?.[0] ?? medicine?.name ?? null,
        cooler: cooler?.id ?? null,
        coolerLabel: cooler?.name ?? null,
        quantity,
        mode,
    }
}

export function quickSetupSteps(result) {
    return [
        { key: 'city', label: '여행지', recognized: Boolean(result.city), step: 1 },
        { key: 'mode', label: '지참 또는 현지 수령', recognized: Boolean(result.mode), step: 2 },
        { key: 'medicine', label: '약 종류', recognized: Boolean(result.medicine), step: 3 },
        { key: 'quantity', label: '약 수량', recognized: Boolean(result.quantity), step: 3 },
        { key: 'cooler', label: '보냉 장비', recognized: Boolean(result.cooler), step: 4 },
    ]
}

export function nextField(p) {
    if (!p.city) return 'city'
    if (!p.origin) return 'origin'
    if (!p.destination) return 'destination'
    if (p.mode === 'PICKUP_RETURN' && !p.stops.length) return 'pickupStop'
    if (!p.routeKnown) return 'stops'
    if (!p.time) return 'time'
    if (!p.mode) return 'mode'
    if (p.mode === 'PICKUP_RETURN' && !p.pickup) return 'pickup'
    if (!p.medicine) return 'medicine'
    if (!p.quantity) return 'quantity'
    if (p.opened == null) return 'opened'
    if (!p.cooler) return 'cooler'
    return ''
}

const questions = {
    city: '어느 도시로 여행하세요?',
    origin: '출발지는 어디인가요? 집이라면 가까운 역 이름을 적거나 지도에서 지정해 주세요.',
    destination: '어디까지 이동하세요? 숙소 이름이나 가까운 역을 알려 주세요.',
    pickupStop: '약을 받을 경유지 이름을 알려 주세요. 출발할 때 받는다면 “출발지 수령”이라고 적어 주세요.',
    stops: '중간에 들를 곳을 순서대로 알려 주세요. 바로 가면 “직행”이라고 적어 주세요.',
    time: '몇 시에 출발하세요?',
    mode: '처음부터 약을 들고 가세요, 아니면 이동 중에 받으세요?',
    pickup: '어느 경유지에서 약을 받으세요? 앞서 말한 장소 이름을 그대로 적어 주세요.',
    medicine: '어떤 약을 준비하세요?',
    quantity: '약은 몇 개 준비하세요?',
    opened: '약은 개봉했나요, 미개봉 상태인가요?',
    cooler: '어떤 보냉 장비를 사용하세요? 장비가 없으면 “보냉 없이”라고 적어 주세요.',
}

export function questionFor(field) {
    return questions[field] ?? ''
}

export function nextQuestion(plan) {
    return questionFor(nextField(plan))
}

function requestsCityChange(answer, label) {
    if (!label || !answer.includes(label)) return false
    const [before, after] = answer.split(label)
    if (/^\s*(?:말고|대신|아니|이?\s*아니)|(?:변경|바꾸|바꿔).{0,4}(?:않|말|마)/.test(after)) return false
    return /(?:여행지|여행 도시|목적지)\s*(?:는|은|를|을)?\s*$/.test(before)
        || /(?:말고|대신)\s*$/.test(before) && /^으?로/.test(after)
        || /^(?:으?로)?\s*(?:변경|바꿔|바꾸|수정)/.test(after)
}

// 매 응답은 변경분이다. 미응답(null)과 명시적인 미개봉(false)을 구별한다.
export function mergeTurn(previous, patch, answer) {
    const p = { ...previous }
    // 다른 질문에 섞여 나온 도시명만으로 확정된 여행지와 동선을 지우지 않는다.
    const changingCity = previous?.city && patch.city && previous.city !== patch.city
    if (changingCity && !requestsCityChange(answer, patch.cityLabel)) {
        patch = { ...patch, city: null, cityLabel: null }
    }
    for (const [key, value] of Object.entries(patch)) {
        if (key !== 'stops' && value != null) p[key] = value
    }
    if (previous?.city && patch.city && previous.city !== patch.city) {
        p.origin = patch.origin
        p.destination = patch.destination
        p.stops = []
        p.routeKnown = false
    }
    p.stops ??= []
    if (/직행|경유(?:지)?\s*없|바로\s*가|들를 곳 없/.test(answer)) {
        p.stops = []
        p.routeKnown = true
    } else if (patch.stops?.length) {
        p.stops = /추가|더 들/.test(answer) ? [...new Set([...p.stops, ...patch.stops])] : patch.stops
        p.routeKnown = true
    }
    if (/보냉\s*없이|장비\s*없/.test(answer)) {
        p.cooler = 'none'
        p.coolerLabel = '보냉 장비 없음'
    }
    if (/출발지(에서)?\s*(수령|받)/.test(answer)) {
        p.mode = 'BRING_RETURN'
        p.pickup = null
        p.receivedAtStart = true
        p.stops = previous?.stops ?? []
        p.routeKnown = previous?.routeKnown ?? false
    } else if (patch.mode) p.receivedAtStart = false
    if (p.mode === 'PICKUP_RETURN') {
        p.pickup = p.stops.length === 1 ? p.stops[0] :
            p.stops.includes(previous?.pickup) ? previous.pickup : null
    }
    return p
}

export function describeTrip(p) {
    const lines = []
    if (p.cityLabel) lines.push('여행지는 ' + p.cityLabel + '입니다.')
    const from = p.origin ? p.origin + '에서 ' : ''
    if (p.time || from) lines.push((p.time ? p.time + '에 ' : '') + from + '출발해요.')
    const via = p.stops.length === 1 ? p.stops[0] + '에 들른 뒤 ' : p.stops.length ? p.stops.join(', ') + ' 순서로 들른 뒤 ' : p.routeKnown ? '경유 없이 ' : ''
    if (p.destination) lines.push(via + '최종 목적지인 ' + p.destination + '까지 이동해요.')
    else if (p.stops.length) lines.push('중간에 ' + p.stops.join(', ') + '에 들러요.')
    const drug = (p.opened == null ? '' : p.opened ? '개봉한 ' : '미개봉 ') +
        (p.medicineLabel || '약') + (p.quantity ? ' ' + p.quantity + '개' : '')
    if (p.mode && !p.medicine && !p.quantity && p.opened == null) {
        lines.push(p.mode === 'BRING_RETURN' ? '약은 직접 가져가요.' : '약은 현지에서 받아요.')
    } else if (p.medicine || p.quantity || p.opened != null) {
        lines.push('준비하실 약은 ' + drug + '입니다. ' + (p.mode === 'BRING_RETURN' ? (p.receivedAtStart ? '출발지에서 받아 이동해요.' : '직접 가져가실 예정이에요.') :
            p.mode === 'PICKUP_RETURN' ? (p.pickup ? p.pickup + '에서 받아요.' : '현지에서 받아요.') : ''))
    }
    if (p.cooler) lines.push(p.cooler === 'none' ? '보냉 장비는 사용하지 않아요.' : '보냉 장비는 ' + p.coolerLabel + '입니다.')
    return lines.join(' ') || '아직 확인된 여행 조건이 없어요.'
}
