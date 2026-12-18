<script setup>
import { divIcon, latLngBounds, layerGroup, map as createMap, marker, tileLayer } from 'leaflet'
import { onMounted, onUnmounted, ref, watch } from 'vue'

const props = defineProps({ places: { type: Array, required: true } })
const container = ref(null)
const worldCenter = [25, 15]
let map
let markers

function updateMarkers() {
    markers.clearLayers()
    const bounds = latLngBounds([])
    props.places.forEach((place, index) => {
        if (!Number.isFinite(place.lat) || !Number.isFinite(place.lng)) return
        const position = [place.lat, place.lng]
        const label = `${index + 1}. ${place.title}`
        const tooltip = document.createElement('span')
        tooltip.textContent = label
        marker(position, {
            title: label,
            alt: label,
            icon: divIcon({ className: 'route-map-pin', html: String(index + 1), iconSize: [26, 26] }),
        }).bindTooltip(tooltip).addTo(markers)
        bounds.extend(position)
    })

    if (bounds.isValid()) {
        map.fitBounds(bounds, { padding: [28, 28], maxZoom: 14 })
    } else {
        map.setView(worldCenter, 2)
    }
}

onMounted(() => {
    map = createMap(container.value, { scrollWheelZoom: false }).setView(worldCenter, 2)
    tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
        className: 'route-map-basemap',
        maxZoom: 19,
    }).addTo(map)
    markers = layerGroup().addTo(map)
    updateMarkers()
})

watch(() => props.places, updateMarkers)
onUnmounted(() => map?.remove())
</script>

<template>
    <div ref="container" role="region" aria-label="선택한 장소 지도"
         class="isolate h-72 overflow-hidden rounded-xl border border-slate-200 bg-slate-100 sm:h-88"></div>
</template>

<style scoped>
:deep(.route-map-basemap) {
    filter: saturate(0.45) contrast(0.9) brightness(1.06);
}

:deep(.leaflet-control-zoom) {
    overflow: hidden;
    border: 1px solid #e2e8f0;
    border-radius: 10px;
    box-shadow: 0 2px 8px #0f172a1a;
}

:deep(.route-map-pin) {
    display: grid;
    place-items: center;
    border: 2px solid white;
    border-radius: 50%;
    background: #1e40af;
    color: white;
    font-weight: 700;
    box-shadow: 0 1px 4px #0005;
}
</style>
