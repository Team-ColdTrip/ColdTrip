<script setup>
import { computed, ref, watch } from 'vue'
import { photoThumbnail } from './placePhoto.js'

const props = defineProps({
    photo: { type: [Object, String], default: null },
    title: { type: String, required: true },
    fallback: { type: String, required: true },
})

const thumbnail = computed(() => photoThumbnail(props.photo))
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
    <div class="travel-result-thumb">
        <img :src="imageUrl" :alt="title" class="travel-result-photo" loading="lazy" @error="onError">
    </div>
</template>
