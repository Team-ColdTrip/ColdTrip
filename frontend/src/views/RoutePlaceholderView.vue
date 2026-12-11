<script setup>
defineProps({
    title: {
        type: String,
        required: true,
    },
})
</script>

<template>
    <main>
        <h1>{{ title }}</h1>
        <p>화면을 준비 중이에요.</p>
    </main>
</template>
