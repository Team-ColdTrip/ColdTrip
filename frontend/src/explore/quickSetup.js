/** 문장에서 알아낸 조걸만 반환한다. 인식하지 못한 조건은 null로 유지한다. */
export function parseQuickSetup(input, { cityCatalog, medicineCatalog, coolerCatalog }) {
    const text = String(input ?? '').trim()
    const city = Object.entries(cityCatalog).find(([, name]) => text.includes(name))
    const medicine = medicineCatalog.find(({ terms }) => terms.test(text))
    const cooler = coolerCatalog.find(({ terms }) => terms.test(text))
    const quantityMatch = text.match(/(\d+)\s*개/)
    const parsedQuantity = Number(quantityMatch?.[1])
    const quantity = Number.isInteger(parsedQuantity) && parsedQuantity >= 1 && parsedQuantity <= 99
        ? parsedQuantity
        : null
    const mode = /현지에서|수령|받아오/.test(text) ? 'PICKUP_RETURN'
        : /지참|챙겨|들고|가져/.test(text) ? 'BRING_RETURN'
        : null
    return {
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
        { key: 'cooler', label: '볼냉 장비', recognized: Boolean(result.cooler), step: 4 },
    ]
}