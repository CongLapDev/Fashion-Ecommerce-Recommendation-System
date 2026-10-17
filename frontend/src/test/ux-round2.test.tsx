import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import { tokens } from '../api/client'
import { ScrollToTop } from '../components/ScrollToTop'
import { StoreLayout } from '../components/StoreLayout'
import { historyNoteLabel, paymentMethodLabel, paymentStatusLabel } from '../utils/orderLabels'

function createFakeToken(): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }))
  const payload = btoa(JSON.stringify({
    sub: 'user-1',
    roles: ['ROLE_CUSTOMER'],
    exp: Math.floor(Date.now() / 1000) + 3600,
  }))
  return `${header}.${payload}.signature`
}

function RouteSwitcher() {
  const navigate = useNavigate()
  return <button onClick={() => navigate('/products/sample-item')}>Mở sản phẩm</button>
}

describe('Storefront UX round 2', () => {
  const originalFetch = global.fetch

  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
  })

  afterEach(() => {
    global.fetch = originalFetch
    tokens.clear('LOGOUT')
    vi.restoreAllMocks()
  })

  it('localizes system order history and payment labels into Vietnamese', () => {
    expect(historyNoteLabel('ZaloPay payment confirmed', 'CONFIRMED'))
      .toBe('Thanh toán ZaloPay đã được xác nhận.')
    expect(historyNoteLabel('Updated by admin to SHIPPED', 'SHIPPED'))
      .toBe('Quản trị viên đã cập nhật trạng thái thành “Đang giao”.')
    expect(historyNoteLabel('Khách muốn đổi giờ nhận', 'CONFIRMED'))
      .toBe('Khách muốn đổi giờ nhận')
    expect(paymentMethodLabel('COD')).toBe('Thanh toán khi nhận hàng')
    expect(paymentStatusLabel('PAID')).toBe('Đã thanh toán')
  })

  it('shows the authenticated customer avatar instead of the account text label', async () => {
    tokens.set({
      accessToken: createFakeToken(),
      refreshToken: 'refresh-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })
    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      if (String(url).includes('/v1/users/me')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              email: 'nguyen@example.com',
              fullName: 'Nguyễn An',
              avatarUrl: 'https://cdn.example.com/avatar.jpg',
            },
          }),
        }
      }
      return {
        ok: true,
        status: 200,
        json: async () => ({ success: true, data: { items: [] } }),
      }
    })

    render(
      <MemoryRouter>
        <AuthProvider>
          <StoreLayout><main>Trang chủ</main></StoreLayout>
        </AuthProvider>
      </MemoryRouter>
    )

    const profileLink = await screen.findByRole('link', { name: 'Hồ sơ của Nguyễn An' })
    expect(profileLink.querySelector('img')).toHaveAttribute('src', 'https://cdn.example.com/avatar.jpg')
    expect(screen.queryByText('Tài khoản')).not.toBeInTheDocument()
  })

  it('resets the document to the top when navigating to another pathname', () => {
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined)
    render(
      <MemoryRouter initialEntries={['/']}>
        <ScrollToTop />
        <Routes>
          <Route path="/" element={<RouteSwitcher />} />
          <Route path="/products/:slug" element={<p>Chi tiết</p>} />
        </Routes>
      </MemoryRouter>
    )

    scrollTo.mockClear()
    fireEvent.click(screen.getByRole('button', { name: 'Mở sản phẩm' }))
    expect(scrollTo).toHaveBeenCalledWith({ top: 0, left: 0, behavior: 'auto' })
  })
})
