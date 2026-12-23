const DISPLAY_LIMIT = 100

export function displayReviewSummary(summary) {
    const text = String(summary ?? '').trim()
    const characters = Array.from(text)
    if (characters.length < DISPLAY_LIMIT) return text
    return `${characters.slice(0, DISPLAY_LIMIT - 4).join('').trimEnd()}...`
}
