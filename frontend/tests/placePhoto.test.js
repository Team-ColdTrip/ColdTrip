import assert from 'node:assert/strict'
import test from 'node:test'
import { photoAttribution, photoThumbnail, safeHttpUrl } from '../src/explore/placePhoto.js'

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

test('builds a visible attribution model with safe source and license links', () => {
    assert.deepEqual(photoAttribution({
        url: 'https://upload.wikimedia.org/tower.jpg',
        source: 'WIKIPEDIA',
        filePage: 'https://commons.wikimedia.org/wiki/File:Tower.jpg',
        artist: ' Photographer ',
        license: 'CC BY-SA 4.0',
        licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0/',
    }), {
        source: '위키백과',
        author: 'Photographer',
        license: 'CC BY-SA 4.0',
        sourceUrl: 'https://commons.wikimedia.org/wiki/File:Tower.jpg',
        licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0/',
    })
    assert.deepEqual(photoAttribution({
        source: 'TOUR_API',
        license: '공공누리 제1유형(출처표시)',
    }), {
        source: '한국관광공사',
        author: null,
        license: '공공누리 제1유형(출처표시)',
        sourceUrl: null,
        licenseUrl: null,
    })
})

test('drops unsafe attribution links while retaining plain credit text', () => {
    assert.deepEqual(photoAttribution({
        source: 'WIKIPEDIA',
        filePage: 'javascript:alert(1)',
        artist: 'Author',
        license: 'CC BY 4.0',
        licenseUrl: '//evil.example/license',
    }), {
        source: '위키백과',
        author: 'Author',
        license: 'CC BY 4.0',
        sourceUrl: null,
        licenseUrl: null,
    })
    assert.equal(photoAttribution('https://upload.wikimedia.org/tower.jpg'), null)
    assert.equal(photoAttribution({ url: 'https://upload.wikimedia.org/tower.jpg' }), null)
})
