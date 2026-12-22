<script setup>
import { computed, ref, watch } from 'vue'
import { photoAttribution, photoThumbnail } from './placePhoto.js'

const props = defineProps({
    photo: { type: [Object, String], default: null },
    title: { type: String, required: true },
    fallback: { type: String, required: true },
})

const thumbnail = computed(() => photoThumbnail(props.photo))
const attribution = computed(() => photoAttribution(props.photo))
const failed = ref(false)
const imageUrl = computed(() => (!failed.value && thumbnail.value) || props.fallback)

watch(thumbnail, () => {
    failed.value = false
})

function onError() {
    failed.value = true
}
</script>

<template>
    <figure class="place-photo">
        <div class="travel-result-thumb">
            <img :src="imageUrl" :alt="title" class="travel-result-photo" loading="lazy" @error="onError">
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
