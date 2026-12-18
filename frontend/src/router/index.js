import { createRouter, createWebHistory } from 'vue-router'
import { tabStorage } from '../stores/auth.js'
import AccountView from '../auth/AccountView.vue'
import DevelopmentHomeView from '../DevelopmentHomeView.vue'
import RoutePlaceholderView from '../views/RoutePlaceholderView.vue'

const EmailAuthView = () => import('../auth/EmailAuthView.vue')

const router = createRouter({
    history: createWebHistory(),
    routes: [
        { path: '/', name: 'home', component: DevelopmentHomeView },
        { path: '/login', name: 'login', component: EmailAuthView },
        { path: '/signup', name: 'signup', component: EmailAuthView },
        { path: '/account', name: 'account', component: AccountView },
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

const returnKey = 'coldtrip.tripReturn'
const tripPaths = ['/explore', '/simulator']

router.afterEach((to, from, failure) => {
    if (failure) return
    if (to.query.status === 'signed-out' || (to.name !== 'login' && to.name !== 'signup')) {
        tabStorage?.removeItem(returnKey)
    } else if (tripPaths.includes(from.path)) {
        tabStorage?.setItem(returnKey, from.fullPath)
    }
})

export function loginDestination() {
    const path = tabStorage?.getItem(returnKey)
    if (path && tripPaths.includes(path.split(/[?#]/, 1)[0])) return path
    return { name: 'account' }
}

export default router
