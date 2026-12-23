<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { saveTrip, updateTrip } from '../api/trips.js'

const props = defineProps({
    request: { type: Object, required: true },
    initialTitle: { type: String, default: '' },
    tripId: { type: Number, default: null },
    tripVersion: { type: Number, default: null },
    personalization: { type: Object, default: null },
})

const router = useRouter()
const cityNames = { TOKYO: '도쿄', BUSAN: '부산', FUKUOKA: '후쿠오카', OSAKA: '오사카', BANGKOK: '방콕', PARIS: '파리' }
const title = ref(props.initialTitle || (cityNames[props.request.cityCode] ?? '내') + ' 콜드트립 일정')
const saving = ref(false)
const error = ref('')
const updating = computed(() => props.tripId !== null)

function saveErrorMessage(failure) {
    const status = failure?.response?.status
    if (status === 401 || status === 403) return '로그인 후 일정을 저장할 수 있어요.'
    if (status === 409) return '다른 화면에서 먼저 수정했어요. 최신 계획을 다시 불러와 주세요.'
    return updating.value
        ? '변경한 일정을 저장하지 못했어요. 잠시 후 다시 시도해 주세요.'
        : '일정을 저장하지 못했어요. 잠시 후 다시 시도해 주세요.'
}

async function submit() {
    const cleanTitle = title.value.trim()
    if (!cleanTitle) {
        error.value = '일정 이름을 입력해 주세요.'
        return
    }
    if (saving.value) return

    saving.value = true
    error.value = ''
    try {
        if (updating.value) {
            await updateTrip(props.tripId, cleanTitle, props.request, props.tripVersion, props.personalization)
            await router.push({ path: '/my-trips', query: { tripId: String(props.tripId) } })
        } else {
            await saveTrip(cleanTitle, props.request, props.personalization)
            await router.push('/my-trips')
        }
    } catch (failure) {
        error.value = saveErrorMessage(failure)
    } finally {
        saving.value = false
    }
}
</script>

<template>
    <section class="save-trip-card" aria-labelledby="save-trip-heading">
        <div class="save-trip-intro">
            <h2 id="save-trip-heading">{{ updating ? '변경한 콜드트립 일정 저장하기' : '이 콜드트립 일정 저장하기' }}</h2>
            <p>{{ updating ? '현재 버전을 확인한 뒤 변경한 동선과 계산 결과를 저장해요.' : '현재 동선과 계산 결과를 내 콜드트립 일정에 보관해요.' }}</p>
        </div>

        <form class="save-trip-form" @submit.prevent="submit">
            <label for="saved-trip-title">일정 이름</label>
            <div class="save-trip-input-row">
                <input
                    id="saved-trip-title"
                    v-model="title"
                    type="text"
                    maxlength="120"
                    required
                    autocomplete="off"
                    placeholder="예: 12월 도쿄 여행"
                    :disabled="saving"
                >
                <button type="submit" :disabled="saving || !title.trim()">
                    {{ saving ? '저장 중…' : updating ? '변경한 일정 저장' : '콜드트립 일정 저장' }}
                </button>
            </div>
            <small>저장한 뒤에도 현재 조건과 온도 흐름을 다시 확인할 수 있어요.</small>
        </form>

        <p v-if="error" class="save-trip-error" role="alert">{{ error }}</p>
    </section>
</template>

<style scoped>
.save-trip-card { margin-top: 24px; padding: 24px; border: 1px solid #99F6E4; border-radius: 16px; background: #F0FDFA; }
.save-trip-intro h2 { color: #0F172A; font-size: var(--fs-title); font-weight: var(--fw-bold); }
.save-trip-intro p { margin-top: 4px; color: #475569; font-size: var(--fs-control); line-height: 1.6; }
.save-trip-form { margin-top: 20px; }
.save-trip-form > label { display: block; color: #134E4A; font-size: var(--fs-control); font-weight: var(--fw-bold); }
.save-trip-input-row { display: flex; align-items: stretch; gap: 12px; margin-top: 8px; }
.save-trip-input-row input { min-width: 0; flex: 1; border: 1px solid #99F6E4; border-radius: 10px; background: #FFFFFF; padding: 12px; color: #0F172A; }
.save-trip-input-row input:focus { border-color: #0F766E; }
.save-trip-input-row button { border-radius: 10px; background: #0F766E; padding: 12px 20px; color: #FFFFFF; font-weight: var(--fw-bold); white-space: nowrap; }
.save-trip-input-row button:hover { background: #115E59; }
.save-trip-input-row button:disabled { cursor: default; opacity: .6; }
.save-trip-form small { display: block; margin-top: 8px; color: #475569; line-height: 1.55; }
.save-trip-error { margin-top: 12px; border-radius: 10px; background: #FEF2F2; padding: 10px 12px; color: #B91C1C; font-size: var(--fs-control); }
@media (max-width: 600px) { .save-trip-card { padding: 20px; } .save-trip-input-row { flex-direction: column; } .save-trip-input-row button { width: 100%; } }
</style>