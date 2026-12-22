<script setup>
import { computed, ref, watch } from 'vue'
import { photoThumbnail } from './placePhoto.js'

const props = defineProps({
    photo: { type: [Object, String], default: null },
    pending: Boolean,
    title: { type: String, required: true },
    fallback: { type: String, required: true },
})

const thumbnail = computed(() => photoThumbnail(props.photo))
const failed = ref(false)
const imageUrl = computed(() => {
    if (props.pending) return null
    return (!failed.value && thumbnail.value) || props.fallback
})

const loaded = ref(false)
watch(imageUrl, () => { loaded.value = false })

watch(thumbnail, () => {
    failed.value = false
})

function onError() {
    failed.value = true
}
</script>

<template>
    <div class="travel-result-thumb">
        <img v-if="imageUrl" :key="imageUrl" :src="imageUrl" :alt="title" class="travel-result-photo" :class="{ visible: loaded }" loading="lazy" @load="loaded = true" @error="onError">
    </div>
</template>

<style scoped>
.travel-result-photo { opacity: 0; transition: opacity 180ms ease-out; }
.travel-result-photo.visible { opacity: 1; }
@media (prefers-reduced-motion: reduce) {
    .travel-result-photo { transition: none; }
}
</style>
