import assert from 'node:assert/strict'
import test from 'node:test'
import { displayReviewSummary } from '../src/explore/reviewSummary.js'

test('장소 후기 AI 요약은 100자 미만으로 표시하고 길면 말줄임표를 붙인다', () => {
    const short = '가'.repeat(99)
    const long = '가'.repeat(100)

    assert.equal(displayReviewSummary(short), short)
    assert.equal(displayReviewSummary(long), `${'가'.repeat(96)}...`)
    assert.equal(displayReviewSummary(long).length, 99)
    assert.equal(displayReviewSummary(null), '')
})
