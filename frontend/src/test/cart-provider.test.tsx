import { act, cleanup, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { ReactNode } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { CartProvider } from '../cart/CartProvider'
import { useCart } from '../cart/cart-context'
import { cartApi } from '../api/commerce'
import { recordEvent } from '../api/events'
import type { Product } from '../types/catalog'
import type { Cart } from '../types/commerce'
import { notifyCartChanged } from '../utils/guestCart'
import { catalogApi } from '../api/catalog'

vi.mock('../api/commerce', () => ({ cartApi: { get: vi.fn(), add: vi.fn(), update: vi.fn(), remove: vi.fn() } }))
vi.mock('../api/events', () => ({ recordEvent: vi.fn() }))
vi.mock('../api/catalog', () => ({ catalogApi: { detail: vi.fn(), variantMetadata: vi.fn() } }))
vi.mock('../api/cartRecommendations', () => ({ fetchCartRecommendations: async () => ({ products: [], presentation: { recommendations: [] } }), fetchBestsellers: async () => ({ products: [], title: 'Sales', presentation: { recommendations: [] } }) }))
const product: Product = { id: 'p', name: 'Áo', slug: 'ao', status: 'ACTIVE', basePrice: 100,
  avgRating: 0, reviewCount: 0, totalSold: 0, createdAt: '', category: { id: 'c', name: '', slug: '', active: true, sortOrder: 0 },
  brand: { id: 'b', name: '', slug: '', active: true }, variants: [{ id: 'v', sku: 'WHITE-M', color: 'Trắng', size: 'M', price: 100, active: true }], images: [], tags: [] }
function cart(quantity: number): Cart {
  return { subtotal: quantity * 100, items: quantity ? [{ id: 'line', variantId: 'v', productId: 'p', productName: 'Áo', productSlug: 'ao',
    sku: 'WHITE-M', size: 'M', color: 'Trắng', imageUrl: null, unitPrice: 100, quantity, availableQuantity: 10, lineTotal: quantity * 100, available: true }] : [] }
}
function deferred<T>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>(done => { resolve = done })
  return { promise, resolve }
}
let identity: string | null
function wrapper({ children }: { children: ReactNode }) {
  const auth: AuthState = { userId: identity, authenticated: !!identity, ready: true, roles: [], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
  return <MemoryRouter><AuthContext.Provider value={auth}><CartProvider>{children}</CartProvider></AuthContext.Provider></MemoryRouter>
}
beforeEach(() => { vi.resetAllMocks(); localStorage.clear(); identity = 'account-a'; vi.mocked(cartApi.get).mockResolvedValue(cart(0)); vi.mocked(catalogApi.variantMetadata).mockResolvedValue([]) })
afterEach(() => { cleanup(); vi.unstubAllGlobals() })

describe('shared cart state', () => {
  it('uses the accepted account line price and metadata in the confirmation', async () => {
    const accepted = cart(2)
    accepted.subtotal = 250
    accepted.items[0] = { ...accepted.items[0], productName: 'Áo cập nhật', unitPrice: 125, lineTotal: 250 }
    vi.mocked(cartApi.add).mockResolvedValue(accepted)
    const { result } = renderHook(useCart, { wrapper })
    await act(async () => { await result.current.add(product, product.variants[0], 2, 'catalog') })
    expect(result.current.addition).toMatchObject({ product: { name: 'Áo cập nhật' }, variant: { price: 125 }, quantityAdded: 2 })
    expect(result.current.subtotal).toBe(250)
  })
  it('hydrates v2 color and size in one bounded metadata request while preserving quantity and merge data', async () => {
    identity = null
    localStorage.setItem('hcl_guest_cart', JSON.stringify({ version: 2, items: [{ variantId: 'v', quantity: 3, addedAt: '2026-10-01T00:00:00Z', productName: 'Old', price: 100, thumbnailUrl: null }] }))
    vi.mocked(catalogApi.variantMetadata).mockResolvedValue([{ variantId: 'v', productId: 'p', productSlug: 'ao', productName: 'Áo', sku: 'WHITE-M', color: 'Trắng', size: 'M', imageUrl: null, price: 100 }])
    const { result } = renderHook(useCart, { wrapper })
    await waitFor(() => expect(result.current.guestCart.items[0]).toMatchObject({ color: 'Trắng', size: 'M', quantity: 3, productId: 'p' }))
    expect(catalogApi.variantMetadata).toHaveBeenCalledExactlyOnceWith(['v'])
    expect(recordEvent).not.toHaveBeenCalled()
  })
  it('commits mutation response, rejects duplicate pending clicks, and records accepted request quantity', async () => {
    vi.mocked(cartApi.get).mockResolvedValue(cart(1))
    const response = deferred<Cart>()
    vi.mocked(cartApi.add).mockReturnValue(response.promise)
    const { result } = renderHook(useCart, { wrapper })
    await waitFor(() => expect(result.current.totalQuantity).toBe(1))
    let addition!: ReturnType<typeof result.current.add>
    act(() => { addition = result.current.add(product, product.variants[0], 2, 'catalog') })
    await expect(result.current.add(product, product.variants[0], 2, 'catalog')).rejects.toMatchObject({ errorCode: 'CART_MUTATION_PENDING' })
    // Another tab can have changed quantity from the stale initial 1 to 5.
    let accepted
    await act(async () => { response.resolve(cart(7)); accepted = await addition })
    expect(accepted).toMatchObject({ quantityAdded: 2, cart: cart(7) })
    expect(result.current.totalQuantity).toBe(7)
    expect(result.current.subtotal).toBe(700)
    expect(recordEvent).toHaveBeenCalledExactlyOnceWith('ADD_TO_CART', 'p', { source: 'catalog', variantId: 'v' })
    expect(cartApi.add).toHaveBeenCalledTimes(1)
    expect(cartApi.get).toHaveBeenCalledTimes(1)
  })

  it('does not let an older GET replace a newer successful mutation', async () => {
    const oldGet = deferred<Cart>()
    vi.mocked(cartApi.get).mockReturnValue(oldGet.promise)
    vi.mocked(cartApi.add).mockResolvedValue(cart(2))
    const { result } = renderHook(useCart, { wrapper })
    await act(async () => { await result.current.add(product, product.variants[0], 2, 'catalog') })
    await act(async () => { oldGet.resolve(cart(0)); await oldGet.promise })
    expect(result.current.totalQuantity).toBe(2)
  })

  it('clears account data immediately and ignores its response after account switch', async () => {
    const oldAdd = deferred<Cart>()
    vi.mocked(cartApi.get).mockResolvedValue(cart(1))
    vi.mocked(cartApi.add).mockReturnValue(oldAdd.promise)
    const { result, rerender } = renderHook(useCart, { wrapper })
    await waitFor(() => expect(result.current.totalQuantity).toBe(1))
    let addition!: Promise<unknown>
    act(() => { addition = result.current.add(product, product.variants[0], 2, 'catalog').catch(cause => cause) })
    identity = 'account-b'
    const newGet = deferred<Cart>()
    vi.mocked(cartApi.get).mockReturnValue(newGet.promise)
    rerender()
    expect(result.current.totalQuantity).toBe(0)
    await act(async () => { oldAdd.resolve(cart(3)); await addition })
    expect(recordEvent).not.toHaveBeenCalled()
    expect(result.current.totalQuantity).toBe(0)
    await act(async () => { newGet.resolve(cart(0)); await newGet.promise })
    expect(result.current.pending).toBe(false)
  })

  it('returns actual guest increase and never records a full-cart or failed-storage addition', async () => {
    identity = null
    const { result } = renderHook(useCart, { wrapper })
    await act(async () => { await result.current.add(product, product.variants[0], 9, 'catalog') })
    await act(async () => {
      expect(await result.current.add(product, product.variants[0], 2, 'catalog')).toMatchObject({ quantityAdded: 1, reachedLimit: true })
    })
    await act(async () => { await expect(result.current.add(product, product.variants[0], 1, 'catalog')).rejects.toMatchObject({ errorCode: 'CART_QUANTITY_LIMIT' }) })
    expect(recordEvent).toHaveBeenCalledTimes(2)
    vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => { throw new DOMException('Storage blocked') } })
    await act(async () => { await expect(result.current.add(product, product.variants[0], 1, 'catalog')).rejects.toMatchObject({ errorCode: 'CART_STORAGE_FAILED' }) })
    expect(recordEvent).toHaveBeenCalledTimes(2)
    expect(result.current.totalQuantity).toBe(10)
  })

  it('reloads shared state on a legacy cart-change notification', async () => {
    const { result } = renderHook(useCart, { wrapper })
    await waitFor(() => expect(cartApi.get).toHaveBeenCalledTimes(1))
    vi.mocked(cartApi.get).mockResolvedValue(cart(4))
    act(() => notifyCartChanged())
    await waitFor(() => expect(result.current.totalQuantity).toBe(4))
  })
  it('does not resurrect a popup or accept an old response after A to B to A', async () => {
    const oldAdd = deferred<Cart>()
    vi.mocked(cartApi.add).mockReturnValue(oldAdd.promise)
    const { result, rerender } = renderHook(useCart, { wrapper })
    await waitFor(() => expect(result.current.loading).toBe(false))
    let addition!: Promise<unknown>
    act(() => { addition = result.current.add(product, product.variants[0], 1, 'catalog').catch(cause => cause) })
    identity = 'account-b'; rerender()
    identity = 'account-a'; rerender()
    await act(async () => { oldAdd.resolve(cart(9)); await addition })
    expect(result.current.totalQuantity).toBe(0)
    expect(result.current.addition).toBeNull()
    expect(recordEvent).not.toHaveBeenCalled()
  })
})
