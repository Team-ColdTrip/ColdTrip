<script setup>
defineProps({ name: { type: String, default: 'pin' } })
const paths = {
    search: 'm21 21-5-5 M19 11a8 8 0 1 1-16 0 8 8 0 0 1 16 0',
    pin: 'M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0Z M15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0',
    spark: 'm12 3 2.5 6.5L21 12l-6.5 2.5L12 21l-2.5-6.5L3 12l6.5-2.5Z M20 2v4 M18 4h4',
    warning: 'm12 3 10 18H2Z M12 9v5 M12 17v1',
    clinic: 'M6 3v6a5 5 0 0 0 10 0V3 M4 3h4 M14 3h4 M11 14v2a5 5 0 0 0 10 0v-3 M23 11a2 2 0 1 1-4 0 2 2 0 0 1 4 0',
    hotel: 'M5 3v18 M19 3v18 M2 7h20 M2 17h20 M9 3v18 M15 3v18',
    airport: 'm12 2 8 4v6c0 5-8 10-8 10S4 17 4 12V6Z m-4 10 3 3 5-6',
    outdoor: 'M12 8a4 4 0 1 1 0 8 4 4 0 0 1 0-8 M12 1v3 M12 20v3 M1 12h3 M20 12h3 M4 4l2 2 M18 18l2 2 M4 20l2-2 M18 6l2-2',
    arrow: 'M5 12h14 m-5-5 5 5-5 5',
    chat: 'M21 11a9 9 0 0 1-9 9H3l2-5a9 9 0 1 1 16-4Z',
}
</script>
<template><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path :d="paths[name] || paths.pin" /></svg></template>
