import { api } from './client'

export type PublicEventType = 'VIEW_PRODUCT' | 'ADD_TO_CART' | 'ADD_TO_WISHLIST'
export type EventSource = 'homepage' | 'product-detail' | 'catalog' | 'search' | 'recommendation' | 'cart-recommendation' | 'cart-bestseller'

export type EventResult = {
  eventId: string | null
  status: 'RECORDED' | 'DEDUPLICATED'
  sessionContextUpdated: boolean
}

export function recordEvent(
  eventType: PublicEventType,
  productId: string,
  metadata: { source?: EventSource; variantId?: string } = {}
) {
  void api<EventResult>('/v1/events', {
    method: 'POST',
    body: JSON.stringify({ eventType, productId, metadata }),
  }).catch(() => {
    // Behavior telemetry is best-effort and must not interrupt the user's action.
  })
}
