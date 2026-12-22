<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import AuthLayout from './AuthLayout.vue'
import { useAuthStore } from '../stores/auth.js'
import { accountApi } from './api.js'
import { coolers } from '../explore/prototypeOptions.js'
import { DEFAULT_COOLER, readCoolerPreference, saveCoolerPreference } from '../explore/coolerPreference.js'

const router = useRouter()
const account = useAuthStore()
const name = ref('')
const loading = ref(true)
const loaded = ref(false)
const pending = ref(false)
const withdrawing = ref(false)
const notice = ref('')
const errorMessage = ref('')
const withdrawError = ref('')
const currentPassword = ref('')
const newPassword = ref('')
const confirmation = ref('')
const passwordError = ref('')
const cooler = ref(DEFAULT_COOLER)
const coolerNotice = ref('')

async function goToLogin(status = 'required') {
    account.clearSession()
    await router.replace({ name: 'login', query: { status } })
}

async function loadProfile() {
    loading.value = true
    errorMessage.value = ''
    try {
        const { token, isCurrent } = account.currentSession()
        if (!token) return await goToLogin()
        const profile = await account.refresh()
        if (!isCurrent()) return
        if (!profile) return await goToLogin()
        name.value = profile.name
        cooler.value = readCoolerPreference(profile.email)
        loaded.value = true
    } catch (error) {
        errorMessage.value = error.message
    } finally {
        loading.value = false
    }
}

onMounted(loadProfile)
watch(() => account.expired, (expired) => {
    if (expired) goToLogin()
})

async function saveProfile() {
    pending.value = true
    notice.value = ''
    errorMessage.value = ''
    const { token, isCurrent } = account.currentSession()
    try {
        if (!token) return await goToLogin()
        const profile = await accountApi.update(token, { name: name.value.trim() })
        if (!isCurrent()) return
        account.profile = profile
        name.value = profile.name
        notice.value = '회원정보를 저장했어요.'
    } catch (error) {
        if (!isCurrent()) return
        if (error.status === 401) await goToLogin()
        else errorMessage.value = error.message
    } finally {
        pending.value = false
    }
}

async function changePassword() {
    if (pending.value || withdrawing.value) return
    if (newPassword.value !== confirmation.value) {
        passwordError.value = '새 비밀번호가 일치하지 않아요.'
        return
    }
    const { token, isCurrent } = account.currentSession()
    if (!token) return goToLogin()
    pending.value = true
    passwordError.value = ''
    try {
        await accountApi.changePassword(token, {
            currentPassword: currentPassword.value,
            newPassword: newPassword.value,
        })
        if (isCurrent()) await goToLogin('password-changed')
    } catch (error) {
        if (!isCurrent()) return
        if (error.status === 401) await goToLogin()
        else passwordError.value = error.message
    } finally {
        currentPassword.value = ''
        pending.value = false
    }
}

function saveCooler() {
    coolerNotice.value = saveCoolerPreference(account.profile?.email, cooler.value)
        ? '기본 보냉 키트를 저장했어요.'
        : '기본 보냉 키트를 저장하지 못했어요.'
}

function cancelWithdrawal() {
    withdrawing.value = false
    withdrawError.value = ''
}

async function withdraw() {
    pending.value = true
    withdrawError.value = ''
    const { token, isCurrent } = account.currentSession()
    try {
        if (!token) return await goToLogin('reauthenticate')
        await accountApi.withdraw(token)
        if (isCurrent()) await goToLogin('withdrawn')
    } catch (error) {
        if (!isCurrent()) return
        if (error.status === 401) await goToLogin('reauthenticate')
        else withdrawError.value = error.message
    } finally {
        pending.value = false
    }
}
</script>

<template>
    <AuthLayout>
        <template #title>내 정보</template>
        <template #description>ColdTrip에서 사용하는 회원정보를 관리할 수 있어요.</template>

        <p v-if="loading" role="status">회원정보를 불러오는 중…</p>
        <template v-else-if="!loaded || !account.profile">
            <p v-if="errorMessage" class="notice error-notice" role="alert">{{ errorMessage }}</p>
            <button type="button" class="outline-button" @click="loadProfile">다시 시도</button>
        </template>
        <template v-else>
            <h2 class="account-heading">회원정보 수정</h2>
            <p v-if="account.profile.email" class="help-text">이메일 · {{ account.profile.email }}</p>
            <form class="auth-form" @submit.prevent="saveProfile">
                <label class="form-field">
                    이름
                    <input v-model="name" type="text" autocomplete="name" maxlength="50" required>
                </label>
                <p v-if="notice" class="notice" role="status">{{ notice }}</p>
                <p v-if="errorMessage" class="notice error-notice" role="alert">{{ errorMessage }}</p>
                <button type="submit" class="primary-button" :disabled="pending || withdrawing">변경사항 저장</button>
            </form>

            <section aria-labelledby="cooler-heading">
                <h2 id="cooler-heading" class="account-heading">기본 보냉 키트</h2>
                <p class="help-text">여행 안전 체크에서 이 보냉 키트를 기본값으로 사용해요.</p>
                <form class="auth-form" @submit.prevent="saveCooler">
                    <label class="form-field">
                        기본 보냉 키트
                        <select v-model="cooler">
                            <option v-for="option in coolers" :key="option.id" :value="option.id">{{ option.name }}</option>
                        </select>
                    </label>
                    <p v-if="coolerNotice" class="notice" role="status">{{ coolerNotice }}</p>
                    <button type="submit" class="outline-button">기본 보냉 키트 저장</button>
                </form>
            </section>

            <section v-if="account.profile.email" aria-labelledby="password-heading">
                <h2 id="password-heading" class="account-heading">비밀번호 변경</h2>
                <p class="help-text">변경하면 모든 기기에서 다시 로그인해야 해요.</p>
                <form class="auth-form" @submit.prevent="changePassword">
                    <label class="form-field">
                        현재 비밀번호
                        <input v-model="currentPassword" type="password" autocomplete="current-password" required>
                    </label>
                    <label class="form-field">
                        새 비밀번호
                        <input v-model="newPassword" type="password" autocomplete="new-password"
                               minlength="8" maxlength="72" placeholder="8자 이상, UTF-8 기준 72바이트 이하" required>
                    </label>
                    <label class="form-field">
                        새 비밀번호 확인
                        <input v-model="confirmation" type="password" autocomplete="new-password" maxlength="72" required>
                    </label>
                    <p v-if="passwordError" class="notice error-notice" role="alert">{{ passwordError }}</p>
                    <button type="submit" class="outline-button" :disabled="pending || withdrawing">비밀번호 변경</button>
                </form>
            </section>

            <section class="withdrawal" aria-labelledby="withdraw-heading">
                <h2 id="withdraw-heading">회원 탈퇴</h2>
                <p class="help-text">탈퇴하면 계정과 회원정보, 연결된 여행 일정과 게시글 등이 삭제돼요. 삭제된 데이터는 복구할 수 없어요.</p>
                <button
                    v-if="!withdrawing"
                    type="button"
                    class="outline-button danger-outline"
                    :disabled="pending"
                    @click="withdrawing = true"
                >
                    회원 탈퇴
                </button>
                <form v-else class="auth-form" aria-label="회원 탈퇴 확인" @submit.prevent="withdraw">
                    <p v-if="withdrawError" class="notice error-notice" role="alert">{{ withdrawError }}</p>
                    <div class="withdraw-actions">
                        <button type="button" class="outline-button" :disabled="pending" @click="cancelWithdrawal">
                            취소
                        </button>
                        <button type="submit" class="danger-button" :disabled="pending">탈퇴 확인</button>
                    </div>
                </form>
            </section>
        </template>
    </AuthLayout>
</template>
