<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AuthLayout from './AuthLayout.vue'
import { readExploreDraft } from '../explore/exploreDraft.js'
import { tabStorage, useAuthStore } from '../stores/auth.js'
import { accountApi } from './api.js'
import { coolers } from '../explore/prototypeOptions.js'
import { DEFAULT_COOLER, readCoolerPreference, saveCoolerPreference } from '../explore/coolerPreference.js'

import googleIcon from '../assets/providers/google.svg'
import naverIcon from '../assets/providers/naver.svg'
import kakaoIcon from '../assets/providers/kakao.svg'

const route = useRoute()
const router = useRouter()
const account = useAuthStore()
const socialReportKey = 'coldtrip.socialReport'
const reportLogin = computed(() => route.query.intent === 'report' && Boolean(readExploreDraft()))
const signup = computed(() => route.name === 'signup')
const name = ref('')
const email = ref('')
const password = ref('')
const confirmation = ref('')
const submitting = ref(false)
const socialPending = ref('')
const errorMessage = ref('')
const showPassword = ref(false)
const enabledProviders = ref(null)
const socialLoadError = ref(false)
const reportNotice = ref(false)
const cooler = ref(DEFAULT_COOLER)

watch(email, value => { cooler.value = readCoolerPreference(value) })

watch(() => route.query.intent, (intent, _, onCleanup) => {
    reportNotice.value = intent === 'report'
    if (!reportNotice.value) return
    const timeout = setTimeout(() => { reportNotice.value = false }, 4000)
    onCleanup(() => clearTimeout(timeout))
}, { immediate: true })

const providers = [
    { id: 'kakao', label: '카카오로 3초 만에 시작하기', icon: kakaoIcon },
    { id: 'naver', label: '네이버로 시작하기', icon: naverIcon },
    { id: 'google', label: 'Google 계정으로 계속하기', icon: googleIcon },
]

const statusMessage = computed(() => {
    if (route.query.status === 'password-changed') return '비밀번호를 변경했어요. 새 비밀번호로 로그인해 주세요.'
    if (route.query.status === 'registered') return '회원가입이 완료됐어요. 가입한 이메일로 로그인해 주세요.'
    if (route.query.status === 'withdrawn') return '회원 탈퇴가 완료됐어요.'
    if (route.query.status === 'signed-out') return '로그아웃했어요.'
    if (route.query.status === 'reauthenticate') return '회원 탈퇴를 계속하려면 다시 로그인해 주세요.'
    if (route.query.status === 'required') return '내 정보를 보려면 로그인해 주세요.'
    return ''
})
const socialMessage = computed(() => {
    if (route.query.social === 'cancelled') return '소셜 로그인이 취소됐어요.'
    if (route.query.social === 'expired') return '로그인 요청이 만료됐어요. 같은 브라우저에서 다시 시도해 주세요.'
    if (route.query.social === 'failed') return '소셜 로그인에 실패했어요. 다시 시도해 주세요.'
    return ''
})

async function loadProviders() {
    try {
        enabledProviders.value = await accountApi.providers()
    } catch {
        socialLoadError.value = true
    }
}

async function finishLogin(result) {
    account.setSession(result)
    if (reportLogin.value) {
        await router.replace({ name: 'explore', query: { resume: 'report' } })
        return
    }
    await router.replace({ name: 'home' })
}

onMounted(async () => {
    const code = new URLSearchParams(route.hash.slice(1)).get('socialCode')
    const resumeSocial = code && tabStorage?.getItem(socialReportKey) === '1'
    tabStorage?.removeItem(socialReportKey)
    if (!code) {
        await loadProviders()
        return
    }

    submitting.value = true
    try {
        await router.replace({ name: 'login', query: resumeSocial ? { intent: 'report' } : {} })
        await finishLogin(await accountApi.exchangeSocial(code))
    } catch (error) {
        errorMessage.value = error.message
        await loadProviders()
    } finally {
        submitting.value = false
    }
})

async function submitEmail() {
    if (submitting.value || socialPending.value) return
    if (signup.value && password.value !== confirmation.value) {
        errorMessage.value = '비밀번호가 일치하지 않아요.'
        return
    }
    if (new TextEncoder().encode(password.value).length > 72) {
        errorMessage.value = '비밀번호는 UTF-8 기준 72바이트 이내로 입력해 주세요.'
        return
    }
    submitting.value = true
    errorMessage.value = ''
    try {
        const credentials = { email: email.value.trim(), password: password.value }
        if (signup.value) {
            await accountApi.signup({ ...credentials, name: name.value.trim() })
            saveCoolerPreference(credentials.email, cooler.value)
            if (!reportLogin.value) {
                await router.replace({ name: 'login', query: { status: 'registered' } })
                return
            }
            // 가입 후 같은 자격 증명으로 로그인한다. 실패하면 재가입 대신 로그인으로 안내한다.
            try {
                await finishLogin(await accountApi.login(credentials))
            } catch {
                await router.replace({ name: 'login', query: { intent: 'report', status: 'registered' } })
            }
            return
        }
        const session = await accountApi.login(credentials)
        saveCoolerPreference(credentials.email, cooler.value)
        await finishLogin(session)
    } catch (error) {
        errorMessage.value = error.message
    } finally {
        submitting.value = false
    }
}

async function startSocial(provider) {
    socialPending.value = provider
    errorMessage.value = ''
    try {
        const { authorizationUrl } = await accountApi.startSocial(provider)
        if (reportLogin.value) tabStorage?.setItem(socialReportKey, '1')
        window.location.assign(authorizationUrl)
    } catch (error) {
        errorMessage.value = error.message
        socialPending.value = ''
    }
}
</script>

<template>
    <AuthLayout>
        <template #title>3초 만에 로그인하고<br>내 여행 약품 안전을 체크하세요</template>
        <template #description>
            로그인하면 나만의 여행 안전 리포트를 만들고, 저장한 일정에 날씨·현지 규정 변동 알림을 받을 수 있어요.
        </template>

        <div role="status">
            <Transition name="report-notice" appear>
                <p v-if="reportNotice" class="report-notice fixed top-20 left-1/2 z-50 m-0 w-max max-w-[calc(100%-2rem)] -translate-x-1/2 rounded-xl border border-teal-200 bg-teal-50 px-4 py-3 text-center text-sm text-teal-900 shadow-md">
                    로그인하거나 가입하면 이 일정을 계정에 저장하고 안전 리포트를 열어요.
                </p>
            </Transition>
        </div>
        <h2 class="social-heading">SNS 간편 로그인</h2>
        <div class="social-buttons">
            <button
                v-for="provider in providers"
                :key="provider.id"
                :class="['social-button', provider.id]"
                :disabled="submitting || !!socialPending || !enabledProviders?.includes(provider.id)"
                type="button"
                @click="startSocial(provider.id)"
            >
                <img :src="provider.icon" width="20" height="20" alt="">
                {{ socialPending === provider.id ? '연결 중…' : provider.label }}
            </button>
        </div>
        <p v-if="socialLoadError" class="help-text" role="status">소셜 로그인 상태를 확인할 수 없어요.</p>
        <p v-else-if="enabledProviders?.length < providers.length" class="help-text">
            사용할 수 있는 소셜 로그인 버튼만 활성화돼요.
        </p>
        <p v-if="socialMessage && !errorMessage" class="notice error-notice" role="alert">{{ socialMessage }}</p>

        <div class="auth-divider"><span>또는 이메일로 계속하기</span></div>

        <nav class="auth-tabs" aria-label="이메일 인증">
            <RouterLink :to="{ name: 'login', query: route.query }" exact-active-class="selected">이메일 로그인</RouterLink>
            <RouterLink :to="{ name: 'signup', query: route.query }" exact-active-class="selected">이메일 회원가입</RouterLink>
        </nav>

        <p v-if="statusMessage" class="notice" role="status">{{ statusMessage }}</p>
        <form class="auth-form" :aria-label="signup ? '이메일 회원가입' : '이메일 로그인'" @submit.prevent="submitEmail">
            <label v-if="signup" class="form-field">
                이름
                <input v-model="name" type="text" autocomplete="name" placeholder="이름을 입력해 주세요" maxlength="50" required>
            </label>
            <label class="form-field">
                이메일
                <input
                    v-model="email"
                    type="email"
                    :autocomplete="signup ? 'email' : 'username'"
                    placeholder="traveler@coldtrip.kr"
                    maxlength="254"
                    required
                >
            </label>
            <div class="form-field">
                <label for="email-password">비밀번호</label>
                <div class="password-field">
                    <input
                        id="email-password"
                        v-model="password"
                        :type="showPassword ? 'text' : 'password'"
                        :autocomplete="signup ? 'new-password' : 'current-password'"
                        :placeholder="signup ? '8자 이상 입력해 주세요' : '비밀번호를 입력해 주세요'"
                        :minlength="signup ? 8 : undefined"
                        maxlength="72"
                        required
                    >
                    <button type="button" :aria-pressed="showPassword" @click="showPassword = !showPassword">
                        비밀번호 표시
                    </button>
                </div>
            </div>
            <label v-if="signup" class="form-field">
                비밀번호 확인
                <input v-model="confirmation" type="password" autocomplete="new-password"
                       placeholder="비밀번호를 한 번 더 입력해 주세요" maxlength="72" required>
            </label>
            <label class="form-field">
                기본 보냉 키트
                <select v-model="cooler">
                    <option v-for="option in coolers" :key="option.id" :value="option.id">{{ option.name }}</option>
                </select>
            </label>
            <p class="help-text">로그인 후 여행 안전 체크에서 이 보냉 키트를 기본값으로 사용해요.</p>
            <p v-if="errorMessage" class="notice error-notice" role="alert">{{ errorMessage }}</p>
            <button type="submit" class="primary-button" :disabled="submitting || !!socialPending">
                {{ submitting ? '처리 중…' : signup ? '가입하고 여행 체크하기' : '로그인하고 여행 체크하기' }}
                <span aria-hidden="true">→</span>
            </button>
        </form>
    </AuthLayout>
</template>

<style scoped>
.report-notice-enter-active,
.report-notice-leave-active {
    transition: opacity 240ms ease, transform 240ms ease;
}

.report-notice-enter-from,
.report-notice-leave-to {
    opacity: 0;
    transform: translateY(-6px);
}

@media (prefers-reduced-motion: reduce) {
    .report-notice-enter-active,
    .report-notice-leave-active {
        transition: none;
    }
}
</style>
