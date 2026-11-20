import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { tokens } from '../api/client'
import { AuthProvider } from '../auth/AuthContext'
import { ProtectedRoute } from '../auth/ProtectedRoute'
import { LoginPage } from '../pages/LoginPage'

const pair = {
  accessToken: `header.${btoa(JSON.stringify({ sub: 'customer', roles: ['ROLE_CUSTOMER'] }))}.signature`,
  refreshToken: 'fixture-refresh', tokenType: 'Bearer', expiresIn: 900,
}
const response = (data: unknown) => new Response(JSON.stringify({ success: true, data }), { status: 200 })
const guestCart = { version: 2, items: [{ variantId: 'variant-1', quantity: 1, addedAt: '2026-10-26T00:00:00Z', productName: 'Áo', thumbnailUrl: null, price: 100000 }] }

function mount(pathname = '/login', state?: object) {
  return render(<MemoryRouter initialEntries={[{ pathname, state }]}><AuthProvider><Routes>
    <Route path="/login" element={<LoginPage />} />
    <Route path="/" element={<p>Trang chủ sản phẩm</p>} />
    <Route element={<ProtectedRoute />}><Route path="/account/profile" element={<p>Hồ sơ khách hàng</p>} /></Route>
  </Routes></AuthProvider></MemoryRouter>)
}

function submitLogin() {
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'customer@example.com' } })
  fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'fixture-password' } })
  fireEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))
}

beforeEach(() => {
  tokens.clear('LOGOUT'); sessionStorage.clear(); localStorage.clear()
  vi.stubGlobal('fetch', vi.fn(async () => response(pair)))
})
afterEach(() => { cleanup(); tokens.clear('LOGOUT'); vi.unstubAllGlobals() })

describe('Đăng nhập lại sau khi hết hạn phiên', () => {
  it('shows skipped merge items before leaving login', async () => {
    localStorage.setItem('hcl_guest_cart', JSON.stringify(guestCart))
    vi.mocked(fetch).mockImplementation(async url => String(url).endsWith('/v1/auth/login') ? response(pair) :
      response({ cart: { items: [], subtotal: 0 }, skippedItems: [{ variantId: 'variant-1', reason: 'OUT_OF_STOCK' }] }))
    mount('/login', { returnTo: '/' })
    submitLogin()
    expect(await screen.findByText(/1 biến thể không thể chuyển vào giỏ/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Kiểm tra giỏ hàng' })).toBeInTheDocument()
    expect(screen.queryByText('Trang chủ sản phẩm')).not.toBeInTheDocument()
    expect(localStorage.getItem('hcl_guest_cart')).toBeNull()
    fireEvent.click(screen.getByRole('button', { name: 'Tiếp tục' }))
    expect(await screen.findByText('Trang chủ sản phẩm')).toBeInTheDocument()
  })
  it('returns home after expiry redirects a protected page to login before the modal is clicked', async () => {
    tokens.set(pair)
    mount('/account/profile')
    act(() => tokens.clear())
    await screen.findByRole('button', { name: 'Đăng nhập lại' })
    await screen.findByLabelText('Email')
    fireEvent.click(screen.getByRole('button', { name: 'Đăng nhập lại' }))
    submitLogin()
    expect(await screen.findByText('Trang chủ sản phẩm')).toBeInTheDocument()
    expect(vi.mocked(fetch).mock.calls.filter(([url]) => String(url).endsWith('/v1/auth/login'))).toHaveLength(1)
  })

  it.each([undefined, { returnTo: '/login?expired=1#form' }])('returns home for a direct or self-referencing login: %j', async state => {
    mount('/login', state)
    submitLogin()
    expect(await screen.findByText('Trang chủ sản phẩm')).toBeInTheDocument()
    expect(fetch).toHaveBeenCalledTimes(1)
  })

  it('redirects an already authenticated visitor without another login request', async () => {
    tokens.set(pair)
    mount()
    expect(await screen.findByText('Trang chủ sản phẩm')).toBeInTheDocument()
    expect(fetch).not.toHaveBeenCalled()
  })

  it('shows cart-sync recovery and prevents a second login when merging fails', async () => {
    localStorage.setItem('hcl_guest_cart', JSON.stringify(guestCart))
    vi.mocked(fetch).mockImplementation(async url => String(url).endsWith('/v1/auth/login') ? response(pair) :
      new Response(JSON.stringify({ success: false, errorCode: 'NETWORK_UNAVAILABLE' }), { status: 503 }))
    mount()
    submitLogin()
    expect(await screen.findByText(/Đăng nhập thành công/)).toBeInTheDocument()
    fireEvent.submit(screen.getByLabelText('Email').closest('form')!)
    await waitFor(() => expect(vi.mocked(fetch).mock.calls.filter(([url]) => String(url).endsWith('/v1/auth/login'))).toHaveLength(1))
    fireEvent.click(screen.getByRole('button', { name: 'Tiếp tục xem sản phẩm' }))
    expect(await screen.findByText('Trang chủ sản phẩm')).toBeInTheDocument()
    expect(localStorage.getItem('hcl_guest_cart')).toBe(JSON.stringify(guestCart))
  })

  it('waits for cart merge, blocks duplicate submits, and clears the cart only after success', async () => {
    localStorage.setItem('hcl_guest_cart', JSON.stringify(guestCart))
    let completeMerge!: (response: Response) => void
    const pendingMerge = new Promise<Response>(resolve => { completeMerge = resolve })
    vi.mocked(fetch).mockImplementation(async url => String(url).endsWith('/v1/auth/login') ? response(pair) : pendingMerge)
    mount()
    submitLogin()
    await waitFor(() => expect(fetch).toHaveBeenCalledTimes(2))
    expect(screen.queryByText('Trang chủ sản phẩm')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Đang đăng nhập…' })).toBeDisabled()
    fireEvent.submit(screen.getByLabelText('Email').closest('form')!)
    expect(fetch).toHaveBeenCalledTimes(2)
    expect(localStorage.getItem('hcl_guest_cart')).not.toBeNull()
    await act(async () => completeMerge(response({ items: [] })))
    expect(await screen.findByText('Trang chủ sản phẩm')).toBeInTheDocument()
    expect(localStorage.getItem('hcl_guest_cart')).toBeNull()
  })

  it('retries cart merge without requesting another login and resumes the intended page', async () => {
    localStorage.setItem('hcl_guest_cart', JSON.stringify(guestCart))
    vi.mocked(fetch).mockResolvedValueOnce(response(pair))
      .mockRejectedValueOnce(new TypeError('Offline'))
      .mockResolvedValueOnce(response({ items: [] }))
    mount('/login', { returnTo: '/account/profile' })
    submitLogin()
    await screen.findByText(/Đăng nhập thành công/)
    fireEvent.click(screen.getByRole('button', { name: 'Thử đồng bộ giỏ hàng lại' }))
    expect(await screen.findByText('Hồ sơ khách hàng')).toBeInTheDocument()
    expect(fetch).toHaveBeenCalledTimes(3)
    expect(vi.mocked(fetch).mock.calls.filter(([url]) => String(url).endsWith('/v1/auth/login'))).toHaveLength(1)
    expect(localStorage.getItem('hcl_guest_cart')).toBeNull()
  })
})
