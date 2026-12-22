import { coolers } from './coolers.js'

const STORAGE_PREFIX = 'coldtrip.cooler.'
export const DEFAULT_COOLER = 'ice'

export function coolerStorageKey(email) {
    return STORAGE_PREFIX + String(email ?? '').trim().toLowerCase()
}

export function isCoolerId(id) {
    return coolers.some(option => option.id === id)
}

function defaultStorage() {
    try {
        return window.localStorage
    } catch {
        return null
    }
}

/** 로그인한 사용자의 기본 보냉 키트 id. 저장된 값이 없거나 잘못되면 기본값('ice')을 쓴다. */
export function readCoolerPreference(email, storage = defaultStorage()) {
    if (!email || !storage) return DEFAULT_COOLER
    try {
        const saved = storage.getItem(coolerStorageKey(email))
        return isCoolerId(saved) ? saved : DEFAULT_COOLER
    } catch {
        return DEFAULT_COOLER
    }
}

export function saveCoolerPreference(email, coolerId, storage = defaultStorage()) {
    if (!email || !isCoolerId(coolerId) || !storage) return false
    try {
        storage.setItem(coolerStorageKey(email), coolerId)
        return true
    } catch {
        return false
    }
}
