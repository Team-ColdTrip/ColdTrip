import 'leaflet/dist/leaflet.css'
import './assets/main.css'
import { createPinia } from 'pinia'
import { createApp } from 'vue'
import { RouterView } from 'vue-router'
import router from './router/index.js'

createApp(RouterView).use(createPinia()).use(router).mount('#app')
