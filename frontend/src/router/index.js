import { createRouter, createWebHistory } from 'vue-router'
import DevelopmentHomeView from '../DevelopmentHomeView.vue'
import RoutePlaceholderView from '../views/RoutePlaceholderView.vue'

export default createRouter({
    history: createWebHistory(),
    routes: [
        { path: '/', component: DevelopmentHomeView },
        {
            path: '/login',
            component: RoutePlaceholderView,
            props: { title: '로그인 · 회원가입' },
        },
        {
            path: '/explore',
            component: RoutePlaceholderView,
            props: { title: '여행 안전 체크 · 동선 편집' },
        },
        {
            path: '/simulator',
            component: RoutePlaceholderView,
            props: { title: '여행 안전 리포트 · AI 코치' },
        },
        {
            path: '/my-trips',
            component: RoutePlaceholderView,
            props: { title: '내 안전 일정' },
        },
        {
            path: '/hotplaces',
            component: RoutePlaceholderView,
            props: { title: '핫플레이스 · 현장 후기' },
        },
        {
            path: '/places/:placeId',
            component: RoutePlaceholderView,
            props: { title: '장소 상세 · 후기' },
        },
        {
            path: '/notices',
            component: RoutePlaceholderView,
            props: { title: '공지사항' },
        },
        {
            path: '/community',
            component: RoutePlaceholderView,
            props: { title: '공유게시판' },
        },
    ],
})
