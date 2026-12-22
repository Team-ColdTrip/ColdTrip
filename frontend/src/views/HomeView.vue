<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import { HOME_CITIES, startHref } from '../home/homeContent.js'
import heroImage from '../assets/login-travel.jpg'
import tokyoImage from '../assets/cities/tokyo.jpg'
import osakaImage from '../assets/cities/osaka.jpg'
import parisImage from '../assets/cities/paris.jpg'
import bangkokImage from '../assets/cities/bangkok.jpg'
import busanImage from '../assets/cities/busan.jpg'
import fukuokaImage from '../assets/cities/fukuoka.jpg'

const account = useAuthStore()
const signedIn = computed(() => Boolean(account.profile || account.accessToken))

const CITY_IMAGES = {
    TOKYO: tokyoImage,
    OSAKA: osakaImage,
    PARIS: parisImage,
    BANGKOK: bangkokImage,
    BUSAN: busanImage,
    FUKUOKA: fukuokaImage,
}
const cityCards = HOME_CITIES.map(city => ({
    ...city,
    image: CITY_IMAGES[city.code],
    href: startHref(city.code),
}))

const STEPS = [
    {
        id: 'plan',
        tone: 'border-[#0F4C81] bg-[#EFF6FF] text-[#0F4C81]',
        labelClass: 'text-[#0F4C81]',
        title: '설문처럼 고르는 내 여행 조건',
        label: '여정 조건 입력',
        description: '가는 도시, 약을 챙겨가는지 현지에서 받는지, 쓰는 보냉 가방과 들를 숙소·관광지를 차례대로 고르기만 하면 돼요.',
        paths: [
            'M9 4.5H7a2 2 0 0 0-2 2V19a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V6.5a2 2 0 0 0-2-2h-2',
            'M9 4.5V3h6v1.5',
            'm9 13 2 2 4-4',
        ],
    },
    {
        id: 'check',
        tone: 'border-[#0F766E] bg-[#CCFBF1] text-[#0F766E]',
        labelClass: 'text-[#0F766E]',
        title: '얼거나 상하는 구간 즉시 확인',
        label: '온도 구간 점검',
        description: '흔한 아이스팩에 약이 닿아 영하로 얼 위험부터 한여름 야외 관광 중 온도가 오르는 구간까지 한눈에 확인하고 바로 해결해요.',
        paths: [
            'M10 14.5V5a2 2 0 1 1 4 0v9.5a4 4 0 1 1-4 0Z',
            'M12 10v6',
        ],
    },
    {
        id: 'recheck',
        tone: 'border-[#92400E] bg-[#FEF3C7] text-[#92400E]',
        labelClass: 'text-[#92400E]',
        title: '일정 저장 및 날씨·규정 변동 알림',
        label: '출발 전 재확인',
        description: '저장해 둔 여행 일정에 폭염 예보나 해외 병원 처방 제한 소식이 생기면 출발 전에 먼저 알려드려 다시 점검할 수 있어요.',
        paths: [
            'M6 16V11a6 6 0 1 1 12 0v5l1.5 2h-15L6 16Z',
            'M10 20a2 2 0 0 0 4 0',
        ],
    },
]
</script>

<template>
    <main class="home-page flex-1 bg-white">
        <section class="border-b border-slate-200 bg-white">
            <div class="mx-auto grid max-w-6xl grid-cols-1 items-center gap-6 px-4 py-8 sm:py-10 lg:grid-cols-12 lg:gap-12 lg:px-8 lg:py-14">
                <div class="space-y-4 sm:space-y-5 lg:col-span-6">
                    <p class="text-xs font-bold tracking-[0.16em] text-[#0F4C81]">COLDTRIP · 냉장 의약품 여행 안전 플래너</p>
                    <h1 class="break-keep text-[26px] font-bold leading-[1.25] tracking-tight text-slate-900 sm:text-[38px]">
                        마운자로·인슐린 들고 떠나는 여행,<br>
                        약이 얼거나 상할 걱정 없이
                    </h1>
                    <p class="text-[14px] leading-relaxed text-slate-600 sm:text-[16px]">
                        냉장 주사제를 들고 떠나는 여행자를 위한 안전 플래너입니다. 집 냉장고에서 꺼낸 순간부터
                        약을 들고 이동하는 동안 예상 온도가 어떻게 변하는지, 어디서 보냉에 주의해야 할지 확인해 보세요.
                    </p>
                    <div class="flex flex-wrap items-center gap-3 pt-1">
                        <RouterLink to="/explore"
                                    class="home-primary-action inline-flex items-center gap-2 rounded-xl bg-[#0F4C81] px-6 py-3 text-[14px] font-bold text-white transition-colors hover:bg-[#0B3A63] sm:py-3.5 sm:text-[15px]">
                            <span>여행 안전 체크 시작하기</span>
                            <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                <path d="M5 12h14M13 6l6 6-6 6" />
                            </svg>
                        </RouterLink>
                        <RouterLink v-if="signedIn" to="/my-trips"
                                    class="rounded-xl border border-slate-300 bg-white px-5 py-3 text-[14px] font-semibold text-slate-900 hover:bg-slate-50 sm:py-3.5 sm:text-[15px]">
                            내 일정 보기
                        </RouterLink>
                        <RouterLink v-else to="/login"
                                    class="rounded-xl border border-slate-300 bg-white px-5 py-3 text-[14px] font-semibold text-slate-900 hover:bg-slate-50 sm:py-3.5 sm:text-[15px]">
                            로그인
                        </RouterLink>
                    </div>
                    <div class="hidden flex-wrap items-center gap-5 pt-1 text-[13px] text-slate-600 sm:flex">
                        <span class="inline-flex items-center gap-1.5">
                            <svg class="h-4 w-4 text-[#0F4C81]" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                <path d="M3 12 21 4l-4 16-5-5-4 4v-6l10-6" />
                            </svg>
                            <span>지참 출국 · 현지 수령 모두 지원</span>
                        </span>
                        <span class="inline-flex items-center gap-1.5">
                            <svg class="h-4 w-4 text-[#0F4C81]" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                <path d="M10 14.5V5a2 2 0 1 1 4 0v9.5a4 4 0 1 1-4 0Z" />
                                <path d="M12 10v6" />
                            </svg>
                            <span>아이스팩 동결(0℃↓)까지 함께 점검</span>
                        </span>
                    </div>
                </div>

                <div class="lg:col-span-6">
                    <figure class="relative overflow-hidden rounded-2xl border border-slate-200 bg-slate-100 shadow-sm">
                        <img :src="heroImage" alt="햇살이 드는 비행기 창가 테이블 위 여권과 네이비색 냉장 의약품 보냉 파우치"
                             class="h-[210px] w-full object-cover sm:h-[310px] lg:h-[360px]">
                        <figcaption class="flex flex-col justify-between gap-2.5 border-t border-slate-200 bg-white/95 px-4 py-3.5 sm:flex-row sm:items-center sm:gap-3 sm:px-5">
                            <div>
                                <p class="text-[13px] font-bold text-slate-900">항공편을 이용한다면 항공사 반입 기준을 확인하세요</p>
                                <p class="text-[12px] text-slate-600">내 보냉 파우치와 여행 일정에 맞는 딱 알맞은 준비물을 찾아드려요</p>
                            </div>
                            <span class="shrink-0 self-start rounded-md bg-[#CCFBF1] px-2.5 py-1 text-[12px] font-bold text-[#0F766E] sm:self-auto">2~8℃ 안전 기준</span>
                        </figcaption>
                    </figure>
                </div>
            </div>
        </section>

        <section class="mx-auto w-full max-w-6xl space-y-6 px-4 py-10 lg:px-8" aria-labelledby="home-steps-title">
            <div class="space-y-1">
                <h2 id="home-steps-title" class="text-[22px] font-bold text-slate-900">복잡한 계산 없이 3단계로 끝나요</h2>
                <p class="text-[14px] text-slate-600">어려운 용어나 수식 대신, 여정 흐름을 따라 차례대로 점검해 드립니다.</p>
            </div>
            <ol class="grid grid-cols-1 gap-7 md:grid-cols-3 md:gap-8">
                <li v-for="step in STEPS" :key="step.id" class="flex items-start gap-4 md:flex-col md:gap-3">
                    <div class="flex h-12 w-12 shrink-0 items-center justify-center rounded-full border-2" :class="step.tone">
                        <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path v-for="(d, index) in step.paths" :key="index" :d="d" />
                        </svg>
                    </div>
                    <div class="space-y-1.5 pt-0.5">
                        <h3 class="text-[16px] font-bold text-slate-900">{{ step.title }}</h3>
                        <p class="text-[12px] font-semibold" :class="step.labelClass">{{ step.label }}</p>
                        <p class="text-[13px] leading-relaxed text-slate-600">{{ step.description }}</p>
                    </div>
                </li>
            </ol>
        </section>

        <section class="mx-auto w-full max-w-6xl space-y-5 px-4 pb-14 lg:px-8" aria-labelledby="home-cities-title">
            <div>
                <h2 id="home-cities-title" class="text-[20px] font-bold text-slate-900">어디로 떠나시나요?</h2>
                <p class="text-[13px] text-slate-600">여행지를 누르면 바로 해당 도시 기준으로 안전 체크를 시작할 수 있어요.</p>
            </div>
            <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                <RouterLink v-for="city in cityCards" :key="city.code" :to="city.href"
                            class="group flex flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white text-left transition-all hover:border-[#0F4C81]">
                    <div class="h-36 w-full overflow-hidden bg-slate-100">
                        <img :src="city.image" :alt="city.name + ' 여행지 풍경'"
                             class="h-full w-full object-cover transition-transform duration-300 group-hover:scale-[1.03]">
                    </div>
                    <div class="flex flex-1 flex-col justify-between gap-2 p-4">
                        <div>
                            <div class="flex items-center justify-between gap-2">
                                <span class="inline-flex items-center gap-1 text-[15px] font-bold text-slate-900">
                                    <svg class="h-3.5 w-3.5 text-[#0F4C81]" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                        <path d="M12 21s7-6.2 7-11a7 7 0 1 0-14 0c0 4.8 7 11 7 11Z" />
                                        <path d="M12 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Z" />
                                    </svg>
                                    {{ city.name }}
                                </span>
                                <span class="text-[12px] font-semibold text-slate-600">{{ city.region }}</span>
                            </div>
                            <p class="mt-1.5 text-[12px] leading-relaxed text-slate-600">{{ city.tip }}</p>
                        </div>
                        <span class="inline-flex items-center gap-1 pt-1 text-[12px] font-bold text-[#0F4C81]">
                            체크 시작하기
                            <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                <path d="M5 12h14M13 6l6 6-6 6" />
                            </svg>
                        </span>
                    </div>
                </RouterLink>
            </div>
        </section>
    </main>
</template>


<style scoped>
.home-primary-action,
.home-primary-action:hover {
    color: #FFFFFF;
}
</style>
