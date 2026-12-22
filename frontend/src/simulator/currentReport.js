import { tabStorage } from '../stores/auth.js'

const key = 'coldtrip.currentReport'

function validPayload(value) {
    return value && typeof value === 'object'
        && value.request?.route?.itinerary && Array.isArray(value.request.route.itinerary.stops)
        && Array.isArray(value.report?.samples)
        && typeof value.report?.verdict === 'string'
}

export function writeCurrentReport(payload, storage = tabStorage) {
    if (!storage || !validPayload(payload)) return false
    try {
        storage.setItem(key, JSON.stringify({
            request: payload.request,
            report: payload.report,
            personalization: payload.personalization ?? null,
        }))
        return true
    } catch {
        return false
    }
}

export function readCurrentReport(storage = tabStorage) {
    if (!storage) return null
    try {
        const value = JSON.parse(storage.getItem(key))
        return validPayload(value) ? value : null
    } catch {
        return null
    }
}