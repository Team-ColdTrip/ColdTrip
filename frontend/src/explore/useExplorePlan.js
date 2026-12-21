import { defineStore } from 'pinia'
import { catalogFor, coolers } from './prototypeOptions.js'

function localDate() {
    const now = new Date()
    return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

function initialSchedule(date, time) {
    const departureAt = date + 'T' + time
    const start = Date.parse(departureAt + ':00Z')
    const later = (hours) => new Date(start + hours * 3600000).toISOString().slice(0, 16)
    return { departureAt, recommendedArrival: later(3), checkInDeadline: later(4), flightAt: later(5) }
}

export const useExplorePlan = defineStore('explore-plan', {
    state: () => ({
        step: 1,
        nextWaypointId: 0,
        automaticPickup: null,
        plan: {
            cityCode: '',
            mode: 'BRING_RETURN',
            medicine: 'tirzepatide',
            opened: false,
            quantity: 3,
            cooler: 'ice',
            origin: null,
            destination: null,
            waypoints: [],
            pickupId: null,
            carriedMinutes: 0,
            ...initialSchedule(localDate(), '08:00'),
            flightToHomeMinutes: 60,
            packMinutes: 240,
            packC: 0,
            halfMinutes: 60,
            totalUsd: 0,
            additionalJpy: 0,
        },
    }),
    actions: {
        setCity(city) {
            if (this.plan.cityCode === city) return
            const [airport, pickup, first, ...sampleStops] = catalogFor(city)
            if (!airport) return
            this.plan.cityCode = city
            this.plan.origin = first
            this.plan.destination = airport
            this.plan.waypoints = sampleStops.map((place, index) => ({
                id: ++this.nextWaypointId, place, stayMinutes: index === 0 ? 60 : 30,
            }))
            this.plan.pickupId = null
            this.automaticPickup = null
            if (this.plan.mode === 'PICKUP_RETURN') this.addPickup(pickup)
        },
        setMode(mode) {
            if (this.plan.mode === mode) return
            this.plan.mode = mode
            if (mode === 'BRING_RETURN') {
                const first = this.plan.waypoints[0]
                // 자동 추가 이후 장소·체류 시간·순서가 유지된 경우에만 정리한다.
                if (first && this.automaticPickup?.snapshot === JSON.stringify(first)) {
                    this.plan.waypoints.shift()
                }
                this.plan.pickupId = null
                this.automaticPickup = null
            }
            if (mode === 'PICKUP_RETURN' && !this.plan.pickupId) {
                const pickup = catalogFor(this.plan.cityCode)[1]
                if (pickup) this.addPickup(pickup)
            }
        },
        addPickup(place) {
            const existing = this.plan.waypoints.find((stop) => stop.place.externalId === place.externalId && stop.place.source === place.source)
            if (existing) {
                this.plan.pickupId = existing.id
                return
            }
            const id = ++this.nextWaypointId
            const stop = { id, place, stayMinutes: 15 }
            this.plan.waypoints.unshift(stop)
            this.automaticPickup = { snapshot: JSON.stringify(stop) }
            this.plan.pickupId = id
        },
        setDeparture(date, time) {
            if (date && time && date + 'T' + time !== this.plan.departureAt) {
                Object.assign(this.plan, initialSchedule(date, time))
            }
        },
        setCooler(id) {
            const option = coolers.find((item) => item.id === id)
            if (!option || this.plan.cooler === id) return
            Object.assign(this.plan, { cooler: id, packMinutes: option.minutes, packC: option.temp, halfMinutes: option.half })
        },
    },
})
