const ALLOWED_PROTOCOLS = new Set(['http:', 'https:'])
const SOURCE_LABELS = Object.freeze({
    WIKIPEDIA: '위키백과',
    TOUR_API: '한국관광공사',
})

export function safeHttpUrl(value) {
    if (typeof value !== 'string') return null
    const trimmed = value.trim()
    if (!trimmed) return null
    if (trimmed.startsWith('/') && !trimmed.startsWith('//') && !trimmed.includes('\\')) {
        return trimmed
    }
    try {
        const url = new URL(trimmed)
        return ALLOWED_PROTOCOLS.has(url.protocol) ? url.toString() : null
    } catch {
        return null
    }
}

export function photoThumbnail(photo) {
    if (!photo) return null
    const url = typeof photo === 'string' ? photo : photo?.url
    return safeHttpUrl(url)
}

function safeExternalUrl(value) {
    const safe = safeHttpUrl(value)
    return safe && !safe.startsWith('/') ? safe : null
}

function cleanText(value) {
    return typeof value === 'string' ? value.trim() || null : null
}

export function photoAttribution(photo) {
    if (!photo || typeof photo !== 'object') return null
    const source = SOURCE_LABELS[photo.source] ?? cleanText(photo.source)
    const author = cleanText(photo.artist)
    const license = cleanText(photo.license)
    if (!source && !author && !license) return null
    return {
        source,
        author,
        license,
        sourceUrl: safeExternalUrl(photo.filePage),
        licenseUrl: safeExternalUrl(photo.licenseUrl),
    }
}
