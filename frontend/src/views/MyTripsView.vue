<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AirportDeadlineNotice from '../components/AirportDeadlineNotice.vue'
import TemperatureCurve from '../components/TemperatureCurve.vue'
import { useTrips } from '../simulator/useTrips.js'

const { trips, selected, loading, detailLoading, busyId, error, notice, needsRefresh, needsLogin,
    loadTrips, selectTrip, rename, remove, refresh, recheck } = useTrips()
const route = useRoute()
const editingId = ref(null)
const draftTitle = ref('')

const statusInfo = {
    CURRENT: {
        label: '최신 조건과 일치', badge: 'bg-emerald-100 text-emerald-800',
        panel: 'border-emerald-200 bg-emerald-50', title: '지금 다시 계산해도 같은 조건이에요',
        description: '저장한 뒤 날씨 등 확인 조건이 달라지지 않았어요.',
    },
    STALE: {
        label: '재확인 필요', badge: 'bg-amber-100 text-amber-900',
        panel: 'border-amber-200 bg-amber-50', title: '날씨나 조건이 바뀌었어요',
        description: '아래 결과는 저장한 순간의 기록이에요. 최신 조건으로 다시 계산해 확인해 주세요.',
    },
    UNKNOWN: {
        label: '재확인 필요', badge: 'bg-slate-200 text-slate-800',
        panel: 'border-slate-200 bg-slate-50', title: '최신 조건을 확인할 수 없어요',
        description: '저장한 결과는 그대로 보관돼요. 대체값을 사용했거나 최신 데이터를 불러오지 못했어요.',
    },
}
const verdictInfo = {
    SAFE: { label: '양호', badge: 'bg-emerald-100 text-emerald-800' },
    CAUTION: { label: '주의', badge: 'bg-amber-100 text-amber-900' },
    DANGER: { label: '위험', badge: 'bg-rose-100 text-rose-800' },
}
const selectedStatus = computed(() => statusInfo[selected.value?.status] ?? statusInfo.UNKNOWN)
const selectedVerdict = computed(() => verdictInfo[selected.value?.report?.verdict] ?? { label: '확인 필요', badge: 'bg-slate-100 text-slate-700' })

function formatDate(value) {
    const date = new Date(value)
    if (!value || Number.isNaN(date.getTime())) return '저장 시각 정보 없음'
    return new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}
function formatTemp(value) { return Number.isFinite(value) ? value.toFixed(1) + '°C' : '—' }
function formatMinutes(value) { return Number.isFinite(value) ? value + '분' : '—' }
function startRename(trip) { editingId.value = trip.id; draftTitle.value = trip.title }
function cancelRename() { editingId.value = null; draftTitle.value = '' }
async function submitRename(trip) {
    if (!draftTitle.value.trim()) return
    if (await rename(trip.id, draftTitle.value)) cancelRename()
}
async function confirmRemove(trip) {
    if (busyId.value !== null) return
    const ok = window.confirm('"' + trip.title + '" 일정을 삭제할까요? 저장된 기록은 복구할 수 없어요.')
    if (ok) await remove(trip.id)
}
async function reloadAll() { cancelRename(); await refresh() }
onMounted(async () => {
    await loadTrips()
    const requestedId = Number(route.query.tripId)
    const initial = trips.value.find(trip => trip.id === requestedId) ?? trips.value[0]
    if (!error.value && initial) await selectTrip(initial.id)
})
</script>

<template>
    <main class="min-h-screen bg-[#F8FAFC] text-slate-900">
        <div class="mx-auto max-w-6xl px-4 py-10 lg:px-8">
            <header class="flex flex-wrap items-center justify-between gap-3">
                <RouterLink class="font-bold text-teal-800" to="/">← ColdTrip</RouterLink>
                <RouterLink class="rounded-lg border border-teal-800 px-4 py-2 text-sm font-bold text-teal-800 hover:bg-teal-50" to="/explore">새 여행 안전 체크</RouterLink>
            </header>
            <div class="mt-9 max-w-2xl">
                <p class="text-xs font-bold tracking-[0.16em] text-teal-800">MY SAFE TRIPS</p>
                <h1 class="mt-2 text-3xl font-bold tracking-tight">내 콜드트립 일정</h1>
                <p class="mt-3 leading-relaxed text-slate-600">저장한 순간의 판정과 온도 곡선을 그대로 보관해요. 조건이 달라지면 출발 전에 다시 확인하도록 알려드려요.</p>
            </div>

            <div v-if="error" class="mt-6 flex flex-wrap items-center justify-between gap-3 rounded-xl bg-rose-50 px-4 py-3 text-sm text-rose-800" role="alert">
                <span>{{ error }}</span>
                <RouterLink v-if="needsLogin" class="trip-primary-action rounded-lg bg-rose-800 px-3 py-1.5 font-bold text-white" to="/login">로그인</RouterLink>
                <button v-else class="rounded-lg bg-rose-800 px-3 py-1.5 font-bold text-white" type="button" @click="reloadAll">{{ needsRefresh ? '최신 버전 불러오기' : '다시 시도' }}</button>
            </div>
            <p v-if="notice" class="mt-6 rounded-xl bg-teal-50 px-4 py-3 text-sm font-semibold text-teal-900" role="status">{{ notice }}</p>

            <p v-if="loading" class="mt-10 rounded-2xl border border-slate-200 bg-white p-8 text-center text-slate-600" role="status">저장한 일정을 불러오는 중…</p>
            <section v-else-if="!trips.length && !error" class="mt-10 rounded-2xl border border-dashed border-teal-800/30 bg-white p-8 text-center">
                <h2 class="text-xl font-bold">아직 저장한 일정이 없어요</h2>
                <p class="mt-2 text-slate-600">여행지와 약 정보를 입력하고 나만의 안전 리포트를 만들어 보세요.</p>
                <RouterLink class="trip-primary-action mt-5 inline-block rounded-lg bg-teal-800 px-5 py-2.5 font-bold text-white hover:bg-teal-900" to="/explore">여행 안전 체크 시작하기</RouterLink>
            </section>

            <div v-else-if="trips.length" class="mt-8 grid gap-6 lg:grid-cols-[minmax(0,20rem)_minmax(0,1fr)]">
                <section aria-label="저장한 일정 목록">
                    <ul class="space-y-3">
                        <li v-for="trip in trips" :key="trip.id" class="rounded-2xl border bg-white p-4 shadow-sm" :class="selected?.id === trip.id ? 'border-teal-700 ring-2 ring-teal-700/15' : 'border-slate-200'">
                            <form v-if="editingId === trip.id" @submit.prevent="submitRename(trip)">
                                <label class="sr-only" :for="'trip-title-' + trip.id">일정 이름</label>
                                <input :id="'trip-title-' + trip.id" v-model="draftTitle" class="w-full rounded-lg border border-teal-700 px-3 py-2 font-semibold focus:outline-none" maxlength="120" required :disabled="busyId === trip.id">
                                <div class="mt-3 flex gap-2">
                                    <button class="trip-card-action trip-card-action--primary" type="submit" :disabled="busyId === trip.id || !draftTitle.trim()">{{ busyId === trip.id ? '저장 중…' : '저장' }}</button>
                                    <button class="trip-card-action" type="button" :disabled="busyId === trip.id" @click="cancelRename">취소</button>
                                </div>
                            </form>
                            <template v-else>
                                <button class="trip-select -m-2 block w-[calc(100%+1rem)] rounded-xl p-2 text-left transition-colors hover:bg-slate-50 focus:outline-none focus-visible:ring-2 focus-visible:ring-teal-700" type="button"
                                        :aria-pressed="selected?.id === trip.id" :disabled="busyId === trip.id"
                                        :aria-label="trip.title + ' 일정 선택'" @click="selectTrip(trip.id)">
                                    <span class="block break-words text-base font-bold">{{ trip.title }}</span>
                                    <span class="mt-1 block text-xs text-slate-500">v{{ trip.version }} · {{ formatDate(trip.createdAt) }}</span>
                                    <span class="mt-1 block text-xs font-semibold" :class="selected?.id === trip.id ? 'text-teal-800' : 'text-slate-400'">{{ selected?.id === trip.id ? '선택된 일정이에요' : '눌러서 저장 결과 보기' }}</span>
                                </button>
                                <div class="mt-4 flex flex-wrap gap-2 border-t border-slate-100 pt-3">
                                    <RouterLink class="trip-card-action trip-card-action--primary" :to="{ path: '/simulator', query: { planId: String(trip.id) } }">리포트 보기</RouterLink>
                                    <button class="trip-card-action" type="button" :disabled="busyId !== null" @click="startRename(trip)">제목 수정</button>
                                    <button class="ml-auto rounded-lg px-2.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:opacity-50" type="button" :disabled="busyId !== null" @click="confirmRemove(trip)">{{ busyId === trip.id ? '삭제 중…' : '삭제' }}</button>
                                </div>
                            </template>
                        </li>
                    </ul>
                </section>

                <section aria-live="polite">
                    <p v-if="detailLoading" class="rounded-2xl border border-slate-200 bg-white p-8 text-center text-slate-600" role="status">저장된 결과를 불러오는 중…</p>
                    <article v-else-if="selected" class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-7">
                        <div class="flex flex-wrap items-start justify-between gap-3">
                            <div>
                                <p class="text-xs font-bold tracking-[0.12em] text-teal-800">SAVED SNAPSHOT</p>
                                <h2 class="mt-1 break-words text-2xl font-bold">{{ selected.title }}</h2>
                                <p class="mt-1 text-xs text-slate-500">v{{ selected.version }} · {{ formatDate(selected.createdAt) }}</p>
                            </div>
                            <span class="rounded-full px-3 py-1 text-xs font-bold" :class="selectedStatus.badge">{{ selectedStatus.label }}</span>
                        </div>

                        <div class="mt-5 rounded-xl border p-4" :class="selectedStatus.panel">
                            <p class="font-bold">{{ selectedStatus.title }}</p>
                            <p class="mt-1 text-sm leading-relaxed">{{ selectedStatus.description }}</p>
                            <button v-if="selected.status === 'STALE'" type="button" class="mt-3 rounded-lg bg-amber-900 px-3 py-2 text-sm font-bold text-white disabled:opacity-60" :disabled="busyId === selected.id" @click="recheck">{{ busyId === selected.id ? '최신 조건 확인 중…' : '같은 일정으로 다시 확인' }}</button>
                            <button v-else-if="selected.status === 'UNKNOWN'" class="mt-3 rounded-lg border border-slate-400 bg-white px-3 py-1.5 text-sm font-bold" type="button" @click="reloadAll">다시 확인</button>
                        </div>

                        <template v-if="selected.report">
                            <dl class="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-4">
                                <div class="rounded-xl bg-slate-50 p-3"><dt class="text-xs text-slate-500">저장 당시 판정</dt><dd class="mt-1"><span class="rounded-full px-2 py-0.5 text-sm font-bold" :class="selectedVerdict.badge">{{ selectedVerdict.label }}</span></dd></div>
                                <div class="rounded-xl bg-slate-50 p-3"><dt class="text-xs text-slate-500">온도 범위</dt><dd class="mt-1 font-bold tabular-nums">{{ formatTemp(selected.report.minTempC) }} ~ {{ formatTemp(selected.report.maxTempC) }}</dd></div>
                                <div class="rounded-xl bg-slate-50 p-3"><dt class="text-xs text-slate-500">약 휴대 시간</dt><dd class="mt-1 font-bold tabular-nums">{{ formatMinutes(selected.report.samples?.at(-1)?.elapsedMinutes) }}</dd></div>
                                <div class="rounded-xl bg-slate-50 p-3"><dt class="text-xs text-slate-500">저장 버전</dt><dd class="mt-1 font-bold tabular-nums">v{{ selected.version }}</dd></div>
                            </dl>
                            <p v-if="selected.report.degradedMode" class="mt-4 text-sm text-amber-900">저장 당시 일부 데이터에 대체값을 사용했어요.</p>
                            <AirportDeadlineNotice :report="selected.report" />

                            <div class="mt-6 min-w-0 border-t border-slate-100 pt-5">
                                <h3 class="text-lg font-bold">저장 당시 온도 흐름</h3>
                                <p class="mt-1 text-sm text-slate-600">아래 그래프는 이후 날씨가 바뀌어도 저장한 순간의 기록을 보여줘요.</p>
                                <div class="mt-4">
                                    <TemperatureCurve :samples="selected.report.samples ?? []" :before="selected.report.before?.samples ?? []" />
                                </div>
                            </div>
                        </template>
                        <p v-else class="mt-6 text-sm text-slate-600">저장된 리포트가 없어요.</p>

                        <p class="mt-6 text-xs leading-relaxed text-slate-500">이 결과는 저장 당시 조건을 기준으로 한 모의 계산이에요. 실제 보관은 제품별 안내를 따르세요.</p>
                    </article>
                    <div v-else class="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-slate-600">목록에서 일정 카드를 누르면 저장한 리포트를 확인할 수 있어요.</div>
                </section>
            </div>
        </div>
    </main>
</template>

<style scoped>
.trip-card-action {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    min-height: 34px;
    padding: 7px 13px;
    border: 1px solid var(--line);
    border-radius: 9px;
    background: var(--surface);
    color: var(--ink-muted);
    font-size: var(--fs-small);
    font-weight: var(--fw-semibold);
    line-height: 1.3;
    transition: background-color 140ms ease, border-color 140ms ease, color 140ms ease;
}
.trip-card-action:hover:not(:disabled) { border-color: var(--brand); background: var(--brand-soft); color: var(--brand); }
.trip-card-action:disabled { opacity: .5; }
.trip-card-action--primary { border-color: var(--safe); color: var(--safe); }
.trip-card-action--primary:hover:not(:disabled) { border-color: var(--safe); background: #F0FDFA; color: var(--safe); }
.trip-primary-action,
.trip-primary-action:hover {
    color: #FFFFFF;
}
</style>
