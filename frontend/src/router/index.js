import { createRouter, createWebHistory } from 'vue-router'
import { tabStorage } from '../stores/auth.js'
import AccountView from '../auth/AccountView.vue'
import { readTripReturn, rememberTripReturn } from './tripReturn.js'

const EmailAuthView = () => import('../auth/EmailAuthView.vue')

const router = createRouter({
    history: createWebHistory(),
    routes: [
        { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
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
        { path: '/community', redirect: { name: 'reviews' } },
    ],
})

router.afterEach((to, from, failure) => {
    rememberTripReturn(tabStorage, to, from, failure)
})

export function loginDestination() {
    return readTripReturn(tabStorage) ?? { name: 'account' }
}

export default router
