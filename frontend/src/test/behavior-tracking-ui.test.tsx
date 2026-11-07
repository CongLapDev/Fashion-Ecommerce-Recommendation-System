import { StrictMode, type ReactNode } from 'react'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { ProductDetailPage } from '../pages/ProductDetailPage'
import { ProductCard } from '../components/ProductCard'
import { CartProvider } from '../cart/CartProvider'
import { catalogApi } from '../api/catalog'
import { cartApi, wishlistApi } from '../api/commerce'
import { recordEvent } from '../api/events'
import type { Product } from '../types/catalog'
import { readRecentlyViewed } from '../utils/recentlyViewed'

vi.mock('../api/catalog', () => ({ catalogApi: { detail: vi.fn() } }))
vi.mock('../api/commerce', () => ({ cartApi: { get: vi.fn(), add: vi.fn() }, wishlistApi: { get: vi.fn(), add: vi.fn(), remove: vi.fn() } }))
vi.mock('../api/events', () => ({ recordEvent: vi.fn() }))
vi.mock('../api/cartRecommendations', () => ({ fetchCartRecommendations: async () => ({ products: [], presentation: { recommendations: [] } }), fetchBestsellers: async () => ({ products: [], title: 'Sales', presentation: { recommendations: [] } }) }))
vi.mock('../components/StoreLayout', () => ({ StoreLayout: ({ children }: { children: ReactNode }) => <>{children}</> }))
vi.mock('../components/ProductReviewsSection', () => ({ ProductReviewsSection: () => null }))
vi.mock('../components/RecommendationSection', () => ({ RecommendationSection: ({ contextProductId }: { contextProductId?: string }) =>
  <div data-testid="recommendation-context">{contextProductId}</div> }))

const product: Product = {
  id: 'p1', slug: 'shirt', name: 'Test Shirt', status: 'ACTIVE', basePrice: 100,
  avgRating: 4, reviewCount: 3, totalSold: 1, createdAt: '2026-10-15T00:00:00Z',
  category: { id: 'c1', slug: 'shirts', name: 'Shirts', active: true, sortOrder: 1 },
  brand: { id: 'b1', slug: 'brand', name: 'Brand', active: true },
  variants: [{ id: 'v1', sku: 'sku', size: 'M', price: 100, active: true }], images: [], tags: [],
}
const auth: AuthState = { userId: 'test-user', authenticated: true, ready: true, roles: ['ROLE_CUSTOMER'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
function page(authenticated = true, strict = false) {
  const tree = <AuthContext.Provider value={{ ...auth, authenticated }}><MemoryRouter initialEntries={['/products/shirt']}><CartProvider><Routes><Route path="/products/:slug" element={<ProductDetailPage />} /></Routes></CartProvider></MemoryRouter></AuthContext.Provider>
  return render(strict ? <StrictMode>{tree}</StrictMode> : tree)
}
describe('behavior tracking at successful UI actions', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    localStorage.clear()
    vi.mocked(catalogApi.detail).mockResolvedValue(product)
    vi.mocked(wishlistApi.get).mockResolvedValue({ items: [] })
    vi.mocked(cartApi.get).mockResolvedValue({ items: [], subtotal: 0 })
    vi.mocked(cartApi.add).mockResolvedValue({ items: [], subtotal: 0 })
    vi.mocked(wishlistApi.add).mockResolvedValue({} as Awaited<ReturnType<typeof wishlistApi.add>>)
    vi.mocked(wishlistApi.remove).mockResolvedValue(undefined)
  })
  afterEach(cleanup)
  it('waits for restored identity before saving local history and never copies it to guest after logout', async () => {
    const productId = '00000000-0000-0000-0000-000000000001'
    vi.mocked(catalogApi.detail).mockResolvedValue({ ...product, id: productId })
    let state = { ...auth, ready: false, authenticated: false, userId: null } as AuthState
    const tree = () => <AuthContext.Provider value={state}><MemoryRouter initialEntries={['/products/shirt']}><CartProvider><Routes><Route path="/products/:slug" element={<ProductDetailPage />} /></Routes></CartProvider></MemoryRouter></AuthContext.Provider>
    const view = render(tree())
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    expect(readRecentlyViewed(null)).toEqual([])
    state = { ...auth, ready: true }
    view.rerender(tree())
    await waitFor(() => expect(readRecentlyViewed(auth.userId).map(item => item.productId)).toEqual([productId]))
    state = { ...auth, ready: true, authenticated: false, userId: null }
    view.rerender(tree())
    expect(readRecentlyViewed(null)).toEqual([])
    expect(catalogApi.detail).toHaveBeenCalledTimes(1)
    expect(recordEvent).toHaveBeenCalledExactlyOnceWith('VIEW_PRODUCT', productId, { source: 'product-detail' })
  })
  it('shows image and name for each color and changes gallery before size selection', async () => {
    vi.mocked(catalogApi.detail).mockResolvedValue({ ...product, images: [{ id: 'general', imageUrl: 'https://cdn/general.jpg', primary: true, sortOrder: 0 }], variants: [
      { id: 'black-M', sku: 'BLACK-M', color: 'Đen', size: 'M', imageUrl: 'https://cdn/black.jpg', colorHex: '#000000', price: 100, active: true },
      { id: 'white-M', sku: 'WHITE-M', color: 'Trắng', size: 'M', imageUrl: 'https://legacy/white.jpg', colorHex: '#ffffff', price: 100, active: true },
      { id: 'blue-M', sku: 'BLUE-M', color: 'Xanh', size: 'M', price: 100, active: true },
    ] })
    page(); await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    const gallery = () => screen.getByRole('img', { name: 'Test Shirt — ảnh 1' })
    fireEvent.click(screen.getByRole('button', { name: 'Đen' }))
    await waitFor(() => expect(gallery()).toHaveAttribute('src', 'https://cdn/black.jpg'))
    expect(screen.getByRole('button', { name: 'Đen' }).querySelector('img')).toHaveAttribute('src', 'https://cdn/black.jpg')
    fireEvent.click(screen.getByRole('button', { name: 'Trắng' }))
    await waitFor(() => expect(gallery()).toHaveAttribute('src', 'https://legacy/white.jpg'))
    expect(screen.getByRole('button', { name: 'Thêm vào giỏ hàng' })).toBeDisabled()
    fireEvent.error(gallery())
    await waitFor(() => expect(gallery()).toHaveAttribute('src', 'https://cdn/general.jpg'))
    fireEvent.click(screen.getByRole('button', { name: 'Xanh' }))
    expect(screen.getByRole('button', { name: 'Xanh' })).toHaveTextContent('Xanh')
    expect(gallery()).toHaveAttribute('src', 'https://cdn/general.jpg')
  })
  it('sorts sizes for each color while retaining the correct variant for cart', async () => {
    vi.mocked(catalogApi.detail).mockResolvedValue({ ...product, variants: [
      ...['XL', 'S', 'M'].map(size => ({ id: `blue-${size}`, sku: `blue-${size}`, size, color: 'Xanh', price: 100, active: true })),
      ...['40', '36', '38'].map(size => ({ id: `black-${size}`, sku: `black-${size}`, size, color: 'Đen', price: 100, active: true })),
    ] })
    page()
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    const sizeButtons = () => within(screen.getByText('Kích cỡ').parentElement!).getAllByRole('button').map(button => button.textContent)
    fireEvent.click(screen.getByRole('button', { name: 'Xanh' }))
    expect(sizeButtons()).toEqual(['S', 'M', 'XL'])
    fireEvent.click(screen.getByRole('button', { name: 'M' }))
    const addButton = screen.getByRole('button', { name: 'Thêm vào giỏ hàng' })
    fireEvent.click(addButton)
    await waitFor(() => expect(cartApi.add).toHaveBeenCalledWith('blue-M', 1))
    fireEvent.click(await screen.findByRole('button', { name: 'Tiếp tục mua sắm' }))
    fireEvent.click(screen.getByRole('button', { name: 'Đen' }))
    expect(sizeButtons()).toEqual(['36', '38', '40'])
    expect(addButton).toBeDisabled()
  })
  it('records one VIEW with the real product ID under StrictMode', async () => {
    page(true, true)
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    expect(recordEvent).toHaveBeenCalledExactlyOnceWith('VIEW_PRODUCT', 'p1', { source: 'product-detail' })
  })
  it('mounts recommendation with real PDP context without awaiting the VIEW request', async () => {
    vi.mocked(recordEvent).mockImplementation(() => new Promise<void>(() => {}))
    page()
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    expect(screen.getByTestId('recommendation-context')).toHaveTextContent('p1')
  })
  it('does not record a failed detail load', async () => {
    vi.mocked(catalogApi.detail).mockRejectedValue(new Error('failed'))
    page()
    await screen.findByText('Không thể mở sản phẩm')
    expect(recordEvent).not.toHaveBeenCalled()
  })
  it('ignores a stale route response rather than recording the previous product', async () => {
    let resolveOld!: (p: Product) => void
    vi.mocked(catalogApi.detail).mockImplementationOnce(() => new Promise(resolve => { resolveOld=resolve }))
      .mockResolvedValueOnce({ ...product, id: 'p2', slug: 'next' })
    function Navigation() { const navigate=useNavigate(); return <button onClick={()=>navigate('/products/next')}>next</button> }
    render(<AuthContext.Provider value={auth}><MemoryRouter initialEntries={['/products/shirt']}><CartProvider><Navigation /><Routes><Route path="/products/:slug" element={<ProductDetailPage />} /></Routes></CartProvider></MemoryRouter></AuthContext.Provider>)
    fireEvent.click(screen.getByText('next'))
    await waitFor(()=>expect(recordEvent).toHaveBeenCalledWith('VIEW_PRODUCT','p2',{source:'product-detail'}))
    resolveOld(product)
    await waitFor(()=>expect(vi.mocked(recordEvent).mock.calls.filter(([,id])=>id==='p1')).toHaveLength(0))
  })
  it.each([true, false])('records one successful PDP CART for authenticated=%s', async authenticated => {
    page(authenticated)
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    fireEvent.click(screen.getByRole('button', { name: 'M' }))
    fireEvent.click(screen.getByRole('button', { name: 'Thêm vào giỏ hàng' }))
    await waitFor(() => expect(recordEvent).toHaveBeenCalledWith('ADD_TO_CART', 'p1', { source: 'product-detail', variantId: 'v1' }))
    expect(vi.mocked(recordEvent).mock.calls.filter(([type]) => type === 'ADD_TO_CART')).toHaveLength(1)
  })
  it('does not record a failed PDP CART', async () => {
    vi.mocked(cartApi.add).mockRejectedValue(new Error('failed'))
    page()
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    fireEvent.click(screen.getByRole('button', { name: 'M' }))
    fireEvent.click(screen.getByRole('button', { name: 'Thêm vào giỏ hàng' }))
    await waitFor(() => expect(cartApi.add).toHaveBeenCalled())
    expect(vi.mocked(recordEvent).mock.calls.filter(([type]) => type === 'ADD_TO_CART')).toHaveLength(0)
  })
  it('records WISHLIST on add but not on remove', async () => {
    page()
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    fireEvent.click(screen.getByRole('button', { name: /yêu thích/i }))
    await waitFor(() => expect(wishlistApi.add).toHaveBeenCalled())
    await waitFor(() => expect(recordEvent).toHaveBeenCalledWith('ADD_TO_WISHLIST', 'p1', { source: 'product-detail' }))
    fireEvent.click(await screen.findByRole('button', { name: /Đã lưu|Bỏ yêu thích/ }))
    await waitFor(() => expect(wishlistApi.remove).toHaveBeenCalled())
    expect(vi.mocked(recordEvent).mock.calls.filter(([type]) => type === 'ADD_TO_WISHLIST')).toHaveLength(1)
  })
  it.each(['guest', 'error'])('does not record WISHLIST for %s', async mode => {
    vi.mocked(wishlistApi.add).mockRejectedValue(new Error('failed'))
    page(mode !== 'guest')
    await screen.findByRole('heading', { name: 'Test Shirt', level: 1 })
    fireEvent.click(screen.getByRole('button', { name: /yêu thích/i }))
    await waitFor(() => expect(mode === 'guest' ? auth.requireAuth : wishlistApi.add).toHaveBeenCalled())
    expect(vi.mocked(recordEvent).mock.calls.filter(([type]) => type === 'ADD_TO_WISHLIST')).toHaveLength(0)
  })
  it.each([false, true])('quick-add records CART only on success (failed=%s)', async failed => {
    if (failed) vi.mocked(cartApi.add).mockRejectedValue(new Error('failed'))
    render(<AuthContext.Provider value={auth}><MemoryRouter><CartProvider><ProductCard product={product} /></CartProvider></MemoryRouter></AuthContext.Provider>)
    fireEvent.click(screen.getByRole('button', { name: 'Thêm nhanh +' }))
    await waitFor(() => expect(cartApi.add).toHaveBeenCalled())
    if (failed) expect(recordEvent).not.toHaveBeenCalled()
    else await waitFor(() => expect(recordEvent).toHaveBeenCalledExactlyOnceWith('ADD_TO_CART', 'p1', { source: 'catalog', variantId: 'v1' }))
  })
  it('quick-add tracks the resolved variant for guests without an authenticated mutation', async () => {
    render(<AuthContext.Provider value={{...auth,authenticated:false}}><MemoryRouter><CartProvider><ProductCard product={{...product,variants:[]}} /></CartProvider></MemoryRouter></AuthContext.Provider>)
    fireEvent.click(screen.getByRole('button',{name:'Thêm nhanh +'}))
    await waitFor(()=>expect(recordEvent).toHaveBeenCalledExactlyOnceWith('ADD_TO_CART','p1',{source:'catalog',variantId:'v1'}))
    expect(cartApi.add).not.toHaveBeenCalled()
  })
})
