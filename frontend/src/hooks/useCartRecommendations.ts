import { useEffect, useState } from 'react'
import { useAuth } from '../auth/auth-context'
import { useCart } from '../cart/cart-context'
import { fetchCartRecommendations, type CartPlacement, type CartRecommendationResponse } from '../api/cartRecommendations'

export function useCartRecommendations(placement: CartPlacement, anchorVariantId?: string, mutationRevision?: number) {
  const auth = useAuth()
  const cart = useCart()
  const lines = auth.authenticated ? cart.cart?.items ?? [] : cart.guestCart.items
  const variantIds = auth.authenticated ? [] : [...cart.guestCart.items]
    .sort((a, b) => Date.parse(b.addedAt) - Date.parse(a.addedAt) || a.variantId.localeCompare(b.variantId)).map(item => item.variantId)
  const fingerprint = [...new Set(lines.map(item => item.productId ?? `variant:${item.variantId}`))].sort().join(',')
  const key = JSON.stringify([auth.userId, auth.authenticated, placement, anchorVariantId, mutationRevision, fingerprint])
  const [settled, setSettled] = useState<{ key: string; data: CartRecommendationResponse | null } | null>(null)
  const payloadKey = JSON.stringify(variantIds)
  const enabled = auth.ready && lines.length > 0
  useEffect(() => {
    if (!enabled) return
    const abort = new AbortController()
    const ids: string[] = JSON.parse(payloadKey)
    // Account context/exclusions always come from its server cart.
    const guestIds = auth.authenticated ? [] : ids
    const context = anchorVariantId ? [anchorVariantId, ...guestIds.filter(id => id !== anchorVariantId)].slice(0, 100) : guestIds.slice(0, 100)
    void fetchCartRecommendations({ placement, anchorVariantId, limit: placement === 'ADD_TO_CART' ? 4 : 8,
      guestVariantIds: auth.authenticated ? [] : context, guestExclusionVariantIds: guestIds,
    }, abort.signal).then(data => {
      if (!abort.signal.aborted) setSettled({ key, data })
    }, () => { if (!abort.signal.aborted) setSettled({ key, data: null }) })
    return () => abort.abort()
    // Product membership drives serving; quantity-only changes keep the rail stable.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, enabled])
  return { data: enabled && settled?.key === key ? settled.data : null,
    loading: enabled && settled?.key !== key, error: enabled && settled?.key === key && settled.data === null }
}
