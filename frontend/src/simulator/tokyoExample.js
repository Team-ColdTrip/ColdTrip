// 화면을 처음 열었을 때만 보여 주는 예시다. 실제 판정은 서버에서 받는다.
function sample(temperatures, airportMarginMin, verdict) {
    return {
        samples: temperatures.map((temperatureC, i) => ({ elapsedMinutes: i * 60, temperatureC })),
        minTempC: 5, maxTempC: temperatures.at(-1), airportMarginMin, verdict,
        freezeRisk: false, heatRisk: false, customsApplicable: true, customsCompliant: true,
    }
}
export const exampleReport = {
    ...sample([5, 5.1, 5.4, 5.7, 6.2], 80, 'SAFE'),
    before: sample([5, 5.2, 5.7, 6.5, 7.4], 30, 'CAUTION'),
}

function route(stayMinutes) {
    return {
        pickupIndex: 0,
        itinerary: {
            start: { latitude: 35.68, longitude: 139.76 },
            stops: [{ location: { latitude: 35.67, longitude: 139.77 }, stayMinutes, title: '긴자 수령지', placeType: 'MEDICAL' }],
            airport: { latitude: 35.55, longitude: 139.78 },
        },
    }
}

export function createTokyoRequest(stayMinutes) {
    return {
        cityCode: 'TOKYO', mode: 'PICKUP_RETURN',
        departureAt: '2026-12-16T10:00:00',
        schedule: {
            recommendedArrival: '2026-12-16T11:00:00',
            checkInDeadline: '2026-12-16T12:00:00',
        },
        flightAt: '2026-12-16T13:00:00',
        flightToHomeMinutes: 60, carriedMinutes: 0,
        conditions: { initialC: 5, lowerC: 2, upperC: 8, packC: 5, packMinutes: 240, halfMinutes: 60 },
        purchases: { totalUsd: 790, additionalJpy: 100 },
        before: route(60), route: route(stayMinutes),
    }
}
