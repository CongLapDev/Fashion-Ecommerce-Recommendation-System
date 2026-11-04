export type ViewedProduct = { productId: string; viewedAt: string }
const PREFIX = 'hcl_recently_viewed:'
const TTL = 30 * 24 * 60 * 60 * 1000
const uuid = /^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/i
const key = (userId: string | null) => PREFIX + (userId ?? 'guest')
export const RECENTLY_VIEWED_CHANGED = 'hcl:recently-viewed-changed'

function valid(value: unknown, now: number): value is ViewedProduct {
  if (!value || typeof value !== 'object') return false
  const item = value as Partial<ViewedProduct>
  const time = typeof item.viewedAt === 'string' ? Date.parse(item.viewedAt) : NaN
  return typeof item.productId === 'string' && uuid.test(item.productId) && Number.isFinite(time) && time >= 0 && time <= now
}

export function mergeRecentlyViewed(local: ViewedProduct[], server: ViewedProduct[], now = Date.now()) {
  const byId = new Map<string, ViewedProduct>()
  for (const item of [...server, ...local]) {
    if (!valid(item, now)) continue
    const previous = byId.get(item.productId)
    if (!previous || Date.parse(item.viewedAt) > Date.parse(previous.viewedAt)) byId.set(item.productId, item)
  }
  return [...byId.values()].sort((a, b) => Date.parse(b.viewedAt) - Date.parse(a.viewedAt) || a.productId.localeCompare(b.productId)).slice(0, 20)
}

export function readRecentlyViewed(userId: string | null, now = Date.now()): ViewedProduct[] {
  try {
    const stored: unknown = JSON.parse(localStorage.getItem(key(userId)) ?? '[]')
    if (!Array.isArray(stored)) return []
    return mergeRecentlyViewed(stored.filter(item => valid(item, now) && now - Date.parse(item.viewedAt) <= TTL), [], now)
  } catch { return [] }
}

export function recordRecentlyViewed(productId: string, userId: string | null, viewedAt = Date.now(), now = viewedAt) {
  try {
    const next = mergeRecentlyViewed(readRecentlyViewed(userId, now), [{ productId, viewedAt: new Date(viewedAt).toISOString() }], now)
    localStorage.setItem(key(userId), JSON.stringify(next))
    window.dispatchEvent(new Event(RECENTLY_VIEWED_CHANGED))
  } catch { /* Browsing and commerce remain usable when history storage is blocked. */ }
}

export function transferGuestHistory(userId: string | null) {
  if (!userId) return
  try {
    const guest = readRecentlyViewed(null)
    if (!guest.length) return
    localStorage.setItem(key(userId), JSON.stringify(mergeRecentlyViewed(readRecentlyViewed(userId), guest)))
    localStorage.removeItem(key(null))
    window.dispatchEvent(new Event(RECENTLY_VIEWED_CHANGED))
  } catch { /* Never block login or replay analytics events. */ }
}
