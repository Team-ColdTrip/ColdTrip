import assert from 'node:assert/strict'
import test from 'node:test'
import { parseQuickSetup, quickSetupSteps } from '../src/explore/quickSetup.js'

const catalog = {
    cityCatalog: { TOKYO: '도쿄', PARIS: '파리' },
    medicineCatalog: [
        { id: 'tirzepatide', name: '마운자로', terms: /마운자로|젭바운드/ },
        { id: 'insulin', name: '인슐린', terms: /인슐린/ },
    ],
    coolerCatalog: [
        { id: 'ice', name: '일반 아이스팩', terms: /아이스팩|일반 볼냉/ },
    ],
}

test('전체 문장은 도시·약·수량·볼냉 장비·모드를 모두 인식한다', () => {
    const result = parseQuickSetup('도쿄 가는데 마운자로 2개랑 일반 아이스팩 챙겨요', catalog)
    assert.equal(result.city, 'TOKYO')
    assert.equal(result.medicine, 'tirzepatide')
    assert.equal(result.quantity, 2)
    assert.equal(result.cooler, 'ice')
    assert.equal(result.mode, 'BRING_RETURN')
    assert.equal(quickSetupSteps(result).filter(item => !item.recognized).length, 0)
})

test('부분 문장은 인식한 조걸만 남기고 필요한 질문을 찾는다', () => {
    const result = parseQuickSetup('파리에서 쓸 인슐린 3개를 가져가요', catalog)
    assert.equal(result.city, 'PARIS')
    assert.equal(result.medicine, 'insulin')
    assert.equal(result.quantity, 3)
    assert.equal(result.mode, 'BRING_RETURN')
    assert.equal(result.cooler, null)
    const missing = quickSetupSteps(result).filter(item => !item.recognized)
    assert.deepEqual(missing.map(item => item.label), ['볼냉 장비'])
    assert.equal(missing[0].step, 4)
})

test('도시가 없으면 다른 기존 조건을 추정하지 않고 여행지 단계가 필요하다', () => {
    const result = parseQuickSetup('마운자로 2개', catalog)
    assert.equal(result.city, null)
    assert.equal(result.quantity, 2)
    assert.equal(quickSetupSteps(result)[0].step, 1)
})