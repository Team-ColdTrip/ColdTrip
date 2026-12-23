import { ref } from 'vue'
import { deleteTrip, getTrip, listTrips, renameTrip, updateTrip } from '../api/trips.js'

function messageFor(error, fallback) {
    const status = error?.response?.status
    if (status === 401 || status === 403) return '로그인 후 다시 시도해 주세요.'
    if (status === 404) return '일정을 찾을 수 없어요. 목록을 새로 불러와 주세요.'
    if (status === 409) return '다른 화면에서 먼저 수정했어요. 새로고침한 뒤 다시 시도해 주세요.'
    return fallback
}

export function useTrips() {
    const trips = ref([])
    const selected = ref(null)
    const loading = ref(false)
    const detailLoading = ref(false)
    const busyId = ref(null)
    const error = ref('')
    const notice = ref('')
    const needsRefresh = ref(false)
    const needsLogin = ref(false)

    let listRequestId = 0
    let detailRequestId = 0

    function showFailure(failure, fallback) {
        error.value = messageFor(failure, fallback)
        needsRefresh.value = failure?.response?.status === 409
        needsLogin.value = [401, 403].includes(failure?.response?.status)
    }

    function findTrip(tripId) {
        const fromList = trips.value.find((trip) => trip.id === tripId)
        return fromList ?? (selected.value?.id === tripId ? selected.value : null)
    }

    function replaceSummary(updated) {
        trips.value = trips.value.map((trip) => (trip.id === updated.id ? { ...trip, ...updated } : trip))
        if (selected.value?.id === updated.id) {
            selected.value = { ...selected.value, ...updated }
        }
    }

    async function loadTrips() {
        ++detailRequestId
        detailLoading.value = false
        selected.value = null
        const requestId = ++listRequestId
        loading.value = true
        error.value = ''
        notice.value = ''
        needsRefresh.value = false
        needsLogin.value = false
        try {
            const result = await listTrips()
            if (requestId === listRequestId) trips.value = Array.isArray(result) ? result : []
        } catch (failure) {
            if (requestId === listRequestId) showFailure(failure, '일정 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.')
        } finally {
            if (requestId === listRequestId) loading.value = false
        }
    }

    async function selectTrip(tripId, allowRefresh = true) {
        const requestId = ++detailRequestId
        detailLoading.value = true
        error.value = ''
        notice.value = ''
        needsRefresh.value = false
        needsLogin.value = false
        try {
            const result = await getTrip(tripId)
            if (requestId !== detailRequestId) return
            const known = findTrip(result.id)
            const isOlder = known && Number.isFinite(known.version) && Number.isFinite(result.version)
                && result.version < known.version
            if (isOlder) {
                const needsDetail = selected.value?.id !== result.id
                    || selected.value?.version !== known.version
                if (needsDetail && allowRefresh) {
                    await selectTrip(result.id, false)
                }
                return
            }
            selected.value = result
            const { id, title, version, createdAt } = result
            replaceSummary({ id, title, version, createdAt })
        } catch (failure) {
            if (requestId !== detailRequestId) return
            showFailure(failure, '저장된 일정을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.')
            if (failure?.response?.status === 404) selected.value = null
        } finally {
            if (requestId === detailRequestId) detailLoading.value = false
        }
    }

    async function rename(tripId, title) {
        const cleanTitle = title.trim()
        const current = findTrip(tripId)
        if (!cleanTitle || !current || busyId.value !== null) return false
        busyId.value = tripId
        error.value = ''
        notice.value = ''
        needsRefresh.value = false
        needsLogin.value = false
        try {
            const result = await renameTrip(tripId, cleanTitle, current.version)
            replaceSummary(result ?? { id: tripId, title: cleanTitle, version: current.version + 1 })
            notice.value = '제목을 바꿨어요.'
            return true
        } catch (failure) {
            showFailure(failure, '제목을 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.')
            return false
        } finally {
            busyId.value = null
        }
    }

    async function remove(tripId) {
        const current = findTrip(tripId)
        if (!current || busyId.value !== null) return false
        busyId.value = tripId
        error.value = ''
        notice.value = ''
        needsRefresh.value = false
        needsLogin.value = false
        try {
            await deleteTrip(tripId, current.version)
            ++detailRequestId
            detailLoading.value = false
            trips.value = trips.value.filter((trip) => trip.id !== tripId)
            if (selected.value?.id === tripId) selected.value = null
            notice.value = '일정을 삭제했어요.'
            return true
        } catch (failure) {
            showFailure(failure, '일정을 삭제하지 못했어요. 잠시 후 다시 시도해 주세요.')
            return false
        } finally {
            busyId.value = null
        }
    }

    async function refresh() {
        const selectedId = selected.value?.id
        await loadTrips()
        if (!selectedId || error.value) return
        if (trips.value.some((trip) => trip.id === selectedId)) await selectTrip(selectedId)
        else selected.value = null
    }

    async function recheck() {
        const current = selected.value
        if (!current?.request || busyId.value !== null) return false
        busyId.value = current.id
        error.value = ''
        notice.value = ''
        needsRefresh.value = false
        needsLogin.value = false
        try {
            const result = await updateTrip(
                current.id,
                current.title,
                current.request,
                current.version,
                current.personalization,
            )
            selected.value = result
            replaceSummary(result)
            notice.value = result.status === 'CURRENT'
                ? '최신 조건을 반영해 일정을 업데이트했어요.'
                : result.status === 'STALE'
                    ? '최신 조건에서도 차이가 있어요. 저장된 결과를 확인해 주세요.'
                    : '최신 조건을 확인하지 못했어요. 잠시 후 다시 확인해 주세요.'
            return true
        } catch (failure) {
            showFailure(failure, '최신 조건으로 다시 확인하지 못했어요. 잠시 후 다시 시도해 주세요.')
            return false
        } finally {
            busyId.value = null
        }
    }

    return {
        trips, selected, loading, detailLoading, busyId, error, notice, needsRefresh, needsLogin,
        loadTrips, selectTrip, rename, remove, refresh, recheck,
    }
}
