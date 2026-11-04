import { api } from './client'
import type { Product } from '../types/catalog'
import type { RecommendationResult } from './recommendation'
import type { TelemetryPresentation } from './recommendation'

export type CartPlacement = 'ADD_TO_CART' | 'CART'
export type CartRecommendationResponse = {
  presentation: RecommendationResult
  products: Product[]
  contextLimited: boolean
  totalVariantCount: number
  contextVariantCount: number
}

export type BestsellerResponse = {
  presentation: TelemetryPresentation & { source: 'bestseller' | 'discovery'; poolSource: string }
  products: Product[]
  title: string
}

export async function fetchBestsellers(request: { guestVariantIds: string[]; excludeProductIds: string[]; limit: number }, signal: AbortSignal) {
  const data = await api<BestsellerResponse>('/v1/recommendations/cart/bestsellers', { method: 'POST', body: JSON.stringify(request), signal }, true)
  if (!data || !Array.isArray(data.products) || !Array.isArray(data.presentation?.recommendations)
    || !['Sản phẩm bán chạy', 'Khám phá sản phẩm'].includes(data.title)) throw new TypeError('Invalid bestseller response')
  return data
}

export async function fetchCartRecommendations(request: {
  placement: CartPlacement; anchorVariantId?: string; guestVariantIds: string[]
  guestExclusionVariantIds: string[]; limit: number
}, signal: AbortSignal) {
  const data = await api<CartRecommendationResponse>('/v1/recommendations/cart', { method: 'POST', body: JSON.stringify(request), signal }, true)
  if (!data || !Array.isArray(data.products) || !Array.isArray(data.presentation?.recommendations)) throw new TypeError('Invalid cart recommendation response')
  return data
}
