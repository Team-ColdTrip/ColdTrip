import { createRouter, createWebHistory } from 'vue-router'
import AccountView from '../auth/AccountView.vue'

const EmailAuthView = () => import('../auth/EmailAuthView.vue')

const router = createRouter({
    history: createWebHistory(),
    scrollBehavior(to, from, savedPosition) {
        if (savedPosition) return savedPosition
        return { top: 0 }
    },
    routes: [
        { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
        { path: '/login', name: 'login', component: EmailAuthView },
        { path: '/signup', name: 'signup', component: EmailAuthView },
        { path: '/account', name: 'account', component: AccountView },
        { path: '/explore', name: 'explore', component: () => import('../views/ExploreView.vue') },
        {
            path: '/simulator',
            component: () => import('../views/SimulatorView.vue'),
            beforeEnter: to => {
                const planId = to.query.planId
                const savedPlan = typeof planId === 'string' && /^[1-9]\d*$/.test(planId)
                return savedPlan || to.query.current === '1' ? true : { name: 'explore' }
            },
        },
        { path: '/my-trips', component: () => import('../views/MyTripsView.vue') },
        { path: '/reviews', name: 'reviews', component: () => import('../views/ReviewsView.vue') },
        { path: '/hotplaces', redirect: { name: 'reviews' } },
        { path: '/places/:placeId', name: 'place-detail', component: () => import('../views/PlaceDetailView.vue') },
        { path: '/notices', name: 'notices', component: () => import('../views/NoticesView.vue') },
        { path: '/community', redirect: { name: 'reviews' } },
    ],
})

export default router
