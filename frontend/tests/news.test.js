import { travelCity } from '../src/explore/travelCities.js'
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import { apiClient } from '../src/api/client.js'
import { useAuthStore } from '../src/stores/auth.js'
import { useNews } from '../src/news/useNews.js'

function response(data) {
    return { data: { data } }
}

function setup(city = 'BUSAN') {
    setActivePinia(createPinia())
    useAuthStore().accessToken = 'news-token'
    return useNews(city)
}

function deferred() {
    let resolve
    let reject
    const promise = new Promise((ok, fail) => { resolve = ok; reject = fail })
    return { promise, resolve, reject }
}

test('도시 필터와 JWT를 붙여 최신 뉴스 5건을 요청한다', async t => {
    const items = [{
        id: 7,
        cityCode: 'BUSAN',
        title: '부산 여행 안내',
        url: 'https://www.gov.uk/foreign-travel-advice/japan',
        source: 'GOV.UK',
        publishedAt: '2026-12-18T08:00:00',
        collectedAt: '2026-12-18T09:00:00',
    }]
    const get = t.mock.method(apiClient, 'get', async () => response(items))
    const news = setup()

    assert.equal(await news.load(), true)

    const [url, config] = get.mock.calls[0].arguments
    assert.equal(url, '/news')
    assert.deepEqual(config.params, { limit: 5, cityCode: 'BUSAN' })
    assert.equal(config.headers.Authorization, 'Bearer news-token')
    assert.deepEqual(news.items.value, items)
    assert.equal(news.loading.value, false)
})

test('토큰이 없으면 요청하지 않고 로그인 안내를 표시한다', async t => {
    const get = t.mock.method(apiClient, 'get', async () => response([]))
    const news = setup()
    useAuthStore().accessToken = null

    assert.equal(await news.load(), false)
    assert.equal(get.mock.callCount(), 0)
    assert.match(news.error.value, /로그인/)
    assert.deepEqual(news.items.value, [])
})

test('도시를 빠르게 바꾸면 이전 요청을 취소하고 새 응답만 표시한다', async t => {
    const first = deferred()
    const second = deferred()
    const signals = []
    let call = 0
    t.mock.method(apiClient, 'get', async (_, config) => {
        signals.push(config.signal)
        return call++ === 0 ? first.promise : second.promise
    })
    const news = setup('BUSAN')
    const firstLoad = news.load()
    news.cityCode.value = 'TOKYO'
    const secondLoad = news.load()

    assert.equal(signals[0].aborted, true)
    const newest = [{ id: 2, title: '도쿄', url: 'https://www.gov.uk/tokyo', source: 'GOV.UK' }]
    second.resolve(response(newest))
    assert.equal(await secondLoad, true)
    first.resolve(response([{ id: 1, title: '부산', url: 'https://www.gov.uk/busan', source: 'GOV.UK' }]))
    assert.equal(await firstLoad, false)
    assert.deepEqual(news.items.value, newest)
})

test('부모의 도시가 바뀌면 목록을 새 도시로 다시 불러온다', async t => {
    setActivePinia(createPinia())
    useAuthStore().accessToken = 'news-token'
    const parentCity = ref('BUSAN')
    const get = t.mock.method(apiClient, 'get', async (_, config) => response([{
        id: config.params.cityCode === 'BUSAN' ? 1 : 2,
        title: config.params.cityCode,
        url: 'https://www.gov.uk/news',
        source: 'GOV.UK',
    }]))
    const news = useNews(parentCity)

    await news.load()
    assert.equal(news.items.value[0].title, 'BUSAN')

    parentCity.value = 'TOKYO'
    for (let turn = 0; turn < 6; turn += 1) await Promise.resolve()

    assert.equal(get.mock.callCount(), 2)
    assert.deepEqual(get.mock.calls[1].arguments[1].params, { limit: 5, cityCode: 'TOKYO' })
    assert.equal(news.cityCode.value, 'TOKYO')
    assert.equal(news.items.value[0].title, 'TOKYO')
})

test('서버가 배열이 아닌 응답을 보내면 빈 목록과 오류를 표시한다', async t => {
    t.mock.method(apiClient, 'get', async () => response({ broken: true }))
    const news = setup()

    assert.equal(await news.load(), false)
    assert.deepEqual(news.items.value, [])
    assert.match(news.error.value, /불러오지 못했어요/)
})

test('탐색 주소의 도시가 없거나 지원하지 않는 값이면 전체 소식을 표시한다', () => {
    for (const value of [undefined, null, 'SEOUL', ['BUSAN', 'TOKYO']]) {
        assert.equal(travelCity(value), '')
    }
    for (const city of ['BUSAN', 'TOKYO', 'OSAKA', 'FUKUOKA', 'BANGKOK', 'PARIS']) {
        assert.equal(travelCity(city), city)
    }
})
