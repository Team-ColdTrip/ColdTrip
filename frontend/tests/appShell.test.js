import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { test } from 'node:test'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const app = fs.readFileSync(path.join(root, 'src/App.vue'), 'utf8')
const css = fs.readFileSync(path.join(root, 'src/auth/auth.css'), 'utf8')

test('로그인 후 공통 내비게이션과 모바일 메뉴를 제공한다', () => {
    assert.ok(!app.includes('to="/simulator"'))
    assert.ok(!app.includes('안전 리포트'))
    assert.ok(app.includes('to="/my-trips"'))
    assert.ok(app.includes('menu-toggle'))
    assert.ok(app.includes('aria-expanded'))
    assert.ok(app.includes('site-footer'))
    assert.ok(app.includes('account-name-loading'))
    assert.ok(!app.includes('profile-label'))
})

test('모바일 메뉴와 푸터는 같은 콘텐츠 폭을 사용한다', () => {
    assert.ok(css.includes('@media (max-width: 960px)'))
    assert.ok(css.includes('.site-nav.is-open'))
    assert.ok(css.includes('max-width: 72rem'))
})

