import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { CartProvider } from '../cart/CartProvider'
import { useCart } from '../cart/cart-context'
import { ProductCard } from '../components/ProductCard'
import { CartPage } from '../pages/CartPage'
import { recordEvent } from '../api/events'
import type { Product } from '../types/catalog'

vi.mock('../api/events', () => ({ recordEvent: vi.fn() }))
vi.mock('../api/cartRecommendations', () => ({ fetchCartRecommendations: async () => ({ products: [], presentation: { recommendations: [] } }), fetchBestsellers: async () => ({ products: [], title: 'Sales', presentation: { recommendations: [] } }) }))
vi.mock('../components/StoreLayout', () => ({ StoreLayout: ({ children }: { children: React.ReactNode }) => children }))
const product: Product = { id: 'p', name: 'Áo linen', slug: 'ao-linen', status: 'ACTIVE', basePrice: 100000,
  avgRating: 0, reviewCount: 0, totalSold: 1, createdAt: '', category: { id: 'c', name: '', slug: '', active: true, sortOrder: 0 },
  brand: { id: 'b', name: '', slug: '', active: true }, images: [], tags: [], variants: [
    { id: 'white-m', sku: 'WHITE-M', color: 'Trắng', size: 'M', price: 120000, imageUrl: '/white.jpg', active: true },
    { id: 'white-l', sku: 'WHITE-L', color: 'Trắng', size: 'L', price: 120000, imageUrl: '/white.jpg', active: true },
    { id: 'black-s', sku: 'BLACK-S', color: 'Đen', size: 'S', price: 100000, imageUrl: '/black.jpg', active: true },
  ] }
const guest: AuthState = { userId: null, authenticated: false, ready: true, roles: [], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
function Summary() { const cart = useCart(); return <p aria-label="Tổng giỏ chung">{cart.totalQuantity} / {cart.subtotal}</p> }
function mount(cart = false) {
  return render(<MemoryRouter initialEntries={[cart ? '/cart' : '/products']}><AuthContext.Provider value={guest}><CartProvider><Summary /><Routes>
    <Route path="/products" element={<ProductCard product={product} />} />
    <Route path="/cart" element={<><CartPage /><ProductCard product={product} /></>} />
  </Routes></CartProvider></AuthContext.Provider></MemoryRouter>)
}
beforeEach(() => { localStorage.clear(); vi.clearAllMocks() })
afterEach(cleanup)

it('opens selection without guessing a variant or recording an event; cancel restores focus and scroll', async () => {
  mount()
  const opener = screen.getByRole('button', { name: 'Thêm nhanh +' })
  opener.focus(); fireEvent.click(opener)
  const dialog = await screen.findByRole('dialog', { name: 'Chọn màu sắc và kích cỡ' })
  expect(within(dialog).getByRole('button', { name: 'Thêm vào giỏ hàng' })).toBeDisabled()
  expect(recordEvent).not.toHaveBeenCalled()
  expect(document.body.style.overflow).toBe('hidden')
  fireEvent.keyDown(dialog, { key: 'Escape' })
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(opener).toHaveFocus()
  expect(document.body.style.overflow).toBe('')
  expect(localStorage.getItem('hcl_guest_cart')).toBeNull()
})

it('resets an unavailable size on color change and confirms the actual variant, quantity and subtotal', async () => {
  mount()
  fireEvent.click(screen.getByRole('button', { name: 'Thêm nhanh +' }))
  const selector = await screen.findByRole('dialog')
  fireEvent.click(within(selector).getByRole('button', { name: 'Trắng' }))
  fireEvent.click(within(selector).getByRole('button', { name: 'M' }))
  fireEvent.click(within(selector).getByRole('button', { name: 'Đen' }))
  expect(within(selector).queryByRole('button', { name: 'M' })).not.toBeInTheDocument()
  expect(within(selector).getByRole('button', { name: 'Thêm vào giỏ hàng' })).toBeDisabled()
  expect(within(selector).getByRole('img', { name: 'Áo linen' })).toHaveAttribute('src', '/black.jpg')
  fireEvent.click(within(selector).getByRole('button', { name: 'Trắng' }))
  fireEvent.click(within(selector).getByRole('button', { name: 'M' }))
  fireEvent.click(within(selector).getByRole('button', { name: 'Tăng số lượng' }))
  fireEvent.click(within(selector).getByRole('button', { name: 'Thêm vào giỏ hàng' }))
  const confirmation = await screen.findByRole('dialog', { name: 'Đã thêm sản phẩm vào giỏ hàng' })
  expect(screen.getAllByRole('dialog')).toHaveLength(1)
  expect(within(confirmation).getByText('Trắng / M')).toBeInTheDocument()
  expect(within(confirmation).getByText(/Số lượng vừa thêm:/)).toHaveTextContent('2')
  expect(within(confirmation).getByRole('img', { name: 'Áo linen' })).toHaveAttribute('src', '/white.jpg')
  expect(screen.getByLabelText('Tổng giỏ chung')).toHaveTextContent('2 / 240000')
  expect(recordEvent).toHaveBeenCalledExactlyOnceWith('ADD_TO_CART', 'p', { source: 'catalog', variantId: 'white-m' })
  const close = within(confirmation).getByRole('button', { name: 'Đóng hộp thoại' })
  const last = within(confirmation).getByRole('button', { name: 'Tiếp tục mua sắm' })
  close.focus(); fireEvent.keyDown(close, { key: 'Tab', shiftKey: true }); expect(last).toHaveFocus()
  fireEvent.keyDown(last, { key: 'Tab' }); expect(close).toHaveFocus()
  fireEvent.click(last)
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

it('updates cart page and shared totals immediately when a card adds on the same route', async () => {
  mount(true)
  fireEvent.click(screen.getByRole('button', { name: 'Thêm nhanh +' }))
  const selector = await screen.findByRole('dialog')
  fireEvent.click(within(selector).getByRole('button', { name: 'Trắng' }))
  fireEvent.click(within(selector).getByRole('button', { name: 'M' }))
  fireEvent.click(within(selector).getByRole('button', { name: 'Thêm vào giỏ hàng' }))
  const confirmation = await screen.findByRole('dialog', { name: 'Đã thêm sản phẩm vào giỏ hàng' })
  fireEvent.click(within(confirmation).getByRole('button', { name: 'Tiếp tục mua sắm' }))
  expect(screen.getByText('Trắng / M')).toBeInTheDocument()
  expect(screen.getByLabelText('Tổng giỏ chung')).toHaveTextContent('1 / 120000')
  expect(screen.queryByText('Giỏ hàng đang chờ bạn')).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Tăng số lượng' }))
  await waitFor(() => expect(screen.getByLabelText('Tổng giỏ chung')).toHaveTextContent('2 / 240000'))
})
