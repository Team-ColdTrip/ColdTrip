#!/usr/bin/env node
import { mkdir, writeFile } from 'node:fs/promises'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const OUTPUT = resolve(ROOT, 'frontend/src/data/tourism-dataset.json')
const USER_AGENT = 'ColdTripDatasetBuilder/1.0 (educational project)'
const VERIFIED_AT = new Date().toISOString().slice(0, 10)
const API_DELAY_MS = 900

const CITIES = [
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
const EXCLUDE = /former|closed|demolished|destroyed|disused|defunct|film|video game|album|song|company|airline|railway station|metro station|neighborhood|district|ward|municipality|university|college|school|폐업|철거|해체|駅|역|区|동|구|대학교|학교/i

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
    for (let attempt = 0; attempt < 5; attempt += 1) {
        const response = await fetch(url, {
            ...options,
            headers: { 'User-Agent': USER_AGENT, Accept: 'application/json', ...(options.headers || {}) },
        })
        if (response.ok) {
            const payload = await response.json()
            if (payload.error) throw new Error(`${payload.error.code}: ${payload.error.info}`)
            return payload
        }
        if (![429, 502, 503, 504].includes(response.status) || attempt === 4) {
            throw new Error(`${response.status} ${response.statusText}: ${url}`)
        }
        const retryAfter = Number(response.headers.get('retry-after') || 0)
        await sleep(Math.max(retryAfter * 1000, 1500 * (attempt + 1)))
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

function descriptionText(entity) {
    return [entity?.descriptions?.en?.value, entity?.descriptions?.ko?.value].filter(Boolean).join(' ')
}

function isCandidate(entity, type, city) {
    if (!entity) return false
    const description = descriptionText(entity)
    if (!description || EXCLUDE.test(description)) return false
    if (!MATCHERS[type].test(description)) return false
    const coord = coordinatesOf(entity)
    return coord && distanceKm({ lat: city.center[0], lng: city.center[1] }, coord) <= city.radiusKm + 1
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
        image,
        verifiedAt: VERIFIED_AT,
    }
}

let imageMap = new Map()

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
    const shortlisted = new Map()
    for (const city of CITIES) {
        const grouped = { attraction: new Set([city.heroQid]), hotel: new Set(), medical: new Set(), airport: new Set([city.airportQid]) }
        for (const id of candidateIds.get(city.code)) {
            if (id === city.airportQid || id === city.heroQid) continue
            const entity = descriptions.get(id)
            for (const type of ['attraction', 'hotel', 'medical']) {
                if (isCandidate(entity, type, city)) grouped[type].add(id)
            }
        }
        shortlisted.set(city.code, grouped)
    }

    const claimIdsNeeded = [...new Set([...shortlisted.values()].flatMap((groups) => Object.values(groups).flatMap((set) => [...set])))]
    const entities = await fetchEntities(claimIdsNeeded, 'labels|descriptions|claims|sitelinks')
    const districtIds = [...new Set([...entities.values()].flatMap((entity) => claimIds(entity, 'P131')))]
    const districtLabels = await fetchLabels(districtIds)

    const photoFiles = [...entities.values()].map((entity) => claimValues(entity, 'P18')[0]).filter((value) => typeof value === 'string')
    imageMap = await fetchCommonsMetadata(photoFiles)

    const cities = {}
    const places = []
    for (const city of CITIES) {
        const groups = shortlisted.get(city.code)
        const rank = (ids) => [...ids]
            .map((id) => ({ id, entity: entities.get(id), photo: imageMap.get(claimValues(entities.get(id), 'P18')[0]) || null }))
            .filter((item) => item.entity && coordinatesOf(item.entity))
            .sort((left, right) => {
                const photoDelta = Number(Boolean(right.photo)) - Number(Boolean(left.photo))
                if (photoDelta) return photoDelta
                const linksDelta = Object.keys(right.entity.sitelinks || {}).length - Object.keys(left.entity.sitelinks || {}).length
                return linksDelta || left.id.localeCompare(right.id)
            })

        const used = new Set()
        const take = (ids, kind, limit, { requirePhoto = true } = {}) => rank(ids)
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
            if (heroRank?.photo) {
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
            methodology: 'City-radius Wikipedia geosearch in English and the local language, Wikidata place labels, coordinates, and official website links, and Wikimedia Commons photo URLs with license metadata. City official tourism portals are recorded as cross-check sources.',
            sources: [
                { name: 'Wikipedia Geosearch', url: 'https://www.mediawiki.org/wiki/Extension:GeoData', license: 'CC BY-SA 4.0' },
                { name: 'Wikidata', url: 'https://www.wikidata.org/wiki/Wikidata:Licensing', license: 'CC0 1.0' },
                { name: 'Wikimedia Commons', url: 'https://commons.wikimedia.org/wiki/Commons:Licensing', license: '파일별 라이선스' },
            ],
        },
        cities,
        places,
    }
    await mkdir(dirname(OUTPUT), { recursive: true })
    await writeFile(OUTPUT, JSON.stringify(dataset, null, 2) + '\n', 'utf8')
    console.log(`Wrote ${places.length} places for ${Object.keys(cities).length} cities to ${OUTPUT}`)
}

main().catch((error) => {
    console.error(error)
    process.exitCode = 1
})



