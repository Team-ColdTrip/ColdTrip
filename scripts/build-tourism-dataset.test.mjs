import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
    CITIES, buildQualityReport, candidateRejectionReason, descriptionText, isTextCandidate,
    locateCandidates, rankCandidates, shortlistCandidates, validateDataset,
} from './build-tourism-dataset.mjs'

const city = CITIES.find((item) => item.code === 'BUSAN')

function claim(value) {
    return [{ mainsnak: { datavalue: { value } } }]
}

function entity({ descriptions = {}, labels = {}, coord = null, photo = null, links = 0 } = {}) {
    return {
        descriptions: Object.fromEntries(Object.entries(descriptions).map(([code, value]) => [code, { value }])),
        labels: Object.fromEntries(Object.entries(labels).map(([code, value]) => [code, { value }])),
        claims: {
            ...(coord ? { P625: claim(coord) } : {}),
            ...(photo ? { P18: claim(photo) } : {}),
        },
        sitelinks: Object.fromEntries(Array.from({ length: links }, (_, index) => ['site' + index, {}])),
    }
}

test('현지어 설명과 행정구역 이름이 있는 정상 시설을 후보로 남긴다', () => {
    const japaneseHotel = entity({
        descriptions: { ja: '도쿄 미나토구의 호텔' },
        labels: { ja: '東京ベイホテル' },
    })
    const koreanStay = entity({ descriptions: { ko: '부산 해운대구의 숙소' }, labels: { ko: '해운대 숙소' } })
    const englishHotel = entity({ descriptions: { en: 'hotel in Minato ward' }, labels: { en: 'Bay Hotel' } })

    assert.equal(descriptionText(japaneseHotel, 'ja').includes('호텔'), true)
    assert.equal(isTextCandidate(japaneseHotel, 'hotel', 'ja'), true)
    assert.equal(isTextCandidate(koreanStay, 'hotel', 'ko'), true)
    assert.equal(isTextCandidate(englishHotel, 'hotel', 'en'), true)
    assert.equal(candidateRejectionReason(japaneseHotel, 'medical', 'ja'), 'type-mismatch')
})

test('설명으로 먼저 고른 뒤 좌표와 거리로 검증한다', () => {
    const descriptions = new Map([
        ['Q-hotel', entity({ descriptions: { ko: '부산의 호텔' }, labels: { ko: '호텔' } })],
        ['Q-no-coord', entity({ descriptions: { ko: '부산의 약국' }, labels: { ko: '약국' } })],
        ['Q-far', entity({ descriptions: { ko: '부산의 숙소' }, labels: { ko: '숙소' } })],
    ])
    const rejected = []
    const shortlisted = shortlistCandidates([city], new Map([[city.code, new Set(descriptions.keys())]]), descriptions, rejected)
    assert.equal(shortlisted.get(city.code).hotel.has('Q-hotel'), true)
    assert.equal(shortlisted.get(city.code).medical.has('Q-no-coord'), true)
    assert.equal(shortlisted.get(city.code).hotel.has('Q-far'), true)
    assert.equal(rejected.some((row) => row.reason === 'missing-entity'), false)

    const entities = new Map([
        ['Q-hotel', entity({ coord: { latitude: city.center[0], longitude: city.center[1] } })],
        ['Q-no-coord', entity({})],
        ['Q-far', entity({ coord: { latitude: 0, longitude: 0 } })],
    ])
    const located = locateCandidates([city], shortlisted, entities, rejected)
    assert.equal(located.get(city.code).hotel.has('Q-hotel'), true)
    assert.equal(located.get(city.code).medical.has('Q-no-coord'), false)
    assert.equal(located.get(city.code).hotel.has('Q-far'), false)
    assert.ok(rejected.some((row) => row.wikidataId === 'Q-no-coord' && row.reason === 'missing-coordinates'))
    assert.ok(rejected.some((row) => row.wikidataId === 'Q-far' && row.reason === 'outside-radius'))
})

test('사진이 있는 후보를 우선하고 도시 밖 좌표는 제외한다', () => {
    const entities = new Map([
        ['Q-photo', entity({ coord: { latitude: city.center[0], longitude: city.center[1] }, photo: 'Photo.jpg', links: 0 })],
        ['Q-many-links', entity({ coord: { latitude: city.center[0], longitude: city.center[1] }, links: 5 })],
        ['Q-outside', entity({ coord: { latitude: 0, longitude: 0 }, photo: 'Far.jpg', links: 99 })],
    ])
    const ranked = rankCandidates(city, ['Q-many-links', 'Q-photo', 'Q-outside'], entities, new Map([['Photo.jpg', { license: 'CC BY' }]]))

    assert.deepEqual(ranked.map((item) => item.id), ['Q-photo', 'Q-many-links'])
    assert.equal(ranked[0].photo.license, 'CC BY')
})

test('기존보다 줄거나 시연 도시 숙소가 없으면 정상본 교체를 보류한다', () => {
    const candidate = {
        cities: { BUSAN: {}, TOKYO: {} },
        places: [
            { id: 'BUSAN-1', cityCode: 'BUSAN', kind: 'AIRPORT', lat: 35.1, lng: 129.0 },
            { id: 'TOKYO-1', cityCode: 'TOKYO', kind: 'AIRPORT', lat: 35.5, lng: 139.7 },
        ],
    }
    const failures = validateDataset(candidate, { places: [{}, {}, {}] })
    assert.ok(failures.some((line) => line.includes('줄었습니다')))
    assert.ok(failures.some((line) => line.includes('BUSAN 숙소')))
    assert.ok(failures.some((line) => line.includes('TOKYO 숙소')))
})

test('품질표에 유형 수, 사진 권리, 출처와 재현 명령을 남긴다', () => {
    const dataset = {
        meta: { generatedAt: '2026-12-22' },
        cities: { BUSAN: { officialSources: [{ name: 'Visit Busan', url: 'https://www.visitbusan.net/', kind: '공식 포털' }] } },
        places: [
            { id: 'BUSAN-1', cityCode: 'BUSAN', kind: 'AIRPORT', lat: 35.1, lng: 129.0, image: { sourceUrl: 'https://commons.wikimedia.org/wiki/File:A', author: 'A', license: 'CC BY' } },
            { id: 'BUSAN-2', cityCode: 'BUSAN', kind: 'STAY', lat: 35.2, lng: 129.1, image: null },
        ],
    }
    const report = buildQualityReport(dataset, { places: [{}, {}] }, [{ cityCode: 'BUSAN', wikidataId: 'Q1', kind: 'STAY', reason: 'outside-radius' }])

    assert.match(report, /총 레코드: 2건/)
    assert.match(report, /사진 권리 확인: 1건/)
    assert.match(report, /outside-radius: 1건/)
    assert.match(report, /https:\/\/www\.visitbusan\.net\//)
    assert.match(report, /node scripts\/build-tourism-dataset\.mjs/)
})
