import { apiClient } from './client.js'

const PLACE_SEARCH_TIMEOUT_MS = 15_000
const PLACE_PHOTO_TIMEOUT_MS = 12_000

// 국내 도시는 TourAPI, 해외 도시는 Google Places만 조회한다.
const DOMESTIC_CITIES = new Set(['BUSAN'])

export async function searchPlaces(query, signal, onResults, contentType = null, center = null, city = null) {
    const domesticCity = city && DOMESTIC_CITIES.has(city) ? city : null
    const overseasCity = Boolean(city) && !domesticCity
    const nearby = center && Number.isFinite(center.lat) && Number.isFinite(center.lng) ? { lat: center.lat, lng: center.lng } : {}
    const requests = []
    if (!overseasCity) {
        requests.push(['/places', {
            params: { q: query, ...(domesticCity ? { city: domesticCity } : {}), ...(contentType ? { contentType } : {}) },
            signal, timeout: PLACE_SEARCH_TIMEOUT_MS,
        }])
    }
    if (!domesticCity) {
        requests.push(['/places/autocomplete', { params: { q: query, ...nearby }, signal, timeout: PLACE_SEARCH_TIMEOUT_MS }])
    }
    const results = await Promise.allSettled(requests.map(async ([path, config]) => {
        const { data } = await apiClient.get(path, config)
        if (!Array.isArray(data?.data)) {
            throw new Error('Invalid place search response')
        }
        onResults(data.data, path === '/places/autocomplete')
    }))
    return { incomplete: results.some((result) => result.status === 'rejected') }
}

export async function searchNearbyPlaces(center, category, signal) {
    try {
        const { data } = await apiClient.get('/places/nearby', {
            params: { lat: center.lat, lng: center.lng, category },
            signal, timeout: PLACE_SEARCH_TIMEOUT_MS,
        })
        if (!Array.isArray(data?.data)) throw new Error('Invalid nearby place response')
        return data.data
    } catch (error) {
        throw placeRequestError(error, '주변 장소를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.')
    }
}
export async function loadPlacePhotos(places, signal) {
    const ids = [...new Set(places.filter((place) => place.source === 'GEOAPIFY')
        .map((place) => place.externalId).filter(Boolean))]
    if (!ids.length) return {}

    try {
        const { data } = await apiClient.get('/places/photos', {
            params: { placeIds: ids.join(',') },
            signal,
            timeout: PLACE_PHOTO_TIMEOUT_MS,
        })
        return data?.data ?? {}
    } catch {
        return {}
    }
}

export async function loadCityWeather(city, date, signal) {
    try {
        const { data } = await apiClient.get('/places/weather', {
            params: { city, date }, signal, timeout: PLACE_SEARCH_TIMEOUT_MS,
        })
        if (!data?.data || !Number.isFinite(data.data.temperatureCelsius)) throw new Error('Invalid weather response')
        return data.data
    } catch (error) {
        if (error.code === 'ERR_CANCELED' || error.name === 'CanceledError') throw error
        throw Object.assign(new Error('날씨를 불러오지 못했어요.'), { status: error.response?.status })
    }
}

function placeRequestError(error, fallback) {
    const message = error.response?.data?.message ?? (error.response || error.isAxiosError ? fallback : error.message)
    return Object.assign(new Error(message), { status: error.response?.status })
}

export async function placeDetail(placeId) {
    try {
        const { data } = await apiClient.request({ url: `/places/${encodeURIComponent(placeId)}`, timeout: PLACE_SEARCH_TIMEOUT_MS })
        if (!data || !Object.hasOwn(data, 'data') || !data.data) throw new Error('장소 응답을 확인할 수 없어요.')
        return data.data
    } catch (error) {
        throw placeRequestError(error, '장소 정보를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.')
    }
}

export async function loadPlaceAssessment(placeId, signal) {
    const { data } = await apiClient.get(`/places/${encodeURIComponent(placeId)}/assessment`, {
        signal, timeout: PLACE_SEARCH_TIMEOUT_MS,
    })
    return data?.data ?? null
}

export async function resolvePlace(place) {
    try {
        const { data } = await apiClient.request({ url: '/places/resolve', method: 'POST', data: {
            source: place.source,
            externalId: place.externalId,
            title: place.title,
            category: place.category ?? null,
            placeType: place.kind ?? null,
            cityCode: place.cityCode,
            address: place.address ?? null,
            lat: place.lat,
            lng: place.lng,
            imageUrl: place.photo?.url ?? place.imageUrl ?? null,
        }, timeout: PLACE_SEARCH_TIMEOUT_MS })
        if (!data || !Object.hasOwn(data, 'data') || !data.data?.placeId) throw new Error('장소 응답을 확인할 수 없어요.')
        return data.data
    } catch (error) {
        throw placeRequestError(error, '장소 상세를 준비하지 못했어요. 잠시 후 다시 시도해 주세요.')
    }
}
