#!/usr/bin/env node
import { mkdir, readFile, writeFile } from 'node:fs/promises'
import { dirname, resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const OUTPUT = resolve(ROOT, 'frontend/src/data/tourism-dataset.json')
const CANDIDATES_OUTPUT = resolve(ROOT, 'scripts/data/tourism-candidates.json')
const QUALITY_OUTPUT = resolve(ROOT, 'docs/data-quality.md')
const USER_AGENT = 'ColdTripDatasetBuilder/1.0 (educational project)'
const VERIFIED_AT = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul' }).format(new Date())
const API_DELAY_MS = 900

export const CITIES = [
    {
        code: 'TOKYO', country: '일본', localLanguage: 'ja', localWiki: 'ja', center: [35.6762, 139.6503], radiusKm: 10,
        airportQid: 'Q204853', heroQid: 'Q183536',
        officialSources: [
            { name: 'GO TOKYO', url: 'https://www.gotokyo.org/', kind: '도쿄도 공식 관광 포털' },
            { name: 'Tokyo Open Data Catalog', url: 'https://catalog.data.metro.tokyo.lg.jp/', kind: '도쿄도 공공데이터 포털' },
        ],
    },
    {
        code: 'OSAKA', country: '일본', localLanguage: 'ja', localWiki: 'ja', center: [34.6937, 135.5023], radiusKm: 10,
        airportQid: 'Q193682', heroQid: 'Q321242',
        officialSources: [
            { name: 'Osaka Info', url: 'https://osaka-info.jp/', kind: '오사카 관광 공식 안내' },
            { name: 'Osaka City Open Data', url: 'https://data.city.osaka.lg.jp/', kind: '오사카시 공공데이터 포털' },
        ],
    },
    {
        code: 'BANGKOK', country: '태국', localLanguage: 'th', localWiki: 'th', center: [13.7563, 100.5018], radiusKm: 10,
        airportQid: 'Q194316', heroQid: 'Q873769',
        officialSources: [
            { name: 'Amazing Thailand', url: 'https://www.tourismthailand.org/', kind: '태국 관광청 공식 포털' },
            { name: 'data.go.th', url: 'https://data.go.th/', kind: '태국 정부 공공데이터 포털' },
        ],
    },
    {
        code: 'PARIS', country: '프랑스', localLanguage: 'fr', localWiki: 'fr', center: [48.8566, 2.3522], radiusKm: 10,
        airportQid: 'Q46280', heroQid: 'Q243',
        officialSources: [
            { name: 'Paris je t’aime', url: 'https://parisjetaime.com/', kind: '파리 관광청 공식 포털' },
            { name: 'DATAtourisme', url: 'https://www.datatourisme.gouv.fr/', kind: '프랑스 관광 공개데이터 플랫폼' },
        ],
    },
    {
        code: 'BUSAN', country: '대한민국', localLanguage: 'ko', localWiki: 'ko', center: [35.1796, 129.0756], radiusKm: 10,
        airportQid: 'Q483223', heroQid: 'Q491203',
        officialSources: [
            { name: 'Visit Busan', url: 'https://www.visitbusan.net/', kind: '부산관광공사 공식 포털' },
            { name: '한국관광공사 TourAPI', url: 'https://api.visitkorea.or.kr/', kind: '한국관광공사 공개 API 안내' },
        ],
    },
    {
        code: 'FUKUOKA', country: '일본', localLanguage: 'ja', localWiki: 'ja', center: [33.5902, 130.4017], radiusKm: 10,
        airportQid: 'Q1137465', heroQid: 'Q847033',
        officialSources: [
            { name: 'Welcome to Fukuoka', url: 'https://www.welcome-fukuoka.or.jp/', kind: '후쿠오카 관광 공식 포털' },
            { name: 'Fukuoka City', url: 'https://www.city.fukuoka.lg.jp/', kind: '후쿠오카시 공식 포털' },
        ],
    },
]

const MATCHERS = {
    hotel: /hotel|hostel|guest house|guesthouse|ryokan|resort|숙소|호텔|旅館|ホテル|โรงแรม|hôtel|auberge/i,
    medical: /hospital|clinic|pharmacy|medical center|medical centre|병원|의원|약국|病院|クリニック|薬局|โรงพยาบาล|คลินิก|hôpital|clinique|pharmacie/i,
    attraction: /museum|park|temple|shrine|castle|tower|landmark|tourist attraction|historic|monument|garden|zoo|aquarium|observation|palace|cathedral|church|market|beach|관광|박물관|공원|사원|성|타워|유적|미술관|博物館|公園|寺|城|塔|観光|พิพิธภัณฑ์|สวน|วัด|พระราชวัง|tourist|musée|parc|château|monument|jardin|jardin|église|cathédrale|marché|plage/i,
}
export const EXCLUDE = /former|closed|demolished|destroyed|disused|defunct|film|video game|album|song|company|airline|railway station|metro station|university|college|school|폐업|철거|해체|대학교|학교/i

const sleep = (ms) => new Promise((resolvePromise) => setTimeout(resolvePromise, ms))

function qidOf(url = '') {
    return url.split('/').pop()
}

function stripHtml(value = '') {
    return String(value)
        .replace(/<[^>]*>/g, ' ')
        .replace(/&amp;/g, '&')
        .replace(/&quot;/g, '"')
        .replace(/&#0?39;|&apos;/g, "'")
        .replace(/&lt;/g, '<')
        .replace(/&gt;/g, '>')
        .replace(/&#(\d+);/g, (_, number) => String.fromCodePoint(Number(number)))
        .replace(/\s+/g, ' ')
        .trim()
}

async function jsonFetch(url, options = {}) {
    for (let attempt = 0; attempt < 2; attempt += 1) {
        let response
        try {
            response = await fetch(url, {
                ...options,
                signal: AbortSignal.timeout(15_000),
                headers: { 'User-Agent': USER_AGENT, Accept: 'application/json', ...(options.headers || {}) },
            })
        } catch (error) {
            if (attempt === 1) throw new Error(`공급자 응답 시간 초과: ${url}`)
            await sleep(1500)
            continue
        }
        if (response.ok) {
            const payload = await response.json()
            if (payload.error) throw new Error(`${payload.error.code}: ${payload.error.info}`)
            return payload
        }
        if (response.status === 429) {
            throw new Error(`429 요청 한도 초과로 공급자 조회를 중지합니다: ${url}`)
        }
        if (![502, 503, 504].includes(response.status) || attempt === 1) {
            throw new Error(`${response.status} ${response.statusText}: ${url}`)
        }
        await sleep(1500 * (attempt + 1))
    }
    throw new Error(`Request failed: ${url}`)
}

async function geosearch(city, wiki) {
    const [lat, lng] = city.center
    const url = `https://${wiki}.wikipedia.org/w/api.php?action=query&format=json&origin=*`
        + '&generator=geosearch'
        + `&ggscoord=${lat}%7C${lng}`
        + `&ggsradius=${city.radiusKm * 1000}`
        + '&ggslimit=300&ggsnamespace=0'
        + '&prop=pageprops&ppprop=wikibase_item'
    const payload = await jsonFetch(url)
    return Object.values(payload.query?.pages || {})
        .map((page) => page?.pageprops?.wikibase_item)
        .filter(Boolean)
}

async function fetchEntities(ids, props = 'labels|descriptions') {
    const result = new Map()
    const unique = [...new Set(ids.filter(Boolean))]
    for (let index = 0; index < unique.length; index += 50) {
        const chunk = unique.slice(index, index + 50)
        const url = 'https://www.wikidata.org/w/api.php?action=wbgetentities&format=json&origin=*'
            + `&props=${encodeURIComponent(props)}&languages=ko|en|ja|th|fr&ids=${encodeURIComponent(chunk.join('|'))}`
        const payload = await jsonFetch(url)
        for (const [id, entity] of Object.entries(payload.entities || {})) result.set(id, entity)
        await sleep(API_DELAY_MS)
    }
    return result
}

async function fetchLabels(ids) {
    const result = new Map()
    const unique = [...new Set(ids.filter(Boolean))]
    for (let index = 0; index < unique.length; index += 50) {
        const chunk = unique.slice(index, index + 50)
        const url = 'https://www.wikidata.org/w/api.php?action=wbgetentities&format=json&origin=*'
            + '&props=labels&languages=ko|en|ja|th|fr&ids=' + encodeURIComponent(chunk.join('|'))
        const payload = await jsonFetch(url)
        for (const [id, entity] of Object.entries(payload.entities || {})) result.set(id, entity?.labels || {})
        await sleep(API_DELAY_MS)
    }
    return result
}

function claimValues(entity, property) {
    return (entity?.claims?.[property] || [])
        .map((claim) => claim?.mainsnak?.datavalue?.value)
        .filter((value) => value !== undefined && value !== null)
}

function claimIds(entity, property) {
    return claimValues(entity, property).map((value) => value?.id).filter(Boolean)
}

function claimUrls(entity, property) {
    return claimValues(entity, property).filter((value) => typeof value === 'string' && /^https?:\/\//.test(value))
}

function coordinatesOf(entity) {
    const value = claimValues(entity, 'P625')[0]
    if (!value || !Number.isFinite(value.latitude) || !Number.isFinite(value.longitude)) return null
    return { lat: value.latitude, lng: value.longitude }
}

function distanceKm(left, right) {
    const toRad = (degrees) => degrees * Math.PI / 180
    const dLat = toRad(right.lat - left.lat)
    const dLng = toRad(right.lng - left.lng)
    const a = Math.sin(dLat / 2) ** 2
        + Math.cos(toRad(left.lat)) * Math.cos(toRad(right.lat)) * Math.sin(dLng / 2) ** 2
    return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}

async function fetchCommonsMetadata(fileNames) {
    const unique = [...new Set(fileNames.filter(Boolean))]
    const result = new Map()
    for (let index = 0; index < unique.length; index += 50) {
        const chunk = unique.slice(index, index + 50)
        const titles = chunk.map((name) => 'File:' + name).join('|')
        const url = 'https://commons.wikimedia.org/w/api.php?action=query&format=json&origin=*'
            + '&prop=imageinfo&iiprop=url|extmetadata&iiurlwidth=960&titles=' + encodeURIComponent(titles)
        const payload = await jsonFetch(url)
        const normalized = new Map((payload.query?.normalized || []).map((row) => [row.from, row.to]))
        const pages = new Map(Object.values(payload.query?.pages || {}).map((page) => [page.title, page]))
        for (const name of chunk) {
            const requested = 'File:' + name
            const page = pages.get(normalized.get(requested) || requested)
            const info = page?.imageinfo?.[0]
            if (!info) continue
            const meta = info.extmetadata || {}
            const license = stripHtml(meta.LicenseShortName?.value || '')
            if (!license) continue
            result.set(name, {
                url: info.thumburl || info.url,
                sourceUrl: info.descriptionurl,
                author: stripHtml(meta.Artist?.value || meta.Credit?.value || 'Wikimedia Commons contributor').slice(0, 160),
                license,
                licenseUrl: stripHtml(meta.LicenseUrl?.value || ''),
            })
        }
        await sleep(API_DELAY_MS)
    }
    return result
}

function labelsFor(entity, language) {
    const labels = entity?.labels || {}
    const localName = labels[language]?.value || labels.en?.value || labels.ko?.value || ''
    const nameKo = labels.ko?.value || ''
    const nameEn = labels.en?.value || ''
    return { localName, nameKo, nameEn, title: nameKo || nameEn || localName }
}

export function descriptionText(entity, language = 'en') {
    const values = [language, 'en', 'ko']
        .flatMap((code) => [entity?.descriptions?.[code]?.value, entity?.labels?.[code]?.value])
        .filter(Boolean)
    return [...new Set(values)].join(' ')
}

export function candidateRejectionReason(entity, type, language = 'en') {
    if (!entity) return 'missing-entity'
    const text = descriptionText(entity, language)
    if (!text) return 'missing-description-or-label'
    if (EXCLUDE.test(text)) return 'excluded-term'
    if (!MATCHERS[type]?.test(text)) return 'type-mismatch'
    return null
}

export function isTextCandidate(entity, type, language = 'en') {
    return candidateRejectionReason(entity, type, language) === null
}

export function isLocatedCandidate(entity, city, { forced = false } = {}) {
    const coord = coordinatesOf(entity)
    if (!coord) return false
    if (forced) return true
    return distanceKm({ lat: city.center[0], lng: city.center[1] }, coord) <= city.radiusKm + 1
}

export function shortlistCandidates(cities, candidateIds, descriptions, rejected = []) {
    const shortlisted = new Map()
    for (const city of cities) {
        const forced = new Set([city.airportQid, city.heroQid])
        const grouped = {
            attraction: new Set([city.heroQid]), hotel: new Set(), medical: new Set(),
            airport: new Set([city.airportQid]),
        }
        for (const id of candidateIds.get(city.code) || []) {
            if (forced.has(id)) continue
            const entity = descriptions.get(id)
            if (!entity) {
                rejected.push({ cityCode: city.code, wikidataId: id, kind: 'ANY', reason: 'missing-entity' })
                continue
            }
            let matched = false
            let firstReason = null
            for (const type of ['attraction', 'hotel', 'medical']) {
                const reason = candidateRejectionReason(entity, type, city.localLanguage)
                if (!reason) {
                    grouped[type].add(id)
                    matched = true
                } else if (!firstReason) {
                    firstReason = reason
                }
            }
            if (!matched) {
                rejected.push({
                    cityCode: city.code, wikidataId: id, kind: 'ANY',
                    reason: firstReason === 'excluded-term' ? 'excluded-term' : firstReason || 'type-mismatch',
                })
            }
        }
        shortlisted.set(city.code, grouped)
    }
    return shortlisted
}

export function locateCandidates(cities, shortlisted, entities, rejected = []) {
    const located = new Map()
    for (const city of cities) {
        const groups = shortlisted.get(city.code)
        const forced = new Set([city.airportQid, city.heroQid])
        const filter = (ids, kind) => {
            const result = new Set()
            for (const id of ids) {
                const entity = entities.get(id)
                const coord = coordinatesOf(entity)
                const reason = !entity ? 'missing-entity'
                    : !coord ? 'missing-coordinates'
                        : !forced.has(id) && !isLocatedCandidate(entity, city) ? 'outside-radius'
                            : null
                if (reason) {
                    if (!forced.has(id)) rejected.push({ cityCode: city.code, wikidataId: id, kind, reason })
                    continue
                }
                result.add(id)
            }
            return result
        }
        located.set(city.code, {
            attraction: filter(groups.attraction, 'OUTDOOR'),
            hotel: filter(groups.hotel, 'STAY'),
            medical: filter(groups.medical, 'MEDICAL'),
            airport: filter(groups.airport, 'AIRPORT'),
        })
    }
    return located
}

export function rankCandidates(city, ids, entities, images) {
    const forced = new Set([city.airportQid, city.heroQid])
    return [...ids]
        .map((id) => {
            const entity = entities.get(id)
            const photo = images.get(claimValues(entity, 'P18')[0]) || null
            return { id, entity, photo }
        })
        .filter((item) => item.entity && isLocatedCandidate(item.entity, city, { forced: forced.has(item.id) }))
        .sort((left, right) => {
            const photoDelta = Number(Boolean(right.photo)) - Number(Boolean(left.photo))
            if (photoDelta) return photoDelta
            const linksDelta = Object.keys(right.entity.sitelinks || {}).length - Object.keys(left.entity.sitelinks || {}).length
            return linksDelta || left.id.localeCompare(right.id)
        })
}

function makePlace(city, id, kind, entity, districtLabels) {
    const labels = labelsFor(entity, city.localLanguage)
    const coord = coordinatesOf(entity)
    const districtId = claimIds(entity, 'P131')[0]
    const district = districtLabels.get(districtId) || {}
    const address = district.ko?.value || district[city.localLanguage]?.value || district.en?.value || city.country
    const imageFile = claimValues(entity, 'P18')[0]
    const image = typeof imageFile === 'string' ? imageMap.get(imageFile) || null : null
    return {
        id: `${city.code}-${id}`,
        cityCode: city.code,
        kind,
        title: labels.title,
        localName: labels.localName,
        nameKo: labels.nameKo || null,
        nameEn: labels.nameEn || null,
        address,
        lat: Number(coord.lat.toFixed(6)),
        lng: Number(coord.lng.toFixed(6)),
        wikidataId: id,
        source: 'WIKIDATA',
        sourceUrl: `https://www.wikidata.org/wiki/${id}`,
        officialUrl: claimUrls(entity, 'P856')[0] || null,
        indoor: null,
        image,
        sourceRetrievedAt: VERIFIED_AT,
        verifiedAt: VERIFIED_AT,
    }
}

let imageMap = new Map()

export function validateDataset(dataset, previous) {
    const failures = []
    if (!Array.isArray(dataset.places) || dataset.places.length === 0) {
        failures.push('장소 데이터가 비어 있습니다.')
    }
    if (previous?.places?.length && dataset.places.length < previous.places.length) {
        failures.push(`기존 ${previous.places.length}건보다 ${dataset.places.length}건으로 줄었습니다.`)
    }
    for (const cityCode of ['BUSAN', 'TOKYO']) {
        if (!dataset.places.some((place) => place.cityCode === cityCode && place.kind === 'STAY')) {
            failures.push(`${cityCode} 숙소가 없습니다.`)
        }
    }
    const ids = new Set()
    for (const place of dataset.places) {
        if (ids.has(place.id)) failures.push(`중복 ID: ${place.id}`)
        ids.add(place.id)
        if (!Number.isFinite(place.lat) || !Number.isFinite(place.lng)) failures.push(`좌표 누락: ${place.id}`)
    }
    return failures
}

function dedupeRejected(rows) {
    const unique = new Map()
    for (const row of rows) {
        const key = [row.cityCode, row.wikidataId, row.kind, row.reason].join('|')
        unique.set(key, row)
    }
    return [...unique.values()].sort((left, right) => JSON.stringify(left).localeCompare(JSON.stringify(right)))
}

export function buildQualityReport(dataset, previous, rejected) {
    const kinds = ['AIRPORT', 'STAY', 'OUTDOOR', 'MEDICAL']
    const cityCodes = Object.keys(dataset.cities)
    const count = (cityCode, kind) => dataset.places.filter((place) => place.cityCode === cityCode && place.kind === kind).length
    const rows = cityCodes.map((cityCode) => {
        const cells = kinds.map((kind) => count(cityCode, kind))
        const total = cells.reduce((sum, value) => sum + value, 0)
        return `| ${cityCode} | ${cells.join(' | ')} | ${total} |`
    })
    const missingCoords = dataset.places.filter((place) => !Number.isFinite(place.lat) || !Number.isFinite(place.lng)).length
    const duplicateIds = dataset.places.length - new Set(dataset.places.map((place) => place.id)).size
    const confirmedPhotos = dataset.places.filter((place) => place.image?.sourceUrl && place.image?.author && place.image?.license).length
    const missingPhotos = dataset.places.length - confirmedPhotos
    const rejectionCounts = new Map()
    for (const row of dedupeRejected(rejected)) {
        rejectionCounts.set(row.reason, (rejectionCounts.get(row.reason) || 0) + 1)
    }
    const rejectionLines = [...rejectionCounts.entries()].sort().map(([reason, value]) => `- ${reason}: ${value}건`)
    const sourceLines = cityCodes.flatMap((cityCode) => {
        const city = dataset.cities[cityCode]
        return (city.officialSources || []).map((source) => `- ${cityCode} · [${source.name}](${source.url}) — ${source.kind}`)
    })
    return [
        '# ColdTrip 관광 데이터 품질표',
        '',
        `- 생성일: ${dataset.meta.generatedAt}`,
        `- 총 레코드: ${dataset.places.length}건`,
        `- 이전 정제본 대비: ${previous?.places?.length ?? '없음'}건 → ${dataset.places.length}건`,
        `- 좌표 누락: ${missingCoords}건`,
        `- 중복 안정 ID: ${duplicateIds}건`,
        `- 사진 권리 확인: ${confirmedPhotos}건`,
        `- 사진 권리 미확인 또는 미제공: ${missingPhotos}건`,
        '',
        '## 도시별 유형 수',
        '',
        '| 도시 | 공항 | 숙소 | 관광·야외 | 의료기관 | 합계 |',
        '| --- | ---: | ---: | ---: | ---: | ---: |',
        ...rows,
        '',
        '## 검증 실패 후보',
        '',
        `별도 후보 파일: scripts/data/tourism-candidates.json (${dedupeRejected(rejected).length}건)`,
        ...(rejectionLines.length ? rejectionLines : ['- 없음']),
        '',
        '## 원본과 출처',
        '',
        '- Wikipedia Geosearch: https://www.mediawiki.org/wiki/Extension:GeoData',
        '- Wikidata: https://www.wikidata.org/wiki/Wikidata:Licensing',
        '- Wikimedia Commons: https://commons.wikimedia.org/wiki/Commons:Licensing',
        ...sourceLines,
        '',
        '## 재현 명령',
        '',
        '```powershell',
        'node scripts/build-tourism-dataset.mjs',
        'node --test scripts/build-tourism-dataset.test.mjs',
        '```',
        '',
        '이 데이터는 공개 위키데이터와 위키미디어 공용 메타데이터를 정리한 발표용 후보 표본입니다. 실제 운영 전에는 각 도시 공식 관광·숙박 자료와 사진 이용 조건을 별도로 대조해야 합니다.',
    ].join('\n') + '\n'
}

async function readPreviousDataset() {
    try {
        return JSON.parse(await readFile(OUTPUT, 'utf8'))
    } catch {
        return null
    }
}

async function main() {
    const candidateIds = new Map()
    for (const city of CITIES) {
        const ids = new Set([city.airportQid, city.heroQid])
        for (const wiki of ['en', city.localWiki]) {
            for (const id of await geosearch(city, wiki)) ids.add(id)
            await sleep(API_DELAY_MS)
        }
        candidateIds.set(city.code, ids)
    }

    const allIds = [...new Set([...candidateIds.values()].flatMap((ids) => [...ids]))]
    const descriptions = await fetchEntities(allIds, 'labels|descriptions')
    const rejected = []
    const shortlisted = shortlistCandidates(CITIES, candidateIds, descriptions, rejected)

    const claimIdsNeeded = [...new Set([...shortlisted.values()].flatMap((groups) => Object.values(groups).flatMap((set) => [...set])))]
    const entities = await fetchEntities(claimIdsNeeded, 'labels|descriptions|claims|sitelinks')
    const located = locateCandidates(CITIES, shortlisted, entities, rejected)
    const locatedIds = [...new Set([...located.values()].flatMap((groups) => Object.values(groups).flatMap((set) => [...set])))]
    const locatedEntities = locatedIds.map((id) => entities.get(id)).filter(Boolean)
    const districtIds = [...new Set(locatedEntities.flatMap((entity) => claimIds(entity, 'P131')))]
    const districtLabels = await fetchLabels(districtIds)

    const photoFiles = locatedEntities.map((entity) => claimValues(entity, 'P18')[0]).filter((value) => typeof value === 'string')
    imageMap = await fetchCommonsMetadata(photoFiles)

    const cities = {}
    const places = []
    for (const city of CITIES) {
        const groups = located.get(city.code)
        const rank = (ids) => rankCandidates(city, ids, entities, imageMap)

        const used = new Set()
        const take = (ids, kind, limit, { requirePhoto = false } = {}) => rank(ids)
            .filter((item) => !used.has(item.id) && (!requirePhoto || item.photo))
            .slice(0, limit)
            .map((item) => {
                used.add(item.id)
                return makePlace(city, item.id, kind, item.entity, districtLabels)
            })

        const airport = take(groups.airport, 'AIRPORT', 1)
        const medical = take(groups.medical, 'MEDICAL', 2, { requirePhoto: false })
        const stays = take(groups.hotel, 'STAY', 3)
        let outdoors = take(groups.attraction, 'OUTDOOR', 6)
        if (!used.has(city.heroQid)) {
            const heroRank = rank([city.heroQid])[0]
            if (heroRank) {
                const hero = makePlace(city, city.heroQid, 'OUTDOOR', heroRank.entity, districtLabels)
                if (outdoors.length >= 6) outdoors = outdoors.slice(0, 5)
                outdoors = [hero, ...outdoors]
                used.add(city.heroQid)
            }
        } else {
            outdoors = [...outdoors].sort((left, right) => Number(right.wikidataId === city.heroQid) - Number(left.wikidataId === city.heroQid))
        }

        const cityPlaces = [...airport, ...medical, ...stays, ...outdoors]
        places.push(...cityPlaces)
        const hero = outdoors[0] || stays[0] || airport[0] || null
        cities[city.code] = {
            country: city.country,
            localLanguage: city.localLanguage,
            center: { lat: city.center[0], lng: city.center[1] },
            officialSources: city.officialSources,
            hero: hero ? {
                wikidataId: hero.wikidataId,
                title: hero.title,
                localName: hero.localName,
                image: hero.image,
            } : null,
        }
        console.log(`${city.code}: airport=${airport.length} medical=${medical.length} stay=${stays.length} outdoor=${outdoors.length}`)
    }

    const dataset = {
        meta: {
            version: 1,
            generatedAt: VERIFIED_AT,
            recordCount: places.length,
            candidateRejectedCount: dedupeRejected(rejected).length,
            methodology: 'City-radius Wikipedia geosearch in English and the local language, Wikidata labels and descriptions in local languages, coordinates after text shortlisting, and Wikimedia Commons photo URLs with license metadata. City official tourism portals are recorded as cross-check sources.',
            sources: [
                { name: 'Wikipedia Geosearch', url: 'https://www.mediawiki.org/wiki/Extension:GeoData', license: 'CC BY-SA 4.0' },
                { name: 'Wikidata', url: 'https://www.wikidata.org/wiki/Wikidata:Licensing', license: 'CC0 1.0' },
                { name: 'Wikimedia Commons', url: 'https://commons.wikimedia.org/wiki/Commons:Licensing', license: '파일별 라이선스' },
            ],
        },
        cities,
        places,
    }
    const previous = await readPreviousDataset()
    const failures = validateDataset(dataset, previous)
    await mkdir(dirname(CANDIDATES_OUTPUT), { recursive: true })
    await mkdir(dirname(QUALITY_OUTPUT), { recursive: true })
    await writeFile(CANDIDATES_OUTPUT, JSON.stringify({
        generatedAt: VERIFIED_AT, rejected: dedupeRejected(rejected),
    }, null, 2) + '\n', 'utf8')
    await writeFile(QUALITY_OUTPUT, buildQualityReport(dataset, previous, rejected), 'utf8')
    if (failures.length) {
        console.error('정상본 교체를 보류합니다: ' + failures.join(' '))
        process.exitCode = 1
        return
    }
    await mkdir(dirname(OUTPUT), { recursive: true })
    await writeFile(OUTPUT, JSON.stringify(dataset, null, 2) + '\n', 'utf8')
    console.log(`Wrote ${places.length} places for ${Object.keys(cities).length} cities to ${OUTPUT}`)
}

const isDirectRun = process.argv[1]
    && import.meta.url === pathToFileURL(resolve(process.argv[1])).href

if (isDirectRun) {
    main().catch((error) => {
        console.error(error)
        process.exitCode = 1
    })
}
