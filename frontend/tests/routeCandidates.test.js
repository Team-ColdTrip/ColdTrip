import assert from 'node:assert/strict'
import test from 'node:test'
import { displayPlaceAddress, displayPlaceTitle, rankPlaces, findRoutePlaces, verifiedPlaces } from '../src/explore/routeCandidates.js'

const station = { title: '하카타 역', lat: 33.59, lng: 130.42 }

test('멀리 떨어진 동명 장소와 다른 도시는 자동 확정하지 않는다', () => {
    assert.equal(rankPlaces('하카타역', 'FUKUOKA', [station, { ...station, lat: 33.591 }]).selected, station)
    assert.equal(rankPlaces('하카타역', 'FUKUOKA', [station, { ...station, lat: 33.68 }]).selected, null)
    assert.equal(rankPlaces('하카타역', 'TOKYO', [station]).selected, null)
    assert.equal(rankPlaces('하카타역', 'FUKUOKA', [{ ...station, title: '하카타역 홍보관' }]).selected, null)
})

test('중복 검색을 합치고 직접 선택한 곳은 늦은 응답이 바꾸지 않는다', async () => {
    const rows = [{ name: '하카타역' }, { name: '하카타역' }]
    let calls = 0
    const manual = { ...station, title: '직접 선택' }
    await findRoutePlaces(rows, 'FUKUOKA', [], async (_, signal, append) => {
        calls++
        rows[0].place = manual
        append([station])
    }, { aborted: false })
    assert.equal(rows[0].place, manual)
    assert.equal(rows[1].place.title, station.title)
    assert.equal(calls, 1)
})

test('일반 명사 및 시간 조각은 검색하지 않고 다른 도시의 상호도 노출하지 않는다', async () => {
    const rows = ['시', '오전 11시', '우리 집', '숙소', '집', '호텔'].map(name => ({ name }))
    let calls = 0
    await findRoutePlaces(rows, 'OSAKA', [], async () => { calls++ }, { aborted: false })
    assert.equal(calls, 0)
    assert.deepEqual(rankPlaces('하카타역', 'OSAKA', [station]).candidates, [])
    assert.equal(rankPlaces('오사카 호텔', 'OSAKA', [{ title: '오사카 호텔', lat: 34.69, lng: 135.5 }]).selected.title, '오사카 호텔')
})

test('오사카성의 중복 표기와 MIL 병원의 이름·주소를 구별한다', () => {
    const castle = { title: '오사카성;오사카 성', lat: 34.687, lng: 135.526 }
    assert.equal(rankPlaces('오사카성', 'OSAKA', [castle]).selected, castle)
    for (const query of ['밀 클리닉', 'MIL CLINIC OSAKA', 'MIL클리닉', '大阪府大阪市中央区西心斎橋1-5-27']) {
        assert.equal(verifiedPlaces(query, 'OSAKA')[0].title, 'MIL CLINIC OSAKA')
        assert.deepEqual(verifiedPlaces(query, 'TOKYO'), [])
    }
})

test('도시를 붙인 역 이름은 도시 범위를 유지하며 짧은 이름으로 다시 찾는다', async () => {
    const rows = [{ name: '오사카 난바역' }]
    const search = async (name, signal, add) => {
        if (name === '난바역') add([{ title: name, lat: 34.66, lng: 135.50 }])
    }
    await findRoutePlaces(rows, 'OSAKA', [], search, { aborted: false })
    assert.equal(rows[0].place.title, '난바역')
})

test('표시 제목과 주소에서 OSM 중복 세미콜론 표기를 정리한다', () => {
    assert.equal(displayPlaceTitle('오사카성;오사카 성'), '오사카성')
    assert.equal(displayPlaceTitle('난바역；Namba'), '난바역')
    assert.equal(displayPlaceTitle('MIL CLINIC OSAKA'), 'MIL CLINIC OSAKA')
    assert.equal(displayPlaceTitle(''), '')
    assert.equal(displayPlaceAddress('오사카성;오사카 성, 1, 中央区, 오사카시, 大阪城 540-0002, 일본'), '오사카성, 1, 中央区, 오사카시, 大阪城 540-0002, 일본')
    assert.equal(displayPlaceAddress(''), '')
})

test('도시 이름을 붙인 검색어도 한국어 제목과 맞춘다', () => {
    const namba = { title: '난바', lat: 34.6657, lng: 135.501, source: 'GOOGLE_PLACES' }
    assert.equal(rankPlaces('오사카 난바', 'OSAKA', [namba]).selected, namba)
    assert.equal(rankPlaces('오사카 난바', 'OSAKA', [{ ...namba, title: '난바역' }]).selected, null)
})

test('동선 장소 검색은 도시 코드를 함께 넘긴다', async () => {
    const rows = [{ name: '난바' }]
    let received
    await findRoutePlaces(rows, 'OSAKA', [], async (name, signal, add, contentType, center, city) => {
        received = city
        add([{ title: '난바', lat: 34.6657, lng: 135.501 }])
    }, { aborted: false })
    assert.equal(received, 'OSAKA')
    assert.equal(rows[0].place.title, '난바')
})

test('역 이름 검색은 역을 뗀 제목도 같은 곳으로 보고, 정확 일치가 있으면 그쪽을 고른다', () => {
    const namba = { title: '난바', lat: 34.6657, lng: 135.501, source: 'GOOGLE_PLACES' }
    assert.equal(rankPlaces('난바역', 'OSAKA', [namba]).selected, namba)
    const station = { title: '부산역', lat: 35.115, lng: 129.041 }
    const city = { title: '부산', lat: 35.1796, lng: 129.0756 }
    assert.equal(rankPlaces('부산역', 'BUSAN', [station, city]).selected, station)
})
