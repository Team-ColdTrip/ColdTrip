const DRAFT_KEY = 'coldtrip.explorePendingReport'

function defaultStorage() {
    try {
        return window.sessionStorage
    } catch {
        return null
    }
}

function validDraft(value) {
    return value && typeof value === 'object'
        && value.plan && typeof value.plan === 'object'
        && typeof value.plan.cityCode === 'string' && value.plan.cityCode.length > 0
        && Array.isArray(value.plan.waypoints)
        && value.plan.origin && value.plan.destination
}

/** 로그인 화면으로 이동하기 전에 현재 여행 입력과 5단계 상태를 보관한다. */
export function saveExploreDraft(snapshot, storage = defaultStorage()) {
    if (!storage || !snapshot) return false
    try {
        storage.setItem(DRAFT_KEY, JSON.stringify({
            plan: snapshot.plan,
            step: 5,
            nextWaypointId: Number.isInteger(snapshot.nextWaypointId) ? snapshot.nextWaypointId : 0,
            automaticPickup: snapshot.automaticPickup ?? null,
            ...(snapshot.aiImported ? { aiImported: snapshot.aiImported } : {}),
        }))
        return true
    } catch {
        return false
    }
}

/** 저장된 초안을 읽어 로그인 후 ExploreView에서 복원할 수 있게 한다. */
export function readExploreDraft(storage = defaultStorage()) {
    if (!storage) return null
    try {
        const raw = storage.getItem(DRAFT_KEY)
        if (!raw) return null
        const parsed = JSON.parse(raw)
        return validDraft(parsed) ? parsed : null
    } catch {
        return null
    }
}

/** 저장된 입력은 복원하되, 여행 안전 체크는 언제나 첫 질문에서 시작한다. */
export function restoreExploreDraft(draft, storage = defaultStorage()) {
    draft.step = 1
    const saved = readExploreDraft(storage)
    if (!saved) return false
    draft.plan = saved.plan
    draft.nextWaypointId = Number.isInteger(saved.nextWaypointId) ? saved.nextWaypointId : 0
    draft.automaticPickup = saved.automaticPickup ?? null
    draft.aiImported = saved.aiImported ?? null
    return true
}

export function clearExploreDraft(storage = defaultStorage()) {
    try {
        storage?.removeItem(DRAFT_KEY)
    } catch {
        // Storage access can be blocked; the in-memory Pinia state still works.
    }
}
