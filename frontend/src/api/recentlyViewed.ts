import { api } from './client'
import type { ViewedProduct } from '../utils/recentlyViewed'

export function fetchRecentlyViewed(signal: AbortSignal) {
  return api<ViewedProduct[]>('/v1/users/me/recently-viewed?limit=20', { signal })
}
