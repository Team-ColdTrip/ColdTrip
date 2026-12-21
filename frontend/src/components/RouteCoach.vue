<script setup>
import { computed } from 'vue'
import { useRouteCoach } from '../simulator/useRouteCoach.js'

const props = defineProps({
    city: { type: String, required: true },
    planId: { type: Number, required: true },
    planVersion: { type: Number, required: true },
    replaceStopIndex: { type: Number, required: true },
    initialQuestion: { type: String, required: true },
    planRequest: { type: Object, default: null },
    savedPlan: { type: Boolean, default: false },
    planTitle: { type: String, default: '' },
    applyAlternative: { type: Function, required: true },
})
const { question, briefing, busy, error, ask, apply, cancel } = useRouteCoach({
    city: computed(() => props.city),
    planId: computed(() => props.planId),
    planVersion: computed(() => props.planVersion),
    replaceStopIndex: computed(() => props.replaceStopIndex),
    initialQuestion: props.initialQuestion,
    onApply: result => props.applyAlternative(result, {
        replaceStopIndex: props.replaceStopIndex,
        originalRequest: props.planRequest,
    }),
})

const recommended = computed(() => briefing.value?.candidates?.[0] ?? null)
const cityLabels = { BUSAN: '부산', TOKYO: '도쿄', FUKUOKA: '후쿠오카' }
const cityLabel = computed(() => cityLabels[props.city] ?? props.city)
const planBadge = computed(() => {
    if (briefing.value?.inputType === 'PLAN' || props.savedPlan) {
        return '내 저장 계획' + (props.planTitle ? ' · ' + props.planTitle : '') + ' · v' + props.planVersion
    }
    return '개발용 예시 · 체류 70분 기준'
})
const verdictLabels = { SAFE: '양호', CAUTION: '주의', DANGER: '위험' }
function verdict(value) { return verdictLabels[value] ?? value ?? '확인 필요' }
function temperature(report) {
    return Number.isFinite(report?.minTempC) && Number.isFinite(report?.maxTempC)
        ? report.minTempC.toFixed(1) + ' ~ ' + report.maxTempC.toFixed(1) + '°C'
        : '—'
}
function airportMargin(report) {
    return Number.isFinite(report?.airportMarginMin) ? report.airportMarginMin + '분' : '—'
}
</script>

<template>
    <section class="mt-10 border-t border-teal-800/20 pt-7" aria-labelledby="route-coach-title">
        <div class="flex flex-wrap items-start justify-between gap-3">
            <div>
                <h2 id="route-coach-title" class="text-2xl font-bold">AI 실내 대안 코치</h2>
                <p class="mt-1 text-sm text-slate-600">현재 {{ cityLabel }} 계획의 야외 경유지를 같은 도시 실내 장소로 바꿔 비교해요.</p>
            </div>
            <span class="rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-900">{{ planBadge }}</span>
        </div>

        <p v-if="!savedPlan && briefing?.inputType !== 'PLAN'" class="mt-4 rounded-lg bg-amber-50 px-3 py-2 text-sm leading-relaxed text-amber-950">
            개발용 예시는 체류 70분 기준이에요. 위에서 체류 시간을 바꿔도 코치 질문에는 반영되지 않으며,
            <RouterLink class="font-bold underline" to="/my-trips">저장한 일정을 불러와</RouterLink> 내 계획으로 물어봐 주세요.
        </p>

        <form class="mt-5 flex flex-col gap-3 sm:flex-row" @submit.prevent="ask">
            <label class="flex-1 text-sm font-semibold text-slate-700" for="route-coach-question">
                바꾸고 싶은 내용
                <input id="route-coach-question" v-model="question" class="mt-2 w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 font-normal" maxlength="300" :disabled="busy">
            </label>
            <button class="self-end rounded-lg bg-teal-800 px-5 py-2.5 text-sm font-bold text-white disabled:opacity-60" type="submit" :disabled="busy || question.trim().length < 2">
                {{ busy ? '대안 찾는 중…' : '실내 대안 찾기' }}
            </button>
        </form>

        <p v-if="busy" class="mt-4 text-sm text-teal-800" role="status">후보 장소를 찾고 Java로 다시 계산하고 있어요.</p>
        <p v-if="error" class="mt-4 rounded-lg bg-rose-50 px-3 py-2 text-sm text-rose-800" role="alert">{{ error }}</p>

        <article v-if="briefing" class="mt-5 border-y border-slate-200 py-5" aria-live="polite">
            <div class="flex flex-wrap items-center gap-2">
                <strong class="text-lg">{{ recommended ? recommended.title : '추천할 실내 장소가 없어요' }}</strong>
                <span v-if="briefing.status === 'FALLBACK'" class="rounded-full bg-amber-100 px-2.5 py-1 text-xs font-bold text-amber-900">AI 설명 대체</span>
                <span v-else-if="briefing.status === 'NO_CANDIDATES'" class="rounded-full bg-slate-200 px-2.5 py-1 text-xs font-bold text-slate-800">후보 없음</span>
                <span v-else class="rounded-full bg-emerald-100 px-2.5 py-1 text-xs font-bold text-emerald-800">검증 완료</span>
            </div>
            <p class="mt-2 leading-relaxed text-slate-700">{{ briefing.reason }}</p>
            <p v-if="briefing.status !== 'NO_CANDIDATES'" class="mt-3 rounded-lg bg-slate-50 px-3 py-2 text-xs leading-relaxed text-slate-600">
                계산 범위 안내 · 실내 체류 온도는 아직 계산에 반영하지 않아요. 총 노출 시간이 같으면 온도 곡선이 같을 수 있으며,
                이동 시간과 공항 여유는 다시 계산합니다.
            </p>

            <div v-if="recommended" class="mt-4 overflow-x-auto">
                <table class="w-full min-w-[32rem] text-left text-sm tabular-nums">
                    <thead class="text-slate-500">
                        <tr><th class="py-2">Java 재평가</th><th>기존 동선</th><th>실내 대안</th></tr>
                    </thead>
                    <tbody>
                        <tr class="border-t border-slate-200"><th class="py-2 font-semibold">종합 판정</th><td>{{ verdict(briefing.comparison.before?.verdict) }}</td><td class="font-bold">{{ verdict(briefing.comparison.verdict) }}</td></tr>
                        <tr class="border-t border-slate-200"><th class="py-2 font-semibold">온도 범위</th><td>{{ temperature(briefing.comparison.before) }}</td><td class="font-bold">{{ temperature(briefing.comparison) }}</td></tr>
                        <tr class="border-t border-slate-200"><th class="py-2 font-semibold">공항 여유</th><td>{{ airportMargin(briefing.comparison.before) }}</td><td class="font-bold">{{ airportMargin(briefing.comparison) }}</td></tr>
                    </tbody>
                </table>
            </div>

            <div v-if="briefing.sources.length" class="mt-5">
                <h3 class="text-sm font-bold text-slate-800">확인한 규정·안내 자료</h3>
                <ul class="mt-2 space-y-2 text-sm">
                    <li v-for="source in briefing.sources" :key="source.id">
                        <a class="font-semibold text-teal-800 underline" :href="source.url" target="_blank" rel="noreferrer">{{ source.title }}</a>
                        <span class="ml-2 text-xs text-slate-500">{{ source.type }} · 기준일 {{ source.verifiedOn }}</span>
                    </li>
                </ul>
            </div>

            <div class="mt-5 flex flex-wrap gap-2">
                <button v-if="recommended" type="button" class="rounded-lg bg-teal-800 px-4 py-2 text-sm font-bold text-white" @click="apply">이 대안 적용</button>
                <button type="button" class="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold" @click="cancel">취소</button>
            </div>
        </article>
    </section>
</template>
