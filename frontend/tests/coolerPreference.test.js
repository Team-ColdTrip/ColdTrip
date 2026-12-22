import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import test from 'node:test'
import {
    DEFAULT_COOLER,
    coolerStorageKey,
    readCoolerPreference,
    saveCoolerPreference,
} from '../src/explore/coolerPreference.js'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const read = file => fs.readFileSync(path.join(root, file), 'utf8')

function memoryStorage() {
    const values = new Map()
    return {
        getItem: key => values.get(key) ?? null,
        setItem: (key, value) => values.set(key, String(value)),
        removeItem: key => values.delete(key),
    }
}

test('기본 보냉 키트를 이메일별로 저장하고 읽는다', () => {
    const storage = memoryStorage()
    assert.equal(readCoolerPreference('traveler@coldtrip.kr', storage), DEFAULT_COOLER)
    assert.equal(saveCoolerPreference('traveler@coldtrip.kr', 'medical', storage), true)
    assert.equal(readCoolerPreference('traveler@coldtrip.kr', storage), 'medical')
    assert.equal(readCoolerPreference(' Traveler@ColdTrip.kr ', storage), 'medical')
    assert.equal(readCoolerPreference('other@coldtrip.kr', storage), DEFAULT_COOLER)
    assert.equal(coolerStorageKey(' Traveler@ColdTrip.kr '), 'coldtrip.cooler.traveler@coldtrip.kr')
})

test('저장값이 없거나 잘못되면 기본값 ice를 사용하고, 잘못된 id는 저장하지 않는다', () => {
    const storage = memoryStorage()
    storage.setItem('coldtrip.cooler.broken@coldtrip.kr', 'unknown')
    assert.equal(readCoolerPreference('broken@coldtrip.kr', storage), DEFAULT_COOLER)
    assert.equal(saveCoolerPreference('broken@coldtrip.kr', 'unknown', storage), false)
    assert.equal(readCoolerPreference('', storage), DEFAULT_COOLER)
    assert.equal(saveCoolerPreference('', 'medical', storage), false)
    assert.equal(readCoolerPreference('traveler@coldtrip.kr', null), DEFAULT_COOLER)
})

test('로그인·내 정보·여행 안전 체크 화면이 기본 보냉 키트 설정을 연결한다', () => {
    const authView = read('src/auth/EmailAuthView.vue')
    const accountView = read('src/auth/AccountView.vue')
    const exploreView = read('src/views/ExploreView.vue')
    const planStore = read('src/explore/useExplorePlan.js')

    assert.ok(authView.includes('saveCoolerPreference(credentials.email, cooler.value)'))
    assert.ok(authView.includes('readCoolerPreference(value)'))
    assert.ok(authView.includes('기본 보냉 키트'))
    assert.ok(accountView.includes('saveCoolerPreference(account.profile?.email, cooler.value)'))
    assert.ok(accountView.includes('readCoolerPreference(profile.email)'))
    assert.ok(accountView.includes('기본 보냉 키트'))
    assert.ok(exploreView.includes('draft.applyCoolerPreference(readCoolerPreference(email))'))
    assert.ok(planStore.includes('applyCoolerPreference(id)'))
    assert.ok(planStore.includes('coolerTouched'))
})
