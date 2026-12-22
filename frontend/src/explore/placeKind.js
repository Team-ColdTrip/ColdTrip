export function kindOf(place) {
    if (place.kind) return place.kind
    const name = [place.title, place.category].filter(Boolean).join(' ')
    if (/공항|airport|aéroport/i.test(name)) return 'AIRPORT'
    if (/약국|병원|의원|클리닉|pharmacy|clinic|hospital/i.test(name)) return 'MEDICAL'
    if (/숙소|호텔|리조트|료칸|hotel|resort|ryokan/i.test(name)) return 'STAY'
    return 'OUTDOOR'
}
