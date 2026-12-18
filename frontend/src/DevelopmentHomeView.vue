<script setup>
import { ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from './stores/auth.js'

const account = useAuthStore()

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
    <main class="development-home">
        <h1>ColdTrip</h1>
        <RouterLink :to="account.profile ? '/account' : '/login'" class="outline-button">
            {{ account.profile ? '내 정보' : '로그인하고 시작하기' }}
        </RouterLink>
        <button class="outline-button" type="button" :disabled="checking" @click="checkBackend">
            {{ checking ? '연결 확인 중…' : '백엔드 연결 확인' }}
        </button>
        <p v-if="message" role="status">{{ message }}</p>
    </main>
</template>
