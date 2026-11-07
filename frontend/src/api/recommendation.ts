import { api } from './client'

export interface RecommendationItem {
  productId: string
  baseScore: number
  finalScore: number
  source: 'personalized' | 'trending'
  poolSource?: 'PERSONALIZED' | 'TRENDING' | 'CATALOG_FALLBACK' | 'BESTSELLER'
  fallbackReason?: string | null
  itemOrigin?: 'POOL' | 'CONTEXT_AUGMENTATION' | 'SALES_RANKING'
  placement?: 'HOME' | 'PDP' | 'ADD_TO_CART' | 'CART' | 'CART_BESTSELLER'
  position?: number
  telemetryToken?: string | null
}

export interface RecommendationResult {
  recommendations: RecommendationItem[]
  source: 'personalized' | 'trending'
  k: number
  responseId?: string
  renderId?: string
  placement?: 'HOME' | 'PDP' | 'ADD_TO_CART' | 'CART' | 'CART_BESTSELLER'
  poolSource?: string
}

export type TelemetryPresentation = { renderId?: string; recommendations: Array<{ productId: string; telemetryToken?: string | null }> }

export async function fetchRecommendations(options: { excludeProductId?: string; contextProductId?: string; k?: number } = {}): Promise<RecommendationResult> {
  const params = new URLSearchParams()
  if (options.excludeProductId) params.set('excludeProductId', options.excludeProductId)
  if (options.contextProductId) params.set('contextProductId', options.contextProductId)
  if (options.k !== undefined) params.set('k', String(options.k))
  const query = params.size ? `?${params}` : ''
  // Best-effort: bypass the client's 401 refresh/retry without changing other APIs.
  const data = await api<RecommendationResult>(`/v1/recommendations${query}`, {}, true)
  if (!data || !Array.isArray(data.recommendations) || !['personalized', 'trending'].includes(data.source)
    || data.recommendations.some(item => !item || typeof item.productId !== 'string')) {
    throw new TypeError('Invalid recommendation response')
  }
  return data
}
