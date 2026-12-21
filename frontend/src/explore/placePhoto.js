const ALLOWED_PROTOCOLS = new Set(['http:', 'https:'])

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
