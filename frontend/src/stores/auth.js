import { defineStore } from 'pinia'
import { ref } from 'vue'
import { accountApi } from '../auth/api.js'

const sessionKey = 'coldtrip.auth'

// 브라우저가 탭 저장소를 차단하면 현재 페이지의 메모리에서만 인증 상태를 유지한다.
export const tabStorage = (() => {
    try {
        return window.sessionStorage
    } catch {
        return null
    }
})()

function readSession() {
    try {
        return JSON.parse(tabStorage?.getItem(sessionKey))
    } catch {
        return null
    }
}

export const useAuthStore = defineStore('auth', () => {
    const profile = ref(null)
    const expired = ref(false)
    const accessToken = ref(null)
    let session = readSession()
    let pendingProfile
    let expiryTimer

    function valid(value) {
        return typeof value?.accessToken === 'string' && value.accessToken.length > 0
            && Date.parse(value.expiresAt) > Date.now()
    }

    function scheduleExpiry() {
        clearTimeout(expiryTimer)
        expiryTimer = setTimeout(expireSession, Date.parse(session.expiresAt) - Date.now())
    }

    function expireSession() {
        clearSession()
        expired.value = true
    }

    function currentSession() {
        if (session && !valid(session)) expireSession()
        const original = session
        return { token: original?.accessToken, isCurrent: () => original === session }
    }

    function clearSession() {
        clearTimeout(expiryTimer)
        pendingProfile = undefined
        session = null
        accessToken.value = null
        profile.value = null
        tabStorage?.removeItem(sessionKey)
    }

    function setSession(result) {
        if (!valid(result)) {
            throw new Error('로그인 응답을 확인할 수 없어요. 다시 시도해 주세요.')
        }
        tabStorage?.setItem(sessionKey, JSON.stringify(result))
        expired.value = false
        session = result
        accessToken.value = result.accessToken
        pendingProfile = undefined
        scheduleExpiry()
        profile.value = null
    }

    async function refresh() {
        const { token, isCurrent } = currentSession()
        if (!token) return null
        if (pendingProfile?.token === token) return pendingProfile.request

        const request = accountApi.profile(token)
            .then((result) => {
                if (isCurrent()) profile.value = result
                return profile.value
            })
            .catch((error) => {
                if (error.status !== 401) throw error
                if (isCurrent()) expireSession()
                return profile.value
            })
            .finally(() => {
                if (pendingProfile?.request === request) pendingProfile = undefined
            })

        pendingProfile = { token, request }
        return request
    }

    if (valid(session)) {
        accessToken.value = session.accessToken
        scheduleExpiry()
    } else if (session) {
        clearSession()
    }

    return { profile, expired, accessToken, currentSession, setSession, clearSession, refresh }
})
