import { useEffect, useState } from 'react'
import { useAuth } from '../auth/auth-context'
import { useCart } from '../cart/cart-context'
import { fetchBestsellers, type BestsellerResponse } from '../api/cartRecommendations'

export function useBestsellers(recommendationIds: string[]) {
  const auth = useAuth()
  const cart = useCart()
  const lines = auth.authenticated ? cart.cart?.items ?? [] : cart.guestCart.items
  const productIds = [...new Set(lines.map(item => item.productId ?? `variant:${item.variantId}`))].sort()
  const variants = [...new Set(lines.map(item => item.variantId))]
  const excluded = [...new Set(recommendationIds)].sort()
  const key = JSON.stringify([auth.userId, auth.authenticated, productIds, excluded])
  const payload = JSON.stringify({ guestVariantIds: auth.authenticated ? [] : variants, excludeProductIds: excluded, limit: 8 })
  const [settled, setSettled] = useState<{ key: string; identity: string | null; authenticated: boolean; data: BestsellerResponse | null } | null>(null)
  useEffect(() => {
    if (!auth.ready) return
    const abort = new AbortController()
    void fetchBestsellers(JSON.parse(payload), abort.signal).then(data => {
      if (!abort.signal.aborted) setSettled({ key, identity: auth.userId, authenticated: auth.authenticated, data })
    }, () => { if (!abort.signal.aborted) setSettled({ key, identity: auth.userId, authenticated: auth.authenticated, data: null }) })
    return () => abort.abort()
    // Membership drives serving; quantity-only mutations preserve the rail and signed positions.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, auth.ready])
  const blocked = new Set([...productIds, ...excluded])
  const previousIsSafe = settled?.identity === auth.userId && settled?.authenticated === auth.authenticated
    && lines.every(item => !!item.productId)
    && settled.data?.products.every(product => !blocked.has(product.id))
  const data = settled?.key === key || previousIsSafe ? settled?.data ?? null : null
  return { data, loading: auth.ready && settled?.key !== key && !data }
}
