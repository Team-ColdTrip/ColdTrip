import assert from 'node:assert/strict'
import { test } from 'node:test'
import { readTripReturn, rememberTripReturn } from '../src/router/tripReturn.js'

function memoryStorage() {
    const values = new Map()
    return {
        getItem: key => values.get(key) ?? null,
        setItem: (key, value) => values.set(key, String(value)),
        removeItem: key => values.delete(key),
    }
}

for (const fullPath of [
    '/explore?cityCode=BUSAN',
    '/simulator?planId=9001&version=2',
    '/my-trips?tripId=7',
    '/reviews?city=도쿄',
    '/places/tyo-haneda?city=도쿄',
]) {
    test('로그인 전 내부 여행 경로와 쿼리를 기억한다: ' + fullPath, () => {
        const storage = memoryStorage()
        const path = fullPath.split('?', 1)[0]

        rememberTripReturn(storage, { name: 'login', query: {} }, { path, fullPath }, undefined)

        assert.equal(readTripReturn(storage), fullPath)
    })
}

test('외부 주소나 허용하지 않은 경로는 로그인 후 복귀 대상으로 쓰지 않는다', () => {
    for (const path of [
        'https://evil.example/my-trips',
        '//evil.example/my-trips',
        '/account',
        '/my-trips/../../admin',
        '/places/../../admin',
        '/places/tyo-haneda/extra',
        '//places/tyo-haneda',
    ]) {
        const storage = memoryStorage()
        storage.setItem('coldtrip.tripReturn', path)

        assert.equal(readTripReturn(storage), null)
    }
})

test('로그아웃으로 로그인 화면에 오면 이전 복귀 경로를 지운다', () => {
    const storage = memoryStorage()
    storage.setItem('coldtrip.tripReturn', '/my-trips')

    rememberTripReturn(
        storage,
        { name: 'login', query: { status: 'signed-out' } },
        { path: '/my-trips', fullPath: '/my-trips' },
        undefined,
    )

    assert.equal(readTripReturn(storage), null)
})

test('여행 화면을 떠나 다른 화면으로 이동하면 저장한 복귀 경로를 지운다', () => {
    const storage = memoryStorage()
    storage.setItem('coldtrip.tripReturn', '/explore')

    rememberTripReturn(
        storage,
        { name: 'account', query: {} },
        { path: '/explore', fullPath: '/explore' },
        undefined,
    )

    assert.equal(readTripReturn(storage), null)
})

test('라우팅 실패나 저장소 차단 상황에서는 예외 없이 복귀 경로를 다루지 않는다', () => {
    const storage = memoryStorage()
    storage.setItem('coldtrip.tripReturn', '/simulator')

    rememberTripReturn(
        storage,
        { name: 'login', query: {} },
        { path: '/simulator', fullPath: '/simulator' },
        new Error('navigation aborted'),
    )
    assert.equal(readTripReturn(storage), '/simulator')
    assert.equal(readTripReturn(null), null)
    assert.doesNotThrow(() => rememberTripReturn(
        null, { name: 'login', query: {} }, { path: '/my-trips', fullPath: '/my-trips' }, undefined,
    ))
})
