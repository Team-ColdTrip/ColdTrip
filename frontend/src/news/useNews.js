import { isRef, ref, toValue, watch } from 'vue'
import { listNews } from '../api/news.js'

export function useNews(initialCity = '') {
    const cityCode = ref(toValue(initialCity) ?? '')
    const items = ref([])
    const loading = ref(false)
    const error = ref('')
    let pending
    let generation = 0

    function cancel() {
        generation += 1
        pending?.abort()
        pending = undefined
        loading.value = false
    }

    // 부모가 넘긴 도시가 바뀌면 수동 선택값도 새 도시로 맞추고 목록을 다시 불러온다.
    if (isRef(initialCity) || typeof initialCity === 'function') {
        watch(initialCity, value => {
            cityCode.value = value ?? ''
            load()
        }, { flush: 'sync' })
    }

    async function load() {
        pending?.abort()
        const request = new AbortController()
        const requestId = ++generation
        pending = request
        loading.value = true
        error.value = ''
        try {
            const result = await listNews(cityCode.value || undefined, request.signal)
            if (requestId !== generation || pending !== request) return false
            items.value = result
            return true
        } catch (failure) {
            if (request.signal.aborted || requestId !== generation) return false
            const status = failure?.response?.status
            error.value = status === 401 || status === 403
                ? '로그인 후 여행 소식을 확인할 수 있어요.'
                : '여행 소식을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
            items.value = []
            return false
        } finally {
            if (requestId === generation && pending === request) {
                pending = undefined
                loading.value = false
            }
        }
    }

    return { cityCode, items, loading, error, load, cancel }
}
