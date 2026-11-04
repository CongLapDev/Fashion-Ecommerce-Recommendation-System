import { act, cleanup, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import type { ReactNode } from 'react'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { useRecentlyViewed } from '../hooks/useRecentlyViewed'
import { fetchRecentlyViewed } from '../api/recentlyViewed'
import { catalogApi } from '../api/catalog'
import { recordRecentlyViewed, type ViewedProduct } from '../utils/recentlyViewed'
import type { Product } from '../types/catalog'
vi.mock('../api/recentlyViewed', () => ({ fetchRecentlyViewed: vi.fn() }))
vi.mock('../api/catalog', () => ({ catalogApi: { cards: vi.fn() } }))
const id = (n: number) => `00000000-0000-0000-0000-${String(n).padStart(12, '0')}`
let identity: string | null
function wrapper({ children }: { children: ReactNode }) {
  const auth: AuthState = { userId: identity, authenticated: !!identity, ready: true, roles: ['ROLE_CUSTOMER'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
  return <AuthContext.Provider value={auth}>{children}</AuthContext.Provider>
}
beforeEach(() => {
  identity = 'a'; localStorage.clear(); vi.resetAllMocks()
  vi.mocked(fetchRecentlyViewed).mockResolvedValue([])
  vi.mocked(catalogApi.cards).mockImplementation(async ids => ({ products: ids.map(productId => ({ id: productId } as Product)), availableProductIds: ids }))
})
afterEach(cleanup)
it('shows local history without waiting for server and ignores the previous account response after switch/logout', async () => {
  recordRecentlyViewed(id(1), 'a', Date.now() - 1000)
  recordRecentlyViewed(id(2), 'b', Date.now() - 500)
  let resolveA!: (value: ViewedProduct[]) => void
  vi.mocked(fetchRecentlyViewed).mockImplementationOnce(() => new Promise(resolve => { resolveA = resolve }))
  const { result, rerender } = renderHook(useRecentlyViewed, { wrapper })
  await waitFor(() => expect(result.current.products.map(product => product.id)).toEqual([id(1)]))
  identity = 'b'; rerender()
  expect(result.current.products).toEqual([])
  await waitFor(() => expect(result.current.products.map(product => product.id)).toEqual([id(2)]))
  await act(async () => resolveA([{ productId: id(3), viewedAt: new Date(Date.now() - 100).toISOString() }]))
  expect(result.current.products.map(product => product.id)).toEqual([id(2)])
  identity = null; rerender()
  expect(result.current.products).toEqual([])
  await waitFor(() => expect(result.current.products).toEqual([]))
})
it('preserves view order while skipping one missing card and never uses per-product detail requests', async () => {
  recordRecentlyViewed(id(1), 'a', Date.now() - 1000)
  recordRecentlyViewed(id(2), 'a', Date.now() - 500)
  vi.mocked(catalogApi.cards).mockResolvedValue({ products: [{ id: id(1) } as Product], availableProductIds: [] })
  const { result } = renderHook(useRecentlyViewed, { wrapper })
  await waitFor(() => expect(result.current.products.map(product => product.id)).toEqual([id(1)]))
  expect(catalogApi.cards).toHaveBeenCalledTimes(1)
  expect(vi.mocked(catalogApi.cards).mock.calls[0][0]).toEqual([id(2), id(1)])
})
