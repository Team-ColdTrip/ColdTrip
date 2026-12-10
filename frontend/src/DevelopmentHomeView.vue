<script setup>
import { ref } from 'vue'

const checking = ref(false)
const message = ref('')

async function checkBackend() {
    checking.value = true
    message.value = ''

    try {
        const response = await fetch('/actuator/health/liveness')
        const health = response.ok ? await response.json() : null
        message.value = health?.status === 'UP'
            ? '백엔드 연결을 확인했어요.'
            : '백엔드 상태를 확인할 수 없어요.'
    } catch {
        message.value = '백엔드에 연결할 수 없어요.'
    } finally {
        checking.value = false
    }
}
</script>

<template>
    <main>
        <h1>ColdTrip</h1>
        <button type="button" :disabled="checking" @click="checkBackend">
            {{ checking ? '연결 확인 중…' : '백엔드 연결 확인' }}
        </button>
        <p v-if="message" role="status">{{ message }}</p>
    </main>
</template>
