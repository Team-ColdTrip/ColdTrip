import assert from 'node:assert/strict'
import test from 'node:test'
import { photoThumbnail, safeHttpUrl } from '../src/explore/placePhoto.js'

test('reads the thumbnail url from photo objects and legacy string photos', () => {
    assert.equal(photoThumbnail({ url: 'https://thumb.wikimedia.org/wikipedia/commons/eiffel.jpg' }),
        'https://thumb.wikimedia.org/wikipedia/commons/eiffel.jpg')
    assert.equal(photoThumbnail('https://tong.visitkorea.or.kr/photo.jpg'), 'https://tong.visitkorea.or.kr/photo.jpg')
    assert.equal(photoThumbnail('/assets/places/airport.jpg'), '/assets/places/airport.jpg')
})

test('rejects photos without a safe http(s) or local url', () => {
    assert.equal(photoThumbnail('javascript:alert(1)'), null)
    assert.equal(photoThumbnail({ url: 'data:text/html,hi' }), null)
    assert.equal(safeHttpUrl('//evil.example/photo.jpg'), null)
    assert.equal(photoThumbnail(null), null)
    assert.equal(photoThumbnail({}), null)
})
