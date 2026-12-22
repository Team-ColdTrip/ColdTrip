<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from './stores/auth.js'
import { accountApi } from './auth/api.js'
import headerLogo from './assets/coldtrip-header.png'

const account = useAuthStore()
const router = useRouter()
const route = useRoute()
const loggingOut = ref(false)
const logoutError = ref('')
const mobileMenuOpen = ref(false)
const signedIn = computed(() => Boolean(account.accessToken || account.profile))

function closeMobileMenu() {
    mobileMenuOpen.value = false
}

function onKeydown(event) {
    if (event.key === 'Escape') closeMobileMenu()
}

watch(() => route.fullPath, closeMobileMenu)

onMounted(() => {
    window.addEventListener('keydown', onKeydown)
    if (router.currentRoute.value.name !== 'account') {
        account.refresh().catch(() => {})
    }
})

onBeforeUnmount(() => {
    window.removeEventListener('keydown', onKeydown)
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
            <RouterLink to="/" class="brand" aria-label="ColdTrip 홈">
                <img :src="headerLogo" alt="ColdTrip" width="720" height="152">
            </RouterLink>
            <button type="button" class="menu-toggle" :aria-expanded="mobileMenuOpen" aria-controls="primary-navigation"
                    :aria-label="mobileMenuOpen ? '메뉴 닫기' : '메뉴 열기'" @click="mobileMenuOpen = !mobileMenuOpen">
                <svg v-if="!mobileMenuOpen" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
                    <path d="M4 7h16M4 12h16M4 17h16" />
                </svg>
                <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
                    <path d="m6 6 12 12M18 6 6 18" />
                </svg>
            </button>
            <nav id="primary-navigation" class="site-nav" :class="{ 'is-open': mobileMenuOpen }" aria-label="주요 메뉴">
                <RouterLink to="/">홈</RouterLink>
                <RouterLink to="/explore">여행 안전 체크</RouterLink>
                <template v-if="signedIn">
                    <RouterLink to="/simulator">안전 리포트</RouterLink>
                    <RouterLink to="/my-trips">내 일정</RouterLink>
                </template>
                <RouterLink to="/reviews">현장 후기</RouterLink>
                <RouterLink to="/hotplaces">핫플레이스</RouterLink>
                <RouterLink to="/notices">공지사항</RouterLink>
                <div class="mobile-account">
                    <template v-if="signedIn">
                        <RouterLink to="/account" class="profile-link">내 정보</RouterLink>
                        <button type="button" class="outline-button" :disabled="loggingOut" @click="logout">
                            {{ loggingOut ? '로그아웃 중…' : '로그아웃' }}
                        </button>
                    </template>
                    <RouterLink v-else to="/login" class="outline-button">로그인</RouterLink>
                </div>
            </nav>
            <nav class="account-nav" aria-label="계정">
                <template v-if="signedIn">
                    <RouterLink to="/account" class="profile-link">
                        <span class="account-name">{{ account.profile ? account.profile.name + ' 님' : '내 정보' }}</span>
                        <span v-if="account.profile" class="profile-label">내 정보</span>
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
    <div class="app-content">
        <RouterView :key="$route.name ?? $route.path"/>
    </div>
    <footer class="site-footer">
        <div class="site-footer-inner">ColdTrip · 실제 출발 전 항공사 수하물 규정과 담당 약사·의료진 안내를 함께 확인하세요.</div>
    </footer>
</template>

