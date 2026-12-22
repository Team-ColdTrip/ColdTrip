import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import test from 'node:test'
import {
    emptyHotplaceFields,
    fieldsFromHotplaceQuery,
    hotplaceQueryFromPlace,
    hotplaceQueryWithoutPrefill,
    sortByReviewCount,
} from '../src/reviews/hotplaceEntry.js'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

test('장소 상세의 현재 장소를 핫플레이스 등록 폼 프리필로 넘긴다', () => {
    const query = hotplaceQueryFromPlace({
        placeId: 'TOUR_API:123',
        title: '긴자 메디컬 내과',
        cityCode: 'TOKYO',
        placeType: 'MEDICAL',
        lat: 35.6717,
        lng: 139.7649,
        imageUrl: 'https://example.com/clinic.jpg',
    })
    assert.deepEqual(query, {
        new: '1',
        prefillTitle: '긴자 메디컬 내과',
        prefillCity: 'TOKYO',
        prefillCategory: 'MEDICAL',
        prefillLat: '35.6717',
        prefillLng: '139.7649',
        prefillImage: 'https://example.com/clinic.jpg',
    })
})

test('프리셋 폴백 장소는 도시 이름·유형·도시 중심 좌표로 프리필한다', () => {
    const query = hotplaceQueryFromPlace(
        { placeId: 'tyo-haneda', title: '도쿄 하네다 국제공항 (T3)', placeType: 'AIRPORT', imageUrl: '/images/reviews/airport.jpg' },
        { city: '도쿄', type: 'airport' },
    )
    assert.equal(query.new, '1')
    assert.equal(query.prefillCity, 'TOKYO')
    assert.equal(query.prefillCategory, 'AIRPORT')
    assert.equal(query.prefillLat, '35.6762')
    assert.equal(query.prefillLng, '139.6503')
    assert.equal(query.prefillImage, '/images/reviews/airport.jpg')
})

test('프리필 쿼리를 등록 폼 초기값으로 복원하고 잘못된 값은 기본값으로 대체한다', () => {
    const fields = fieldsFromHotplaceQuery({
        prefillTitle: '도쿄 하네다 국제공항 (T3)',
        prefillCity: 'TOKYO',
        prefillCategory: 'AIRPORT',
        prefillLat: '35.5494',
        prefillLng: '139.7798',
        prefillImage: 'https://example.com/a.jpg',
    })
    assert.deepEqual(fields, {
        cityCode: 'TOKYO',
        title: '도쿄 하네다 국제공항 (T3)',
        description: '',
        category: 'AIRPORT',
        lat: 35.5494,
        lng: 139.7798,
        imageUrl: 'https://example.com/a.jpg',
    })

    const fallback = fieldsFromHotplaceQuery({ prefillCity: 'TOKYO', prefillCategory: 'UNKNOWN', prefillLat: 'abc' })
    assert.equal(fallback.category, 'ATTRACTION')
    assert.equal(fallback.lat, 35.6762)
    assert.equal(fallback.lng, 139.6503)

    const base = emptyHotplaceFields()
    assert.deepEqual(fieldsFromHotplaceQuery({}, base), base)
})

test('등록 폼을 닫으면 프리필 쿼리만 지우고 목록 필터는 유지한다', () => {
    const next = hotplaceQueryWithoutPrefill({
        city: 'TOKYO',
        category: 'MEDICAL',
        q: '약국',
        new: '1',
        prefillTitle: '긴자',
        prefillCity: 'TOKYO',
        prefillCategory: 'MEDICAL',
        prefillLat: '35.6',
        prefillLng: '139.7',
        prefillImage: 'https://example.com/a.jpg',
    })
    assert.deepEqual(next, { city: 'TOKYO', category: 'MEDICAL', q: '약국' })
})

test('핫플레이스 탭은 후기 수가 많은 순으로 정렬하고 동점은 원래 순서를 유지한다', () => {
    const list = [
        { id: 'a', name: 'A' },
        { id: 'b', name: 'B' },
        { id: 'c', name: 'C' },
        { id: 'd', name: 'D' },
    ]
    const counts = { a: 1, b: 5, c: 0, d: 5 }
    const sorted = sortByReviewCount(list, place => counts[place.id])
    assert.deepEqual(sorted.map(place => place.id), ['b', 'd', 'a', 'c'])
    assert.deepEqual(list.map(place => place.id), ['a', 'b', 'c', 'd'])
})

test('현장 후기 유형 필터에 핫플레이스 탭이 있고, 별도 핫플레이스 메뉴는 제거했다', () => {
    const reviews = read('src/views/ReviewsView.vue')
    const app = read('src/App.vue')

    assert.ok(reviews.includes("filter('type', 'hotplace')"))
    assert.ok(reviews.includes('핫플레이스'))
    assert.ok(reviews.includes('후기 많은 순'))
    assert.ok(reviews.includes('sortByReviewCount(filtered, reviewCount)'))
    assert.ok(reviews.includes('hotplace-rank'))
    assert.ok(!app.includes('to="/hotplaces"'))
})

test('목록·장소 상세에 핫플레이스 등록 진입점이 연결되어 있다', () => {
    const hotplaces = read('src/views/HotplacesView.vue')
    const detail = read('src/views/PlaceDetailView.vue')

    assert.ok(hotplaces.includes('@click="startCreate"'))
    assert.ok(hotplaces.includes('핫플레이스 등록'))
    assert.ok(hotplaces.includes('openPrefill'))
    assert.ok(hotplaces.includes('fieldsFromHotplaceQuery(route.query)'))
    assert.ok(hotplaces.includes('hotplacesApi.create(token, body)'))
    assert.ok(detail.includes('hotplaceQueryFromPlace(place.value, preset.value)'))
    assert.ok(detail.includes('핫플레이스로 등록'))
    assert.ok(detail.includes("path: '/hotplaces'"))
})
