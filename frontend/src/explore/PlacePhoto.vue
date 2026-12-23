<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { photoAttribution, photoThumbnail } from './placePhoto.js'

const props = defineProps({
    photo: { type: [Object, String], default: null },
    pending: Boolean,
    title: { type: String, required: true },
    fallback: { type: String, required: true },
})

const img = ref(null)
const thumbnail = computed(() => photoThumbnail(props.photo))
const failed = ref(false)
const imageUrl = computed(() => {
    if (props.pending) return null
    return (!failed.value && thumbnail.value) || props.fallback
})

const loaded = ref(false)
const attribution = computed(() => loaded.value && !failed.value && thumbnail.value && imageUrl.value === thumbnail.value ? photoAttribution(props.photo) : null)

function syncComplete() {
    if (img.value?.complete && img.value.naturalWidth > 0) loaded.value = true
}

watch(imageUrl, async () => {
    loaded.value = false
    await nextTick()
    syncComplete()
})

watch(thumbnail, () => {
    failed.value = false
})

onMounted(syncComplete)

function onError() {
    failed.value = true
}
</script>

<template>
    <figure class="place-photo">
        <div class="travel-result-thumb">
            <img v-if="imageUrl" ref="img" :key="imageUrl" :src="imageUrl" :alt="title" class="travel-result-photo" :class="{ visible: loaded }" @load="loaded = true" @error="onError">
        </div>
        <figcaption v-if="attribution" class="place-photo-credit">
            <span v-if="attribution.source">출처:
                <a v-if="attribution.sourceUrl" :href="attribution.sourceUrl" target="_blank" rel="noopener noreferrer">{{ attribution.source }}</a>
                <template v-else>{{ attribution.source }}</template>
            </span>
            <span v-if="attribution.author">{{ attribution.author }}</span>
            <span v-if="attribution.license">
                <a v-if="attribution.licenseUrl" :href="attribution.licenseUrl" target="_blank" rel="noopener noreferrer">{{ attribution.license }}</a>
                <template v-else>{{ attribution.license }}</template>
            </span>
        </figcaption>
    </figure>
</template>

<style scoped>
.travel-result-photo { opacity: 0; transition: opacity 180ms ease-out; }
.travel-result-photo.visible { opacity: 1; }
@media (prefers-reduced-motion: reduce) {
    .travel-result-photo { transition: none; }
}
</style>
