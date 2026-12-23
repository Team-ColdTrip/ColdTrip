import { defineStore } from 'pinia'
import { coolers, customCooler } from './coolers.js'
import { cities } from './plan.js'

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
        coolerTouched: false,
        plan: {
            cityCode: '',
            mode: 'BRING_RETURN',
            modifiers: { flightDelayHours: 0, heatwaveDeltaC: 0, securityDelayMinutes: 0 },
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
            includeFlight: false,
            flightToHomeMinutes: 60,
            packMinutes: 240,
            packC: 0,
            customPackMinutes: 240,
            customPackC: 0,
            halfMinutes: 60,
            totalUsd: 0,
            additionalJpy: 0,
        },
    }),
    actions: {
        setCity(city) {
            if (this.plan.cityCode === city) return
            if (!Object.hasOwn(cities, city)) return
            this.plan.cityCode = city
            this.plan.origin = null
            this.plan.destination = null
            this.plan.waypoints = [{ id: ++this.nextWaypointId, place: null, stayMinutes: 30 }]
            this.plan.pickupId = null
        },
        setMode(mode) {
            if (this.plan.mode === mode) return
            this.plan.mode = mode
            if (mode === 'BRING_RETURN') this.plan.pickupId = null
        },
        setDeparture(date, time) {
            if (date && time && date + 'T' + time !== this.plan.departureAt) {
                Object.assign(this.plan, initialSchedule(date, time))
            }
        },
        setCooler(id) {
            const option = id === customCooler.id ? customCooler : coolers.find(item => item.id === id)
            if (!option) return
            this.coolerTouched = true
            if (this.plan.cooler === id) return
            if (this.plan.cooler === customCooler.id) {
                this.plan.customPackMinutes = this.plan.packMinutes
                this.plan.customPackC = this.plan.packC
            }
            Object.assign(this.plan, {
                cooler: id,
                packMinutes: id === customCooler.id ? (this.plan.customPackMinutes ?? 240) : option.minutes,
                packC: id === customCooler.id ? (this.plan.customPackC ?? 0) : option.temp,
                halfMinutes: option.half,
            })
        },
        /** 로그인 사용자의 기본 보냉 키트를 사용자가 직접 바꾸지 않았을 때만 적용한다. */
        applyCoolerPreference(id) {
            const option = coolers.find((item) => item.id === id)
            if (!option) return false
            Object.assign(this.plan, { cooler: id, packMinutes: option.minutes, packC: option.temp, halfMinutes: option.half })
            return true
        },
    },
})
