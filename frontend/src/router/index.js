import { createRouter, createWebHistory } from 'vue-router'
import { tabStorage } from '../stores/auth.js'
import AccountView from '../auth/AccountView.vue'
import DevelopmentHomeView from '../DevelopmentHomeView.vue'
import RoutePlaceholderView from '../views/RoutePlaceholderView.vue'
import { readTripReturn, rememberTripReturn } from './tripReturn.js'

const EmailAuthView = () => import('../auth/EmailAuthView.vue')

// 아직 구현하지 않은 페이지는 같은 화면에 제목만 바꿔 표시한다.
function placeholder(path, title) {
    return { path, component: RoutePlaceholderView, props: { title } }
}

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
        { path: '/reviews', name: 'reviews', component: () => import('../views/ReviewsView.vue') },
        { path: '/hotplaces', name: 'hotplaces', component: () => import('../views/HotplacesView.vue') },
        { path: '/places/:placeId', name: 'place-detail', component: () => import('../views/PlaceDetailView.vue') },
        { path: '/notices', name: 'notices', component: () => import('../views/NoticesView.vue') },
        placeholder('/community', '공유게시판'),
    ],
})

router.afterEach((to, from, failure) => {
    rememberTripReturn(tabStorage, to, from, failure)
})

export function loginDestination() {
    return readTripReturn(tabStorage) ?? { name: 'account' }
}

export default router
