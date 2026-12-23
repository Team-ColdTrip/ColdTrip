<script setup>
import { divIcon, latLngBounds, layerGroup, map as createMap, marker, polyline, tileLayer } from 'leaflet'
import { onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import PlacePhoto from './PlacePhoto.vue'
import { defaultPhotoFor, kindOf, placeKey, placeKinds } from './prototypeOptions.js'
import { displayPlaceAddress, displayPlaceTitle } from './routeCandidates.js'

const props = defineProps({
    places: { type: Array, required: true },
    suggestions: { type: Array, default: () => [] },
    activePlace: { type: Object, default: null },
    defaultCenter: { type: Object, default: null },
})
const emit = defineEmits(['select'])
const container = ref(null)
const popups = shallowRef([])
let map
let layers
let markers = new Map()
let resizeObserver
let resizeTimer

function hasPosition(place) {
    return Number.isFinite(place.lat) && Number.isFinite(place.lng)
}

function drawMarker(place, number, bounds, nextPopups) {
    const color = placeKinds[kindOf(place)].color
    const position = [place.lat, place.lng]
    const label = document.createElement('span')
    label.className = 'route-map-pin'
    label.style.setProperty('--pin-color', color)
    const count = document.createElement('span')
    count.className = 'route-map-pin-order'
    count.textContent = number ?? '·'
    const cleanTitle = displayPlaceTitle(place.title)
    const name = document.createElement('span')
    name.textContent = cleanTitle
    label.append(count, name)

    const popup = document.createElement('div')
    nextPopups.push({ target: popup, place, title: cleanTitle, key: Symbol() })
    const pin = marker(position, {
        title: (number ? number + '. ' : '') + cleanTitle,
        alt: cleanTitle,
        icon: divIcon({ className: 'route-map-label', html: label, iconSize: [0, 0], iconAnchor: [0, 0] }),
        zIndexOffset: number ? 400 : 0,
    }).bindPopup(popup, {
        maxWidth: 240,
        minWidth: 200,
        autoPan: true,
        autoPanPadding: [16, 16],
        keepInView: true,
    })
    pin.on('click', () => emit('select', place))
    pin.addTo(layers)
    markers.set(placeKey(place), pin)
    bounds.extend(position)
}

function updateMap() {
    layers.clearLayers()
    markers = new Map()
    const bounds = latLngBounds([])
    const nextPopups = []
    const routePlaces = props.places.filter(hasPosition)
    const routeKeys = new Set(routePlaces.map(placeKey))
    if (routePlaces.length > 1) {
        polyline(routePlaces.map(({ lat, lng }) => [lat, lng]), {
            color: '#264c78', dashArray: '7 6', weight: 3,
        }).addTo(layers)
    }
    const suggestions = props.suggestions.filter((place) => hasPosition(place) && !routeKeys.has(placeKey(place)))
    const uniqueSuggestions = new Map(suggestions.map((place) => [placeKey(place), place]))
    uniqueSuggestions.forEach((place) => drawMarker(place, null, bounds, nextPopups))
    props.places.forEach((place, index) => {
        if (hasPosition(place)) drawMarker(place, index + 1, bounds, nextPopups)
    })
    popups.value = nextPopups

    const routeBounds = latLngBounds(routePlaces.map(({ lat, lng }) => [lat, lng]))
    const frame = routeBounds.isValid() ? routeBounds : bounds
    const narrow = (container.value?.clientWidth ?? 600) < 420
    const pad = narrow ? [32, 32] : [56, 48]
    if (frame.isValid()) {
        map.fitBounds(frame, { padding: pad, maxZoom: 14, animate: false })
    } else if (props.defaultCenter && Number.isFinite(props.defaultCenter.lat) && Number.isFinite(props.defaultCenter.lng)) {
        map.setView([props.defaultCenter.lat, props.defaultCenter.lng], 12, { animate: false })
    } else {
        map.setView([25, 15], 2, { animate: false })
    }
}

function focusPlace(place) {
    if (!map || !place || !hasPosition(place)) return
    map.panTo([place.lat, place.lng], { animate: false })
    markers.get(placeKey(place))?.openPopup()
}

onMounted(() => {
    map = createMap(container.value, { scrollWheelZoom: false }).setView([25, 15], 2)
    tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
        className: 'route-map-basemap',
        maxZoom: 19,
    }).addTo(map)
    layers = layerGroup().addTo(map)
    updateMap()
    if (typeof ResizeObserver !== 'undefined' && container.value) {
        resizeObserver = new ResizeObserver(() => {
            clearTimeout(resizeTimer)
            resizeTimer = setTimeout(() => {
                if (!map || !container.value) return
                map.invalidateSize({ animate: false })
                const routePlaces = props.places.filter(hasPosition)
                const frame = latLngBounds(routePlaces.map(({ lat, lng }) => [lat, lng]))
                const narrow = container.value.clientWidth < 420
                if (frame.isValid()) {
                    map.fitBounds(frame, { padding: narrow ? [32, 32] : [56, 48], maxZoom: 14, animate: false })
                }
            }, 120)
        })
        resizeObserver.observe(container.value)
    }
})

watch(() => [props.places, props.suggestions], updateMap, { flush: 'post' })
watch(() => props.activePlace, focusPlace, { flush: 'post' })
onUnmounted(() => {
    clearTimeout(resizeTimer)
    resizeObserver?.disconnect()
    resizeObserver = undefined
    const instance = map
    map = undefined
    instance?.stop()
    instance?.remove()
})
</script>

<template>
    <div class="route-map-frame">
        <div ref="container" role="region" aria-label="선택한 장소 지도" class="route-map-canvas"></div>
        <div class="route-map-legend" aria-label="지도 범례">
            <span v-for="{ label, color } in placeKinds" :key="label">
                <i :style="{ backgroundColor: color }" aria-hidden="true"></i>{{ label }}
            </span>
        </div>
    </div>
    <Teleport v-for="popup in popups" :key="popup.key" :to="popup.target">
        <div class="route-map-popup">
            <PlacePhoto :photo="popup.place.photo" :title="popup.title"
                        :pending="popup.place.photoPending"
                        :fallback="defaultPhotoFor(popup.place)"/>
            <strong class="route-map-popup-title">{{ popup.title }}</strong>
            <span v-if="popup.place.address" class="route-map-popup-address">{{ displayPlaceAddress(popup.place.address) }}</span>
        </div>
    </Teleport>
</template>

<style scoped>
.route-map-frame { position: relative; height: 100%; min-height: 0; isolation: isolate; overflow: hidden; border: 1px solid #E2E8F0; border-radius: 14px; background: #F1F5F9; }
.route-map-canvas { height: 100%; min-height: 300px; }
.route-map-legend { position: absolute; z-index: 500; inset: auto auto 12px 12px; display: flex; flex-wrap: wrap; gap: 4px 10px; max-width: calc(100% - 24px); padding: 6px 10px; border-radius: 8px; border: 1px solid #e0e6ed; background: #fff; color: #34445a; font-size: var(--fs-caption); pointer-events: none; }
.route-map-legend span { display: flex; align-items: center; gap: 4px; white-space: nowrap; }
.route-map-legend i { width: 9px; height: 9px; border-radius: 50%; }
:deep(.route-map-basemap) { filter: saturate(.55) contrast(.92); }
:deep(.route-map-label) { background: transparent; border: 0; }
:deep(.route-map-pin) { display: flex; position: absolute; left: 0; top: 0; align-items: center; gap: 5px; transform: translate(-40%, -50%); width: max-content; max-width: 215px; padding: 2px 8px 2px 3px; border: 2px solid var(--pin-color); border-radius: 50px; background: white; color: #16243a; font-family: var(--font-sans); font-size: var(--fs-caption); font-weight: var(--fw-bold); line-height: 1.25; box-shadow: 0 2px 8px #152b5138; white-space: nowrap; }
:deep(.route-map-pin > span:last-child) { overflow: hidden; text-overflow: ellipsis; }
:deep(.route-map-pin-order) { display: grid; place-items: center; flex: none; width: 18px; height: 18px; color: white; background: var(--pin-color); border-radius: 50%; }
.route-map-frame :deep(.leaflet-popup-content-wrapper) { max-width: min(240px, calc(100vw - 32px)); }
.route-map-frame :deep(.leaflet-popup-content) { box-sizing: border-box; width: min(208px, calc(100vw - 80px)) !important; max-width: 100%; margin: 12px; }
.route-map-popup { display: grid; gap: 4px; width: 100%; max-width: 100%; }
.route-map-popup :deep(.place-photo) { flex: none; width: 100%; max-width: 100%; }
.route-map-popup :deep(.travel-result-thumb) { flex: none; width: 100%; max-width: 100%; height: auto; aspect-ratio: 16 / 10; overflow: hidden; border-radius: 8px; }
.route-map-popup :deep(.travel-result-photo) { max-width: 100%; }
.route-map-popup-title { font-size: var(--fs-small); line-height: 1.3; overflow-wrap: anywhere; }
.route-map-popup-address { color: #526175; font-size: var(--fs-caption); line-height: 1.3; overflow-wrap: anywhere; }
</style>
