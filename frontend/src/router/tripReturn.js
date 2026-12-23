const returnKey = 'coldtrip.tripReturn'
const returnPaths = new Set(['/explore', '/my-trips', '/simulator', '/reviews', '/hotplaces'])
const isReturnPath = path => returnPaths.has(path) || /^\/places\/[a-z0-9-]{1,80}$/.test(path)

/** 로그인·회원가입 화면으로 이동하기 직전의 내부 여행 경로만 기억한다. */
export function rememberTripReturn(storage, to, from, failure) {
    if (!storage || failure) return
    if (to.query?.status === 'signed-out'
        || (to.name !== 'login' && to.name !== 'signup')) {
        storage.removeItem(returnKey)
    } else if (isReturnPath(from.path)) {
        storage.setItem(returnKey, from.fullPath)
    }
}

/** 저장된 경로가 허용한 내부 화면일 때만 돌려주고, 아니면 null을 반환한다. */
export function readTripReturn(storage) {
    const path = storage?.getItem(returnKey)
    if (typeof path !== 'string') return null
    const routePath = path.split(/[?#]/, 1)[0]
    return isReturnPath(routePath) ? path : null
}
