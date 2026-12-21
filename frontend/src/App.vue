<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { useAuthStore } from './stores/auth.js'
import { accountApi } from './auth/api.js'
import mark from './assets/coldtrip-mark.png'

const account = useAuthStore()
const router = useRouter()
const loggingOut = ref(false)
const logoutError = ref('')

onMounted(() => {
    if (router.currentRoute.value.name !== 'account') {
        account.refresh().catch(() => {})
    }
})

async function logout() {
    loggingOut.value = true
    logoutError.value = ''
    const { token, isCurrent } = account.currentSession()
    try {
        if (token) await accountApi.logout(token)
    } catch (error) {
        if (error.status !== 401 && isCurrent()) {
            logoutError.value = error.message
            return
        }
    } finally {
        loggingOut.value = false
    }
    if (!isCurrent() && account.currentSession().token) return
    account.clearSession()
    await router.replace({ name: 'login', query: { status: 'signed-out' } })
}
</script>

<template>
    <header class="site-header">
        <div class="site-header-inner">
            <RouterLink to="/" class="brand">
                <img :src="mark" alt="" width="36" height="36">
                ColdTrip
            </RouterLink>
            <nav class="site-nav" aria-label="주요 메뉴">
                <RouterLink to="/">홈</RouterLink>
                <RouterLink to="/explore">여행 안전 체크</RouterLink>
                <RouterLink to="/simulator">안전 리포트</RouterLink>
                <RouterLink to="/my-trips">내 일정</RouterLink>
                <RouterLink to="/reviews">현장 후기</RouterLink>
            </nav>
            <nav class="account-nav" aria-label="계정">
                <template v-if="account.profile">
                    <RouterLink to="/account" class="profile-link">
                        <span class="account-name">{{ account.profile.name }} 님</span>
                        <span class="profile-label">내 정보</span>
                    </RouterLink>
                    <button type="button" class="outline-button" :disabled="loggingOut" @click="logout">
                        {{ loggingOut ? '로그아웃 중…' : '로그아웃' }}
                    </button>
                </template>
                <RouterLink v-else to="/login" class="outline-button">로그인</RouterLink>
            </nav>
        </div>
        <p v-if="logoutError" class="header-error" role="alert">{{ logoutError }}</p>
    </header>
    <RouterView :key="$route.name ?? $route.path"/>
</template>
