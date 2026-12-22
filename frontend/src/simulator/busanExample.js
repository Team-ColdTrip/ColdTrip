function route(stayMinutes) {
    return {
        pickupIndex: 0,
        itinerary: {
            start: { latitude: 35.1578, longitude: 129.0596 },
            stops: [
                { location: { latitude: 35.1578, longitude: 129.0596 }, stayMinutes: 10, title: '서면 수령지', placeType: 'MEDICAL' },
                { location: { latitude: 35.1587, longitude: 129.1604 }, stayMinutes, title: '해운대해수욕장', placeType: 'OUTDOOR' },
            ],
            airport: { latitude: 35.1710, longitude: 128.9460 },
        },
    }
}

/** W05 계획 저장 전 W11이 재사용하는 결정론적 부산 S02 예시다. */
export function createBusanRequest(stayMinutes = 70, beforeMinutes = 80) {
    return {
        cityCode: 'BUSAN',
        mode: 'PICKUP_RETURN',
        departureAt: '2026-12-18T10:00:00',
        schedule: {
            recommendedArrival: '2026-12-18T11:00:00',
            checkInDeadline: '2026-12-18T12:00:00',
        },
        flightAt: '2026-12-18T13:00:00',
        flightToHomeMinutes: 60,
        carriedMinutes: 0,
        conditions: {
            initialC: 5,
            lowerC: 2,
            upperC: 8,
            packC: 5,
            packMinutes: 240,
            halfMinutes: 60,
        },
        purchases: { totalUsd: 0, additionalJpy: 0 },
        before: route(beforeMinutes),
        route: route(stayMinutes),
    }
}
