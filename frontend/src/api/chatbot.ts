import { apiPostStream } from './client'

export type ChatProduct = {
  variantId: string; productId: string; name: string; slug: string
  imageUrl: string | null; size: string | null; color: string | null; price: number; material: string | null
  availableSizes?: string[]; categoryName?: string | null; style?: string | null; gender?: string | null
}
export type ChatAction = { id: string; label: string }
export type ChatResult = { sessionId: string; turnId: string; reply: string; products: ChatProduct[]; suggestedActions: ChatAction[] }
export type ChatRequest = { sessionId: string; turnId: string; message: string; actionId?: string }
export function streamChat(request: ChatRequest, token: string, signal: AbortSignal) {
  return apiPostStream('/v1/chat/stream', request, signal, { 'X-Chat-Token': token })
}

export function isChatResult(value: unknown): value is ChatResult {
  if (!value || typeof value !== 'object') return false
  const item = value as ChatResult
  return typeof item.sessionId === 'string' && typeof item.turnId === 'string' && typeof item.reply === 'string'
    && Array.isArray(item.products) && item.products.every(p => p && typeof p.variantId === 'string'
      && typeof p.productId === 'string' && typeof p.name === 'string' && typeof p.slug === 'string'
      && [p.imageUrl, p.size, p.color, p.material].every(field => field === null || typeof field === 'string')
      && (p.availableSizes === undefined || (Array.isArray(p.availableSizes) && p.availableSizes.every(size => typeof size === 'string' && size.trim().length > 0)))
      && typeof p.price === 'number' && Number.isFinite(p.price) && p.price >= 0)
    && Array.isArray(item.suggestedActions) && item.suggestedActions.every(a => a && typeof a.id === 'string' && typeof a.label === 'string')
}
