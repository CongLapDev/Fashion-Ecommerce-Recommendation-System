import { cleanup, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, expect, it, vi } from 'vitest'
import { CartContext, type CartState } from '../cart/cart-context'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { CartPage } from '../pages/CartPage'
vi.mock('../components/StoreLayout', () => ({ StoreLayout: ({ children }: { children: React.ReactNode }) => children }))
vi.mock('../components/CartSuggestionSections', () => ({ CartSuggestionSections: () => null }))
vi.mock('../api/recentlyViewed', () => ({ fetchRecentlyViewed: async () => [] }))
const auth: AuthState = { userId: 'customer', authenticated: true, ready: true, roles: ['ROLE_CUSTOMER'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
function mount(overrides: Partial<CartState> = {}) {
  const value: CartState = { cart: { subtotal: 200, items: [{ id: 'line', variantId: 'v', productId: 'p', productName: 'Áo', productSlug: 'ao', sku: 'M', size: 'M', color: 'Trắng', imageUrl: null, unitPrice: 100, quantity: 2, availableQuantity: 10, lineTotal: 200, available: true }] },
    guestCart: { version: 3, items: [] }, totalQuantity: 2, subtotal: 200, revision: 1, pending: false, loading: false, error: '',
    addition: null, selection: null, dismissDialogs: vi.fn(), requestAdd: vi.fn(), reload: vi.fn(), add: vi.fn(), update: vi.fn(), remove: vi.fn(), ...overrides }
  return render(<MemoryRouter><AuthContext.Provider value={auth}><CartContext.Provider value={value}><CartPage /></CartContext.Provider></AuthContext.Provider></MemoryRouter>)
}
afterEach(cleanup)
it('renders the exact static warning before the cart without a CTA or alert behavior', () => {
  mount()
  const banner = screen.getByLabelText('Cảnh báo lừa đảo giao hàng')
  expect(within(banner).getByRole('heading', { name: 'CẢNH BÁO' })).toBeInTheDocument()
  expect(within(banner).getByText('LỪA ĐẢO GIAO HÀNG')).toBeInTheDocument()
  expect(banner.querySelector('p:last-child')).toHaveTextContent('TUYỆT ĐỐI KHÔNG chuyển khoản vào tài khoản lạ hoặc tài khoản cá nhân. Chỉ thanh toán tiền mặt khi trực tiếp nhận hàng.')
  expect(within(banner).queryByRole('link')).not.toBeInTheDocument()
  expect(within(banner).queryByRole('button')).not.toBeInTheDocument()
  expect(banner).not.toHaveAttribute('role', 'alert')
  expect(banner.compareDocumentPosition(screen.getByRole('heading', { name: 'Giỏ hàng' })) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  expect(screen.queryByText(/Cart không giữ hàng|giỏ chưa giữ hàng|Hoàn thiện phong cách/i)).not.toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Thanh toán' })).toHaveAttribute('href', '/checkout')
})
it.each([{ pending: true }, { loading: true }, { error: 'Không tải được giỏ.' }, { cart: { items: [], subtotal: 0 }, totalQuantity: 0 }])('prevents checkout for a transitional or invalid snapshot: %j', overrides => {
  mount(overrides)
  expect(screen.queryByRole('link', { name: 'Thanh toán' })).not.toBeInTheDocument()
  const button = screen.queryByRole('button', { name: 'Thanh toán' })
  if (button) expect(button).toBeDisabled()
})
