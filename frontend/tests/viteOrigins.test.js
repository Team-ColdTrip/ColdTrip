import test from 'node:test'
import assert from 'node:assert/strict'

import {
    canonicalRedirectLocation,
    resolveFrontendRuntime,
} from '../vite.config.js'

test('frontend runtime follows the shared public and backend origins', () => {
    assert.deepEqual(resolveFrontendRuntime({
        COLDTRIP_PUBLIC_ORIGIN: 'http://127.0.0.1:9100',
        COLDTRIP_BACKEND_URL: 'http://localhost:18100',
    }), {
        publicOrigin: 'http://127.0.0.1:9100',
        backendUrl: 'http://localhost:18100',
        host: '127.0.0.1',
        port: 9100,
    })
})

test('frontend runtime derives a same-host backend default when no proxy URL is set', () => {
    const runtime = resolveFrontendRuntime({
        COLDTRIP_PUBLIC_ORIGIN: 'http://127.0.0.1:9200',
    })

    assert.equal(runtime.publicOrigin, 'http://127.0.0.1:9200')
    assert.equal(runtime.backendUrl, 'http://127.0.0.1:8080')
    assert.equal(runtime.host, '127.0.0.1')
    assert.equal(runtime.port, 9200)
})

test('canonical redirect sends the other loopback hostname to the configured origin', () => {
    assert.equal(
        canonicalRedirectLocation('http://localhost:5173', '127.0.0.1:5173', '/login?intent=report'),
        'http://localhost:5173/login?intent=report',
    )
    assert.equal(
        canonicalRedirectLocation('http://127.0.0.1:5173', 'localhost:5173', '/my-trips'),
        'http://127.0.0.1:5173/my-trips',
    )
    assert.equal(
        canonicalRedirectLocation('http://localhost:5173', 'localhost:5173', '/login'),
        null,
    )
})

test('canonical redirect rejects protocol-relative paths', () => {
    assert.equal(
        canonicalRedirectLocation('http://localhost:5173', '127.0.0.1:5173', '//evil.example/phish'),
        'http://localhost:5173/',
    )
})

test('frontend runtime rejects non-origin values', () => {
    assert.throws(() => resolveFrontendRuntime({
        COLDTRIP_PUBLIC_ORIGIN: 'http://localhost:5173/app',
    }), /COLDTRIP_PUBLIC_ORIGIN/)
    assert.throws(() => resolveFrontendRuntime({
        COLDTRIP_BACKEND_URL: 'http://user:pass@localhost:8080',
    }), /COLDTRIP_BACKEND_URL/)
})
