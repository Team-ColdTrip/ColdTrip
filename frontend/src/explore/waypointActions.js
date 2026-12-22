export function removeWaypoint(plan, index) {
    if (!plan || !Array.isArray(plan.waypoints)
        || !Number.isInteger(index) || index < 0 || index >= plan.waypoints.length) return null
    const [removed] = plan.waypoints.splice(index, 1)
    if (removed && plan.pickupId === removed.id) plan.pickupId = null
    return removed
}
