import tailwindcss from '@tailwindcss/vite'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(() => {
    const backend = process.env.COLDTRIP_BACKEND_URL || 'http://127.0.0.1:8080'

    return {
        plugins: [vue(), tailwindcss()],
        server: {
            proxy: {
                '/api': backend,
                '/actuator/health': backend,
            },
        },
    }
})
