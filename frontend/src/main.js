import { createPinia } from 'pinia'
import { createApp } from 'vue'
import { createRouter, createWebHistory, RouterView } from 'vue-router'
import DevelopmentHomeView from './DevelopmentHomeView.vue'

const router = createRouter({
    history: createWebHistory(),
    routes: [{ path: '/', component: DevelopmentHomeView }],
})

createApp(RouterView).use(createPinia()).use(router).mount('#app')
