<script setup>
import { latLng, map as createMap, marker, tileLayer } from 'leaflet'
import { onMounted, onUnmounted, ref, watch } from 'vue'

const props = defineProps({
    lat: { type: Number, required: true },
    lng: { type: Number, required: true },
    title: { type: String, required: true },
    address: { type: String, default: '' },
})

const container = ref(null)
let map
let pin

function draw() {
    if (!map) return
    if (pin) pin.remove()
    const position = latLng(props.lat, props.lng)
    pin = marker(position, { title: props.title, alt: props.title })
        .bindPopup(props.address ? `${props.title} · ${props.address}` : props.title)
        .addTo(map)
    map.setView(position, 15)
}

onMounted(() => {
    map = createMap(container.value, { scrollWheelZoom: false }).setView([props.lat, props.lng], 15)
    tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
        maxZoom: 19,
    }).addTo(map)
    draw()
})

watch(() => [props.lat, props.lng, props.title, props.address], draw, { flush: 'post' })
onUnmounted(() => map?.remove())
</script>

<template>
    <div ref="container" class="place-location-map" role="region" :aria-label="`${title} 위치 지도`"></div>
</template>

<style scoped>
.place-location-map { width: 100%; height: 320px; border: 1px solid #dce3eb; border-radius: 14px; overflow: hidden; background: #e8edf3; }
</style>
