import { createRouter, createWebHistory } from 'vue-router'
import { tabStorage } from '../stores/auth.js'
import AccountView from '../auth/AccountView.vue'
import DevelopmentHomeView from '../DevelopmentHomeView.vue'
import RoutePlaceholderView from '../views/RoutePlaceholderView.vue'

// 아직 구현하지 않은 페이지는 같은 화면에 제목만 바꿔 표시한다.
function placeholder(path, title) {
    return { path, component: RoutePlaceholderView, props: { title } }
}

const EmailAuthView = () => import('../auth/EmailAuthView.vue')

const router = createRouter({
    history: createWebHistory(),
    routes: [
        { path: '/', name: 'home', component: DevelopmentHomeView },
        { path: '/login', name: 'login', component: EmailAuthView },
        { path: '/signup', name: 'signup', component: EmailAuthView },
        { path: '/account', name: 'account', component: AccountView },
        { path: '/explore', name: 'explore', component: () => import('../views/ExploreView.vue') },
        {
            path: '/simulator',
            component: () => import('../views/SimulatorView.vue'),
        },
        { path: '/my-trips', component: () => import('../views/MyTripsView.vue') },
        placeholder('/hotplaces', '핫플레이스 · 현장 후기'),
        placeholder('/places/:placeId', '장소 상세 · 후기'),
        placeholder('/notices', '공지사항'),
        placeholder('/community', '공유게시판'),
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
