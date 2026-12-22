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
const title = ref(props.initialTitle || (cityNames[props.request.cityCode] ?? '내') + ' 안전 일정')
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
    <section class="mt-8 rounded-2xl border border-teal-800/20 bg-white/80 p-5 shadow-sm sm:p-6">
        <p class="text-xs font-bold tracking-[0.16em] text-teal-800">{{ updating ? 'UPDATE MY TRIP' : 'SAVE SNAPSHOT' }}</p>
        <h2 class="mt-2 text-xl font-bold text-slate-900">{{ updating ? '변경한 동선 저장하기' : '이 일정 저장하기' }}</h2>
        <p class="mt-1 text-sm leading-relaxed text-slate-600">
            <template v-if="updating">현재 계획 버전 {{ tripVersion }}을 확인한 뒤 서버가 다시 계산해 제목과 동선을 함께 저장해요.</template>
            <template v-else>저장할 때 서버가 같은 일정으로 한 번 더 계산해요. 이후 날씨가 바뀌어도 저장한 결과는 유지돼요.</template>
        </p>

        <form class="mt-5 flex flex-col gap-3 sm:flex-row sm:items-end" @submit.prevent="submit">
            <label class="flex-1 text-sm font-semibold text-slate-700" for="saved-trip-title">
                일정 이름
                <input
                    id="saved-trip-title"
                    v-model="title"
                    class="mt-2 w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 font-normal text-slate-900 focus:border-teal-700 focus:outline-none"
                    type="text"
                    maxlength="120"
                    required
                    :disabled="saving"
                >
            </label>
            <button
                class="rounded-lg bg-teal-800 px-5 py-2.5 text-sm font-bold text-white hover:bg-teal-900 disabled:cursor-not-allowed disabled:opacity-60"
                type="submit"
                :disabled="saving"
            >
                {{ saving ? '저장 중…' : updating ? '변경 저장' : '안전 일정 저장' }}
            </button>
        </form>

        <p v-if="error" class="mt-3 rounded-lg bg-rose-50 px-3 py-2 text-sm text-rose-800" role="alert">
            {{ error }}
        </p>
    </section>
</template>
