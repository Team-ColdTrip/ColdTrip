import path from 'node:path'
import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

const REPO_ROOT = path.resolve(fileURLToPath(new URL('..', import.meta.url)))
const DEFAULT_PUBLIC_ORIGIN = 'http://localhost:5173'
const DEFAULT_BACKEND_PORT = 8080

function parseOrigin(value, name) {
    let url
    try {
        url = new URL(value)
    } catch {
        throw new Error(`${name} must be an absolute HTTP(S) origin.`)
    }
    if (!['http:', 'https:'].includes(url.protocol)
        || url.username || url.password || url.search || url.hash
        || (url.pathname !== '' && url.pathname !== '/')) {
        throw new Error(`${name} must be an absolute HTTP(S) origin without credentials, path, query, or fragment.`)
    }
    return url
}

export function resolveFrontendRuntime(env = {}) {
    const publicOrigin = parseOrigin(
        env.COLDTRIP_PUBLIC_ORIGIN || DEFAULT_PUBLIC_ORIGIN,
        'COLDTRIP_PUBLIC_ORIGIN',
    )
    const backendUrl = parseOrigin(
        env.COLDTRIP_BACKEND_URL || `${publicOrigin.protocol}//${publicOrigin.hostname}:${DEFAULT_BACKEND_PORT}`,
        'COLDTRIP_BACKEND_URL',
    )
    const port = publicOrigin.port
        ? Number(publicOrigin.port)
        : (publicOrigin.protocol === 'https:' ? 443 : 80)

    return {
        publicOrigin: publicOrigin.origin,
        backendUrl: backendUrl.origin,
        host: publicOrigin.hostname,
        port,
    }
}

export function canonicalRedirectLocation(publicOrigin, requestHost, requestUrl = '/') {
    if (!requestHost) return null

    const canonical = parseOrigin(publicOrigin, 'COLDTRIP_PUBLIC_ORIGIN')
    let requested
    try {
        requested = new URL(`${canonical.protocol}//${requestHost}`)
    } catch {
        return null
    }
    if (requested.host.toLowerCase() === canonical.host.toLowerCase()) return null

    const safePath = typeof requestUrl === 'string'
        && requestUrl.startsWith('/')
        && !requestUrl.startsWith('//')
        ? requestUrl
        : '/'
    return new URL(safePath, canonical.origin).toString()
}

function canonicalOriginPlugin(publicOrigin) {
    const configure = (server) => {
        server.middlewares.use((request, response, next) => {
            const location = canonicalRedirectLocation(
                publicOrigin,
                request.headers.host,
                request.url,
            )
            if (!location) {
                next()
                return
            }
            response.statusCode = 307
            response.setHeader('Location', location)
            response.end()
        })
    }

    return {
        name: 'coldtrip-canonical-origin',
        configureServer: configure,
        configurePreviewServer: configure,
    }
}

function readEnvironment(mode) {
    const shared = loadEnv(mode, REPO_ROOT, '')
    const frontend = loadEnv(mode, process.cwd(), '')
    return { ...frontend, ...shared, ...process.env }
}

export default defineConfig(({ mode }) => {
    const runtime = resolveFrontendRuntime(readEnvironment(mode))
    const proxy = {
        '/api': runtime.backendUrl,
        '/actuator/health': runtime.backendUrl,
    }

    return {
        plugins: [canonicalOriginPlugin(runtime.publicOrigin), vue(), tailwindcss()],
        server: {
            host: runtime.host,
            port: runtime.port,
            strictPort: true,
            allowedHosts: [runtime.host],
            proxy,
        },
        preview: {
            host: runtime.host,
            port: runtime.port,
            strictPort: true,
            allowedHosts: [runtime.host],
            proxy,
        },
    }
})
