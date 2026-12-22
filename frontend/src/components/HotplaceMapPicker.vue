<script setup>
import { latLng, map as createMap, marker, tileLayer } from 'leaflet'
import { onMounted, onUnmounted, ref, watch } from 'vue'

const props = defineProps({
    lat: { type: Number, default: 35.1796 },
    lng: { type: Number, default: 129.0756 },
})
const emit = defineEmits(['update:lat', 'update:lng'])
const container = ref(null)
let map
let pin

function placePin(lat, lng) {
    if (!map || !Number.isFinite(lat) || !Number.isFinite(lng)) return
    if (pin) pin.remove()
    pin = marker(latLng(lat, lng)).addTo(map)
}

onMounted(() => {
    map = createMap(container.value, { scrollWheelZoom: false }).setView([props.lat, props.lng], 12)
    tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
        maxZoom: 19,
    }).addTo(map)
    map.on('click', event => {
        emit('update:lat', Number(event.latlng.lat.toFixed(6)))
        emit('update:lng', Number(event.latlng.lng.toFixed(6)))
    })
    placePin(props.lat, props.lng)
})

watch(() => [props.lat, props.lng], ([lat, lng]) => placePin(lat, lng), { flush: 'post' })
onUnmounted(() => map?.remove())
</script>

<template>
    <div ref="container" class="hotplace-map-picker" role="region" aria-label="핫플레이스 위치 선택 지도"></div>
</template>

<style scoped>
.hotplace-map-picker { width: 100%; height: 300px; border: 1px solid #dce3eb; border-radius: 12px; overflow: hidden; background: #e8edf3; }
</style>
