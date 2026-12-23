import assert from 'node:assert/strict'
import test from 'node:test'
import { parseQuickSetup, quickSetupSteps, mergeTurn, nextQuestion, questionFor, describeTrip } from '../src/explore/quickSetup.js'

const catalog = {
    cityCatalog: { TOKYO: '도쿄', PARIS: '파리' },
    medicineCatalog: [
        { id: 'tirzepatide', name: '마운자로', terms: /마운자로|젭바운드/ },
        { id: 'insulin', name: '인슐린', terms: /인슐린/ },
    ],
    coolerCatalog: [
        { id: 'ice', name: '일반 아이스팩', terms: /아이스팩|일반 보냉/ },
    ],
}

const cities = { ...catalog, cityCatalog: { OSAKA: '오사카', BANGKOK: '방콕', PARIS: '파리' } }
const osaka = {
    city: 'OSAKA', cityLabel: '오사카', origin: '오사카 난바역', destination: '오사카성',
    stops: [], routeKnown: true, time: '11:00',
}

test('준비 방식 답변의 방콕은 오사카 동선을 바꾸지 않고 수령으로 처리한다', () => {
    const answer = '집에서 방콕좀 하다가 약을 받으러 갈거같은디'
    for (const ai of [{}, { city: null }, { city: 'BANGKOK', destination: '방콕', stops: ['방콕'] }]) {
        const patch = parseQuickSetup(answer, cities, ai)
        const result = mergeTurn(osaka, patch, answer)
        assert.deepEqual(result, { ...osaka, mode: 'PICKUP_RETURN', receivedAtStart: false, pickup: null })
        assert.match(nextQuestion(result), /경유지/)
    }
})

test('일상 표현과 실제 방콕 여행을 구분하고 명시적 변경만 동선을 초기화한다', () => {
    assert.equal(parseQuickSetup('집에서 방콕 좀 하다가', cities).city, null)
    assert.equal(parseQuickSetup('방콕 여행', cities).city, 'BANGKOK')
    assert.equal(parseQuickSetup('방콕에서 출발', cities).origin, '방콕')
    const answer = '파리에서 쓰던 약을 챙겨요'
    const result = mergeTurn(osaka, parseQuickSetup(answer, cities, { city: 'PARIS' }), answer)
    assert.equal(result.city, 'OSAKA')
    assert.equal(result.cityLabel, '오사카')
    assert.equal(result.destination, '오사카성')
    const change = '방콕으로 변경'
    const changed = mergeTurn(osaka, parseQuickSetup(change, cities), change)
    assert.equal(changed.city, 'BANGKOK')
    assert.equal(changed.destination, null)
    assert.equal(changed.routeKnown, false)
    for (const [text, expected] of [
        ['오사카 말고 방콕으로 갈래', 'BANGKOK'],
        ['방콕으로 바꾸지 마', 'OSAKA'],
        ['여행지는 방콕 말고 그대로', 'OSAKA'],
    ]) {
        assert.equal(mergeTurn(osaka, parseQuickSetup(text, cities, { city: 'BANGKOK' }), text).city, expected)
    }
})

test('전체 문장은 도시·약·수량·보냉 장비·모드를 모두 인식한다', () => {
    const result = parseQuickSetup('도쿄 가는데 마운자로 2개랑 일반 아이스팩 챙겨요', catalog)
    assert.equal(result.city, 'TOKYO')
    assert.equal(result.medicine, 'tirzepatide')
    assert.equal(result.quantity, 2)
    assert.equal(result.cooler, 'ice')
    assert.equal(result.mode, 'BRING_RETURN')
    assert.equal(quickSetupSteps(result).filter(item => !item.recognized).length, 0)
})

test('부분 문장은 인식한 조건만 남기고 필요한 질문을 찾는다', () => {
    const result = parseQuickSetup('파리에서 쓸 인슐린 3개를 가져가요', catalog)
    assert.equal(result.city, 'PARIS')
    assert.equal(result.medicine, 'insulin')
    assert.equal(result.quantity, 3)
    assert.equal(result.mode, 'BRING_RETURN')
    assert.equal(result.cooler, null)
    const missing = quickSetupSteps(result).filter(item => !item.recognized)
    assert.deepEqual(missing.map(item => item.label), ['보냉 장비'])
    assert.equal(missing[0].step, 4)
})

test('도시가 없으면 다른 기존 조건을 추정하지 않고 여행지 단계가 필요하다', () => {
    const result = parseQuickSetup('마운자로 2개', catalog)
    assert.equal(result.city, null)
    assert.equal(result.quantity, 2)
    assert.equal(quickSetupSteps(result)[0].step, 1)
})
test('출발지를 여행지로 오인하지 않고 경유 오타와 붙여 쓴 장비를 해석한다', () => {
    const input = '부산 출발 오사카 도착 아사쿠사 경우 오젬픽 2개 보냉팩일반'
    const options = {
        ...catalog, cityCatalog: { BUSAN: '부산', OSAKA: '오사카' },
        medicineCatalog: [{ id: 'semaglutide', terms: /오젬픽/ }],
    }
    for (const ai of [{}, { city: 'BUSAN', stops: ['아사쿠사'] }]) {
        const result = parseQuickSetup(input, options, ai)
        assert.equal(result.origin, '부산')
        assert.equal(result.destination, '오사카')
        assert.equal(result.city, 'OSAKA')
        assert.deepEqual(result.stops, ['아사쿠사'])
        assert.equal(result.medicine, 'semaglutide')
        assert.equal(result.cooler, 'ice')
        assert.equal(result.quantity, 2)
        assert.equal(result.opened, null)
        assert.equal(result.mode, null)
    }
})

test('모델에서 추출한 시각과 한글 수량, 미개봉 상태를 보존한다', () => {
    const result = parseQuickSetup('파리 오전 열 시 미개봉 인슐린 두 개', catalog,
        { quantity: 2, time: '10:00', opened: false })
    assert.equal(result.quantity, 2)
    assert.equal(result.time, '10:00')
    assert.equal(result.opened, false)
})

test('단답을 누적하고 미개봉과 수량 수정을 보존한다', () => {
    const turn = (p, text, ai) => mergeTurn(p, parseQuickSetup(text, catalog, ai), text)
    let p = turn(null, '미개봉 마운자로 3개 지참')
    assert.match(nextQuestion(p), /도시/)
    p = turn(p, '도쿄')
    p = turn(p, '도쿄역', { origin: '도쿄역' })
    p = turn(p, '하네다공항', { destination: '하네다공항' })
    assert.match(nextQuestion(p), /들를/)
    p = turn(p, '직행')
    p = turn(p, '09:30 일반 아이스팩')
    p = turn(p, '3개 말고 2개', { quantity: 2 })
    assert.equal(nextQuestion(p), '')
    assert.equal(p.opened, false)
    assert.match(describeTrip(p), /미개봉 마운자로 2개/)
    assert.match(describeTrip(p), /경유 없이/)
    p = turn(p, '파리로 변경')
    assert.equal(p.origin, null)
    assert.equal(p.routeKnown, false)
})

test('현지 수령은 경유지가 필요하고 두 곳 이상이면 수령지를 묻는다', () => {
    const p = { city: 'TOKYO', origin: 'A', destination: 'B', time: '10:00', mode: 'PICKUP_RETURN' }
    const direct = mergeTurn(p, { stops: [] }, '직행')
    assert.match(nextQuestion(direct), /받을 경유지/)
    const single = mergeTurn(direct, { stops: ['약국'] }, '약국')
    assert.equal(single.pickup, '약국')
    const multiple = mergeTurn(direct, { stops: ['약국', '공원'] }, '약국, 공원')
    assert.match(nextQuestion(multiple), /어느 경유지/)
})

test('집과 숙소, 도착 시각의 시를 검색 장소로 되살리지 않는다', () => {
    for (const ai of [{}, { origin: '집', stops: ['숙소'], destination: '시' },
        { origin: null, stops: [], destination: null, time: null }]) {
        const result = parseQuickSetup('도쿄 여행 집에서 숙소까지 오전 11시 도착', catalog, ai)
        assert.equal(result.origin, null)
        assert.equal(result.destination, null)
        assert.deepEqual(result.stops, [])
        assert.equal(result.time, null)
        assert.match(nextQuestion(result), /출발지/)
    }
})
test('모델이 보류한 출발 시각은 추정하지 않고 규칙 대체 시에는 오후와 반을 해석한다', () => {
    const text = '부산역에서 오후 2시 반 출발'
    assert.equal(parseQuickSetup(text, catalog, { time: null }).time, null)
    assert.equal(parseQuickSetup(text, catalog).time, '14:30')
})


test('빠른 답변처럼 stops가 없는 부분 패치도 병합한다', () => {
    const result = mergeTurn({ city: 'TOKYO', stops: [], routeKnown: false }, { time: '11:00' }, '11:00')
    assert.equal(result.time, '11:00')
    assert.deepEqual(result.stops, [])
    assert.match(questionFor('time'), /몇 시/)
})
