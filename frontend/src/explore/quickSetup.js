/** 문장에서 알아낸 조건만 반환한다. 인식하지 못한 조건은 null로 유지한다. */
export function parseQuickSetup(input, { cityCatalog, medicineCatalog, coolerCatalog }, ai = {}) {
    const text = String(input ?? '').trim()
    const origin = ai.origin || text.match(/([가-힣A-Za-z]+?)\s*(?:에서\s*)?출발/)?.[1] || null
    const destination = ai.destination || text.match(/([가-힣A-Za-z]+?)\s*(?:에\s*)?도착/)?.[1] || null
    const stops = ai.stops?.length ? ai.stops : Array.from(text.matchAll(/([가-힣A-Za-z]+?)\s*(?:경유|경우)(?=\s|$)/g), m => m[1])
    const entries = Object.entries(cityCatalog)
    const candidates = entries.filter(([, name]) => text.includes(name) && name !== origin && !stops.includes(name))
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
    const parsedQuantity = Number(quantityMatch?.[1] ?? ai.quantity)
    const quantity = Number.isInteger(parsedQuantity) && parsedQuantity >= 1 && parsedQuantity <= 99
        ? parsedQuantity
        : null
    const mode = /수령|받아오/.test(text) ? 'PICKUP_RETURN'
        : /지참|챙겨|들고|가져/.test(text) ? 'BRING_RETURN'
        : ai.mode ?? null
    const opened = /미개봉|새 약/.test(text) ? false : /개봉|쓰던 약/.test(text) ? true : ai.opened ?? null
    const time = ai.time ?? text.match(/\b(?:[01]\d|2[0-3]):[0-5]\d\b/)?.[0] ?? null
    return {
        origin, destination, stops, opened, time,
        city: city?.[0] ?? null,
        cityLabel: city?.[1] ?? null,
        medicine: medicine?.id ?? null,
        medicineLabel: medicine?.name ?? null,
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