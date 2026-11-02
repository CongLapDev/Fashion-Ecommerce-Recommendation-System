import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { adminCatalogApi } from '../api/catalog'
import { adminOrderApi } from '../api/order'
import { getAdminUsers } from '../api/adminUser'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { AdminSearch } from '../components/admin/AdminSearch'
import type { Product, Page } from '../types/catalog'

vi.mock('../api/catalog', () => ({ adminCatalogApi: { products: vi.fn() } }))
vi.mock('../api/order', () => ({ adminOrderApi: { list: vi.fn() } }))
vi.mock('../api/adminUser', () => ({ getAdminUsers: vi.fn() }))
const auth: AuthState = { userId: 'admin-1', authenticated: true, ready: true, roles: ['ROLE_ADMIN'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
const product: Product = { id: 'product-1', name: 'Áo sơ mi', slug: 'ao-so-mi', status: 'DRAFT', basePrice: 100000, avgRating: 0, reviewCount: 0, totalSold: 0, createdAt: '', category: { id: 'c', name: 'Áo', slug: 'ao', active: true, sortOrder: 0 }, brand: { id: 'b', name: 'HCL', slug: 'hcl', active: true }, variants: [{ id: 'v', sku: 'DEMO-M', price: 100000, active: false }], images: [], tags: [] }
const order = { id: 'order-1', orderNumber: 'FS-SEARCH-01', recipientName: 'Khách đặt hàng', recipientPhone: '0901234567', itemQuantity: 1, status: 'PENDING' as const, paymentStatus: 'PENDING' as const, paymentMethod: 'COD' as const, shippingMethod: 'STANDARD', totalAmount: 130000, orderedAt: '' }
const user = { id: 'user-1', fullName: 'Khách tìm kiếm', email: 'search@example.test', avatarUrl: null, status: 'ACTIVE' as const, roles: ['ROLE_CUSTOMER'], emailVerified: true, createdAt: '', securityVersion: 0 }
const page = <T,>(content: T[]): Page<T> => ({ content, page: 0, size: 5, totalElements: content.length, totalPages: 1, last: true })
function Location() { const location = useLocation(); return <p data-testid="location">{location.pathname}{location.search}</p> }
function mount(value = auth) { return render(<AuthContext.Provider value={value}><MemoryRouter><AdminSearch /><Location /></MemoryRouter></AuthContext.Provider>) }
async function advance(time = 300) { await act(async () => { await vi.advanceTimersByTimeAsync(time) }) }
function input() { return screen.getByRole('combobox', { name: 'Từ khóa tìm kiếm quản trị' }) }
function open() { fireEvent.click(screen.getByRole('button', { name: 'Tìm kiếm quản trị' })) }
beforeEach(() => {
  vi.useFakeTimers(); vi.resetAllMocks()
  vi.mocked(adminCatalogApi.products).mockResolvedValue(page([product]))
  vi.mocked(adminOrderApi.list).mockResolvedValue(page([order]))
  vi.mocked(getAdminUsers).mockResolvedValue(page([user]))
})
afterEach(() => { cleanup(); vi.useRealTimers(); vi.restoreAllMocks() })

describe('Admin search palette', () => {
  it('focuses on click, Ctrl+K or Cmd+K and returns focus on Escape without requests for an empty query', () => {
    mount(); open(); expect(input()).toHaveFocus()
    fireEvent.keyDown(input(), { key: 'Escape' })
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tìm kiếm quản trị' })).toHaveFocus()
    fireEvent.keyDown(document, { key: 'k', ctrlKey: true }); expect(input()).toHaveFocus()
    fireEvent.keyDown(input(), { key: 'Escape' })
    fireEvent.keyDown(document, { key: 'k', metaKey: true }); expect(input()).toHaveFocus()
    expect(adminCatalogApi.products).not.toHaveBeenCalled()
  })

  it('debounces 300ms and requests at most five per group with abort signals', async () => {
    mount(); open()
    fireEvent.change(input(), { target: { value: 'á' } }); await advance(200)
    fireEvent.change(input(), { target: { value: 'áo' } }); await advance(299)
    expect(adminCatalogApi.products).not.toHaveBeenCalled()
    await advance(1)
    expect(adminCatalogApi.products).toHaveBeenCalledWith(0, 5, 'áo', expect.any(AbortSignal))
    expect(adminOrderApi.list).toHaveBeenCalledWith({ search: 'áo', page: 0, size: 5 }, expect.any(AbortSignal))
    expect(getAdminUsers).toHaveBeenCalledWith({ search: 'áo', page: 0, size: 5 }, expect.any(AbortSignal))
    expect(screen.getAllByRole('option')).toHaveLength(3)
    expect(screen.getByText('DEMO-M')).toBeInTheDocument()
    expect(screen.getByText('Bản nháp')).toBeInTheDocument()
  })

  it('navigates to the product editor on click and to an order with ArrowDown/Enter', async () => {
    mount(); open(); fireEvent.change(input(), { target: { value: 'search' } }); await advance()
    fireEvent.click(screen.getByRole('option', { name: /Áo sơ mi/ }))
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/catalog/products/product-1/edit')
    open(); fireEvent.change(input(), { target: { value: 'search' } }); await advance()
    fireEvent.keyDown(input(), { key: 'ArrowDown' }); fireEvent.keyDown(input(), { key: 'ArrowDown' }); fireEvent.keyDown(input(), { key: 'Enter' })
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/orders?orderId=order-1')
  })

  it('uses ArrowUp to choose the final user and safely encodes its email filter', async () => {
    mount(); open(); fireEvent.change(input(), { target: { value: 'search' } }); await advance()
    fireEvent.keyDown(input(), { key: 'ArrowUp' }); fireEvent.keyDown(input(), { key: 'Enter' })
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/users?search=search%40example.test')
  })

  it('aborts superseded requests and ignores late results even if the server ignores abort', async () => {
    let resolveOld!: (value: Page<Product>) => void
    vi.mocked(adminCatalogApi.products).mockReturnValueOnce(new Promise(resolve => { resolveOld = resolve }))
      .mockResolvedValueOnce(page([{ ...product, name: 'Kết quả mới' }]))
    mount(); open(); fireEvent.change(input(), { target: { value: 'old' } }); await advance()
    const signal = vi.mocked(adminCatalogApi.products).mock.calls[0][3]!
    fireEvent.change(input(), { target: { value: 'new' } })
    expect(signal.aborted).toBe(true)
    await advance()
    await act(async () => resolveOld(page([{ ...product, name: 'Kết quả cũ' }])))
    expect(screen.getByText('Kết quả mới')).toBeInTheDocument()
    expect(screen.queryByText('Kết quả cũ')).not.toBeInTheDocument()
  })

  it('shows successful groups while another request is pending, then reports its timeout independently', async () => {
    vi.mocked(adminOrderApi.list).mockReturnValue(new Promise(() => {}))
    mount(); open(); fireEvent.change(input(), { target: { value: 'search' } }); await advance()
    expect(screen.getByText('Áo sơ mi')).toBeInTheDocument()
    expect(screen.getByText('Khách tìm kiếm')).toBeInTheDocument()
    await advance(8000)
    expect(screen.getByRole('alert')).toHaveTextContent('Đơn hàng: Tìm kiếm quá thời gian chờ')
    expect(screen.getAllByRole('option')).toHaveLength(2)
    vi.mocked(adminOrderApi.list).mockResolvedValue(page([order]))
    fireEvent.click(screen.getByRole('button', { name: 'Thử lại đơn hàng' })); await advance()
    expect(screen.getByText('FS-SEARCH-01')).toBeInTheDocument()
    expect(adminCatalogApi.products).toHaveBeenCalledTimes(1)
    expect(getAdminUsers).toHaveBeenCalledTimes(1)
  })

  it('retains the highlighted item when earlier groups finish later', async () => {
    let resolveProduct!: (value: Page<Product>) => void
    vi.mocked(adminCatalogApi.products).mockReturnValueOnce(new Promise(resolve => { resolveProduct = resolve }))
    mount(); open(); fireEvent.change(input(), { target: { value: 'search' } }); await advance()
    fireEvent.keyDown(input(), { key: 'ArrowDown' })
    await act(async () => resolveProduct(page([product])))
    fireEvent.keyDown(input(), { key: 'Enter' })
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/orders?orderId=order-1')
  })

  it('reports an empty search and cleans all timers/requests on close or unmount', async () => {
    vi.mocked(adminCatalogApi.products).mockResolvedValue(page([])); vi.mocked(adminOrderApi.list).mockResolvedValue(page([])); vi.mocked(getAdminUsers).mockResolvedValue(page([]))
    const view = mount(); open(); fireEvent.change(input(), { target: { value: 'missing' } }); await advance()
    expect(screen.getByRole('status')).toHaveTextContent('Không tìm thấy sản phẩm, đơn hàng hoặc người dùng nào')
    vi.mocked(adminOrderApi.list).mockReturnValue(new Promise(() => {}))
    fireEvent.change(input(), { target: { value: 'pending' } }); await advance()
    const calls = vi.mocked(adminOrderApi.list).mock.calls
    const signal = calls[calls.length - 1][1]!
    view.unmount(); await advance(0)
    expect(signal.aborted).toBe(true)
    expect(vi.getTimerCount()).toBe(0)
  })
})
