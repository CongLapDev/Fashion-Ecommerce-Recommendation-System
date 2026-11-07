import { act, cleanup, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import type { ReactNode } from 'react'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { CartContext, type CartState } from '../cart/cart-context'
import { useCartRecommendations } from '../hooks/useCartRecommendations'
import { useBestsellers } from '../hooks/useBestsellers'
import { fetchCartRecommendations, fetchBestsellers, type CartRecommendationResponse, type BestsellerResponse } from '../api/cartRecommendations'
import type { Product } from '../types/catalog'
vi.mock('../api/cartRecommendations', () => ({ fetchCartRecommendations: vi.fn(), fetchBestsellers: vi.fn() }))
const id = (n: number) => `00000000-0000-0000-0000-${String(n).padStart(12, '0')}`
const product = (n: number) => ({ id: id(n) } as Product)
let state: CartState
const guest: AuthState = { userId: null, authenticated: false, ready: true, roles: [], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
function wrapper({ children }: { children: ReactNode }) { return <AuthContext.Provider value={guest}><CartContext.Provider value={state}>{children}</CartContext.Provider></AuthContext.Provider> }
function line(n: number) { return { variantId: id(n), productId: id(1000+n), quantity: 1, addedAt: new Date(1700000000000+n).toISOString(), productName: 'Áo', thumbnailUrl: null, price: 100 } }
function response(n: number): CartRecommendationResponse { return { products: [product(n)], presentation: { source: 'trending', k: 4, recommendations: [] }, contextLimited: false, totalVariantCount: 1, contextVariantCount: 1 } }
beforeEach(() => {
  vi.resetAllMocks()
  state = { cart: null, guestCart: { version: 3, items: [line(1)] }, totalQuantity: 1, subtotal: 100, revision: 1, pending: false, loading: false, error: '',
    addition: null, selection: null, dismissDialogs: vi.fn(), requestAdd: vi.fn(), reload: vi.fn(), add: vi.fn(), update: vi.fn(), remove: vi.fn() }
  vi.mocked(fetchCartRecommendations).mockResolvedValue(response(10))
})
afterEach(cleanup)
it('keeps quantity-only requests stable but refreshes a popup when the same variant is added again', async () => {
  const { rerender } = renderHook(({ revision }) => useCartRecommendations('ADD_TO_CART', id(1), revision), { initialProps: { revision: 1 }, wrapper })
  await waitFor(() => expect(fetchCartRecommendations).toHaveBeenCalledTimes(1))
  state = { ...state, guestCart: { version: 3, items: [{ ...line(1), quantity: 2 }] } }
  rerender({ revision: 1 })
  expect(fetchCartRecommendations).toHaveBeenCalledTimes(1)
  rerender({ revision: 2 })
  await waitFor(() => expect(fetchCartRecommendations).toHaveBeenCalledTimes(2))
})
it('does not apply a stale response after the anchor or mutation revision changes', async () => {
  let old!: (data: CartRecommendationResponse) => void
  vi.mocked(fetchCartRecommendations).mockImplementationOnce(() => new Promise(resolve => { old = resolve })).mockResolvedValue(response(20))
  const { result, rerender } = renderHook(({ revision }) => useCartRecommendations('ADD_TO_CART', id(1), revision), { initialProps: { revision: 1 }, wrapper })
  rerender({ revision: 2 })
  await waitFor(() => expect(result.current.data?.products[0].id).toBe(id(20)))
  await act(async () => old(response(10)))
  expect(result.current.data?.products[0].id).toBe(id(20))
  expect(vi.mocked(fetchCartRecommendations).mock.calls[0][1].aborted).toBe(true)
})
it('sends bounded recent context with its anchor and the complete 101-variant exclusion set', async () => {
  state = { ...state, guestCart: { version: 3, items: Array.from({ length: 101 }, (_, i) => line(i+1)) } }
  renderHook(() => useCartRecommendations('ADD_TO_CART', id(1), 1), { wrapper })
  await waitFor(() => expect(fetchCartRecommendations).toHaveBeenCalledTimes(1))
  const payload = vi.mocked(fetchCartRecommendations).mock.calls[0][0]
  expect(payload.guestVariantIds).toHaveLength(100)
  expect(payload.guestVariantIds[0]).toBe(id(1))
  expect(payload.guestExclusionVariantIds).toHaveLength(101)
  expect(payload.guestVariantIds[1]).toBe(id(101))
})
it('reconciles sales with a fresh signed response instead of filtering or renumbering the old one', async () => {
  const first: BestsellerResponse = { products: [product(10)], title: 'Sản phẩm bán chạy', presentation: { renderId: 'old-render', source: 'bestseller', poolSource: 'BESTSELLER', recommendations: [{ productId: id(10), telemetryToken: 'old-signed-token' }] } }
  const next: BestsellerResponse = { products: [product(20)], title: 'Sản phẩm bán chạy', presentation: { renderId: 'new-render', source: 'bestseller', poolSource: 'BESTSELLER', recommendations: [{ productId: id(20), telemetryToken: 'new-signed-token' }] } }
  let finish!: (data: BestsellerResponse) => void
  vi.mocked(fetchBestsellers).mockResolvedValueOnce(first).mockImplementationOnce(() => new Promise(resolve => { finish = resolve }))
  const { result, rerender } = renderHook(({ exclusions }) => useBestsellers(exclusions), { initialProps: { exclusions: [] as string[] }, wrapper })
  await waitFor(() => expect(result.current.data).toBe(first))
  rerender({ exclusions: [id(10)] })
  expect(result.current.data).toBeNull()
  await act(async () => finish(next))
  expect(result.current.data?.presentation).toBe(next.presentation)
  expect(vi.mocked(fetchBestsellers).mock.calls[1][0].excludeProductIds).toEqual([id(10)])
})
