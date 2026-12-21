import 'leaflet/dist/leaflet.css'
import './assets/main.css'
import { createPinia } from 'pinia'
import { createApp } from 'vue'
import App from './App.vue'
import './auth/auth.css'
import './reviews/reviews.css'
import router from './router/index.js'

createApp(App).use(createPinia()).use(router).mount('#app')
