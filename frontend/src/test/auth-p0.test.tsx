import { describe, it, expect, beforeEach, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, waitFor, act } from '@testing-library/react'
import { MemoryRouter, Routes, Route, useLocation } from 'react-router-dom'
import { api, tokens, subscribeAuthEvents } from '../api/client'
import { AuthProvider } from '../auth/AuthContext'
import { useAuth } from '../auth/auth-context'
import { ProtectedRoute } from '../auth/ProtectedRoute'
import { LoginPage } from '../pages/LoginPage'

// Helper to construct a mock JWT with given roles
function createFakeToken(roles: string[] = ['ROLE_CUSTOMER']): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }))
  const payload = btoa(JSON.stringify({ sub: 'user-1', roles, exp: Math.floor(Date.now() / 1000) + 3600 }))
  return `${header}.${payload}.signature`
}

describe('P0 Auth & Session Expiration Hardening', () => {
  const originalFetch = global.fetch

  beforeEach(() => {
    sessionStorage.clear()
    localStorage.clear()
    vi.restoreAllMocks()
  })

  afterEach(() => {
    global.fetch = originalFetch
  })

  it('3 protected requests concurrently returning 401 create exactly 1 refresh request and all retry successfully', async () => {
    tokens.set({
      accessToken: 'old-access-token',
      refreshToken: 'valid-refresh-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })

    let refreshCallCount = 0
    let endpointACalls = 0
    let endpointBCalls = 0
    let endpointCCalls = 0

    global.fetch = vi.fn().mockImplementation(async (url: string, init?: RequestInit) => {
      const urlStr = String(url)

      if (urlStr.endsWith('/v1/auth/refresh')) {
        refreshCallCount++
        // Simulate a slight delay to ensure concurrency
        await new Promise(r => setTimeout(r, 20))
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              accessToken: 'new-access-token',
              refreshToken: 'new-refresh-token',
              tokenType: 'Bearer',
              expiresIn: 3600,
            },
          }),
        }
      }

      const headers = new Headers(init?.headers)
      const authHeader = headers.get('Authorization')

      if (urlStr.endsWith('/v1/test/a')) {
        endpointACalls++
        if (authHeader === 'Bearer old-access-token') {
          return { ok: false, status: 401, json: async () => ({ success: false, errorCode: 'UNAUTHORIZED' }) }
        }
        return { ok: true, status: 200, json: async () => ({ success: true, data: 'result A' }) }
      }

      if (urlStr.endsWith('/v1/test/b')) {
        endpointBCalls++
        if (authHeader === 'Bearer old-access-token') {
          return { ok: false, status: 401, json: async () => ({ success: false, errorCode: 'UNAUTHORIZED' }) }
        }
        return { ok: true, status: 200, json: async () => ({ success: true, data: 'result B' }) }
      }

      if (urlStr.endsWith('/v1/test/c')) {
        endpointCCalls++
        if (authHeader === 'Bearer old-access-token') {
          return { ok: false, status: 401, json: async () => ({ success: false, errorCode: 'UNAUTHORIZED' }) }
        }
        return { ok: true, status: 200, json: async () => ({ success: true, data: 'result C' }) }
      }

      return { ok: true, status: 200, json: async () => ({ success: true, data: null }) }
    })

    const [resA, resB, resC] = await Promise.all([
      api<string>('/v1/test/a'),
      api<string>('/v1/test/b'),
      api<string>('/v1/test/c'),
    ])

    expect(resA).toBe('result A')
    expect(resB).toBe('result B')
    expect(resC).toBe('result C')
    expect(refreshCallCount).toBe(1) // Single flight: only 1 call to /v1/auth/refresh
    expect(endpointACalls).toBe(2)
    expect(endpointBCalls).toBe(2)
    expect(endpointCCalls).toBe(2)
    expect(tokens.access()).toBe('new-access-token')
  })

  it('Refresh failure clears session once and emits SESSION_EXPIRED only once', async () => {
    tokens.set({
      accessToken: 'expired-access-token',
      refreshToken: 'invalid-refresh-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })

    let refreshCalls = 0
    let sessionExpiredEvents = 0

    const unsubscribe = subscribeAuthEvents(event => {
      if (event.type === 'SESSION_EXPIRED') sessionExpiredEvents++
    })

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/refresh')) {
        refreshCalls++
        await new Promise(r => setTimeout(r, 10))
        return {
          ok: false,
          status: 401,
          json: async () => ({ success: false, errorCode: 'INVALID_REFRESH_TOKEN' }),
        }
      }
      return {
        ok: false,
        status: 401,
        json: async () => ({ success: false, errorCode: 'UNAUTHORIZED' }),
      }
    })

    const results = await Promise.allSettled([
      api('/v1/test/x'),
      api('/v1/test/y'),
      api('/v1/test/z'),
    ])

    unsubscribe()

    expect(results.every(r => r.status === 'rejected')).toBe(true)
    expect(refreshCalls).toBe(1)
    expect(sessionExpiredEvents).toBe(1)
    expect(tokens.access()).toBeNull()
    expect(tokens.refresh()).toBeNull()
  })

  it('Does not refresh auth endpoints (/v1/auth/...) through refresh interceptor and does not retry infinitely', async () => {
    tokens.set({
      accessToken: 'some-token',
      refreshToken: 'some-refresh',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })

    let refreshCalled = false
    let loginCalled = 0

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/refresh')) {
        refreshCalled = true
        return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
      }
      if (urlStr.endsWith('/v1/auth/login')) {
        loginCalled++
        return { ok: false, status: 401, json: async () => ({ success: false, errorCode: 'INVALID_CREDENTIALS' }) }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: null }) }
    })

    await expect(api('/v1/auth/login', { method: 'POST' })).rejects.toThrow()
    expect(refreshCalled).toBe(false)
    expect(loginCalled).toBe(1) // called exactly once, no retry
  })

  it('AuthContext switches authenticated from true to false and displays SessionExpiredModal once upon session expiration', async () => {
    const fakeToken = createFakeToken()
    tokens.set({
      accessToken: fakeToken,
      refreshToken: 'active-refresh',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })

    function DummyConsumer() {
      const { authenticated } = useAuth()
      return (
        <div>
          <span data-testid="auth-status">{authenticated ? 'LOGGED_IN' : 'GUEST'}</span>
        </div>
      )
    }

    render(
      <MemoryRouter initialEntries={['/account/profile']}>
        <AuthProvider>
          <DummyConsumer />
        </AuthProvider>
      </MemoryRouter>
    )

    expect(screen.getByTestId('auth-status')).toHaveTextContent('LOGGED_IN')

    // Simulate session expiration from api client
    act(() => {
      tokens.clear('EXPIRED')
    })

    await waitFor(() => {
      expect(screen.getByTestId('auth-status')).toHaveTextContent('GUEST')
    })

    // Modal must be visible
    expect(screen.getByText('Phiên đăng nhập đã hết hạn')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng đăng nhập lại để tiếp tục.')).toBeInTheDocument()
    expect(screen.getAllByText('Phiên đăng nhập đã hết hạn').length).toBe(1)
  })

  it('Guest clicking Wishlist or requireAuth opens dialog before calling API', async () => {
    tokens.clear('LOGOUT')

    let apiCalled = false
    global.fetch = vi.fn().mockImplementation(async () => {
      apiCalled = true
      return { ok: true, status: 200, json: async () => ({ success: true, data: [] }) }
    })

    function WishlistTrigger() {
      const { requireAuth } = useAuth()
      return (
        <button
          type="button"
          onClick={() => {
            if (!requireAuth({ intent: 'wishlist' })) {
              return
            }
            void api('/v1/commerce/wishlist')
          }}
        >
          Lưu yêu thích
        </button>
      )
    }

    render(
      <MemoryRouter initialEntries={['/products/sample-item']}>
        <AuthProvider>
          <WishlistTrigger />
        </AuthProvider>
      </MemoryRouter>
    )

    fireEvent.click(screen.getByText('Lưu yêu thích'))

    // Dialog opens immediately
    expect(screen.getByText('Bạn cần đăng nhập')).toBeInTheDocument()
    expect(screen.getByText('Đăng nhập để lưu sản phẩm yêu thích.')).toBeInTheDocument()
    // No protected API was invoked
    expect(apiCalled).toBe(false)
  })

  it('Refresh returning 500 preserves tokens and does NOT emit SESSION_EXPIRED', async () => {
    tokens.set({
      accessToken: 'old-access-token',
      refreshToken: 'valid-refresh-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })

    let sessionExpiredEvents = 0
    const unsubscribe = subscribeAuthEvents(event => {
      if (event.type === 'SESSION_EXPIRED') sessionExpiredEvents++
    })

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/refresh')) {
        return {
          ok: false,
          status: 500,
          json: async () => ({ success: false, errorCode: 'SERVER_ERROR' }),
        }
      }
      return {
        ok: false,
        status: 401,
        json: async () => ({ success: false, errorCode: 'UNAUTHORIZED' }),
      }
    })

    await expect(api('/v1/test/protected')).rejects.toThrow()
    unsubscribe()

    // Refresh token is NOT cleared on 500
    expect(tokens.refresh()).toBe('valid-refresh-token')
    // No SESSION_EXPIRED event emitted
    expect(sessionExpiredEvents).toBe(0)
  })

  it('Refresh failing due to network error preserves tokens and does NOT emit SESSION_EXPIRED', async () => {
    tokens.set({
      accessToken: 'old-access-token',
      refreshToken: 'valid-refresh-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })

    let sessionExpiredEvents = 0
    const unsubscribe = subscribeAuthEvents(event => {
      if (event.type === 'SESSION_EXPIRED') sessionExpiredEvents++
    })

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/refresh')) {
        throw new TypeError('Failed to fetch / Network disconnected')
      }
      return {
        ok: false,
        status: 401,
        json: async () => ({ success: false, errorCode: 'UNAUTHORIZED' }),
      }
    })

    await expect(api('/v1/test/protected')).rejects.toThrow()
    unsubscribe()

    // Refresh token is NOT cleared on network error
    expect(tokens.refresh()).toBe('valid-refresh-token')
    // No SESSION_EXPIRED event emitted
    expect(sessionExpiredEvents).toBe(0)
  })

  it.each([
    {
      label: 'backend 500',
      refreshResult: () => Promise.resolve({
        ok: false,
        status: 500,
        json: async () => ({ success: false, errorCode: 'SERVER_ERROR' }),
      }),
    },
    {
      label: 'network error',
      refreshResult: () => Promise.reject(new TypeError('Network disconnected')),
    },
  ])('Initial session restore preserves refresh token on $label', async ({ refreshResult }) => {
    tokens.clear('LOGOUT')
    localStorage.setItem('refreshToken', 'still-valid-refresh-token')
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    global.fetch = vi.fn().mockImplementation(refreshResult)

    function AuthStateProbe() {
      const auth = useAuth()
      return <div>{auth.ready ? 'Khôi phục hoàn tất' : 'Đang khôi phục'}</div>
    }

    render(
      <MemoryRouter>
        <AuthProvider>
          <AuthStateProbe />
        </AuthProvider>
      </MemoryRouter>
    )

    expect(await screen.findByText('Khôi phục hoàn tất')).toBeInTheDocument()
    expect(localStorage.getItem('refreshToken')).toBe('still-valid-refresh-token')
    expect(screen.queryByText('Phiên đăng nhập đã hết hạn')).not.toBeInTheDocument()
    warn.mockRestore()
  })

  it('Guest on / clicking Wishlist opens dialog, logs in via real LoginPage, and lands on /wishlist', async () => {
    tokens.clear('LOGOUT')

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/login')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              accessToken: createFakeToken(),
              refreshToken: 'new-refresh-token',
              tokenType: 'Bearer',
              expiresIn: 3600,
            },
          }),
        }
      }
      if (urlStr.includes('/cart')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: { items: [] } }) }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
    })

    function WishlistPage() {
      return <div>Trang danh sách yêu thích</div>
    }

    function HomeWithWishlistButton() {
      const { requireAuth } = useAuth()
      return (
        <div>
          <h1>Trang chủ</h1>
          <button
            onClick={() => {
              requireAuth({ intent: 'wishlist', returnTo: '/wishlist' })
            }}
          >
            Yêu thích
          </button>
        </div>
      )
    }

    render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider>
          <Routes>
            <Route path="/" element={<HomeWithWishlistButton />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/wishlist" element={<WishlistPage />} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    )

    // 1. Click Wishlist button on homepage
    fireEvent.click(screen.getByText('Yêu thích'))

    // 2. AuthRequiredDialog appears
    expect(await screen.findByText('Bạn cần đăng nhập')).toBeInTheDocument()
    const dialogLoginBtn = screen.getByRole('button', { name: 'Đăng nhập' })

    // 3. Click login button in dialog -> navigates to real LoginPage with returnTo = /wishlist
    fireEvent.click(dialogLoginBtn)

    // 4. Fill in real login form
    expect(await screen.findByText('Chào mừng trở lại')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'test@example.com' } })
    fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'password123' } })

    // 5. Submit real login form
    const submitBtn = screen.getByRole('button', { name: 'Đăng nhập' })
    fireEvent.click(submitBtn)

    // 6. Real LoginPage redirects to returnTo (/wishlist)
    await waitFor(() => {
      expect(screen.getByText('Trang danh sách yêu thích')).toBeInTheDocument()
    })
  })

  it('Guest clicking Account opens dialog, logs in via real LoginPage, and lands on /account/profile', async () => {
    tokens.clear('LOGOUT')

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/login')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              accessToken: createFakeToken(),
              refreshToken: 'new-refresh-token',
              tokenType: 'Bearer',
              expiresIn: 3600,
            },
          }),
        }
      }
      if (urlStr.includes('/cart')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: { items: [] } }) }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
    })

    function ProfilePage() {
      return <div>Trang hồ sơ cá nhân</div>
    }

    function HomeWithAccountButton() {
      const { requireAuth } = useAuth()
      return (
        <div>
          <button
            onClick={() => {
              requireAuth({ intent: 'account', returnTo: '/account/profile' })
            }}
          >
            Tài khoản
          </button>
        </div>
      )
    }

    render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider>
          <Routes>
            <Route path="/" element={<HomeWithAccountButton />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/account/profile" element={<ProfilePage />} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    )

    fireEvent.click(screen.getByText('Tài khoản'))
    expect(await screen.findByText('Bạn cần đăng nhập')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))

    expect(await screen.findByText('Chào mừng trở lại')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'test@example.com' } })
    fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'password123' } })
    fireEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))

    await waitFor(() => {
      expect(screen.getByText('Trang hồ sơ cá nhân')).toBeInTheDocument()
    })
  })

  it('Protected route preserves query and hash when redirected through real LoginPage', async () => {
    tokens.clear('LOGOUT')

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/login')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              accessToken: createFakeToken(),
              refreshToken: 'new-refresh-token',
              tokenType: 'Bearer',
              expiresIn: 3600,
            },
          }),
        }
      }
      if (urlStr.includes('/cart')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: { items: [] } }) }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
    })

    function ProtectedAccount() {
      const loc = useLocation()
      return <div>Hồ sơ cá nhân: {loc.pathname}{loc.search}{loc.hash}</div>
    }

    render(
      <MemoryRouter initialEntries={['/account/profile?tab=orders#section-2']}>
        <AuthProvider>
          <Routes>
            <Route element={<ProtectedRoute />}>
              <Route path="/account/profile" element={<ProtectedAccount />} />
            </Route>
            <Route path="/login" element={<LoginPage />} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    )

    // ProtectedRoute redirects guest to /login
    expect(await screen.findByText('Chào mừng trở lại')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'test@example.com' } })
    fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'password123' } })
    fireEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))

    await waitFor(() => {
      expect(screen.getByText('Hồ sơ cá nhân: /account/profile?tab=orders#section-2')).toBeInTheDocument()
    })
  })

  it('External return URL is rejected and falls back safely to /account/profile', async () => {
    tokens.clear('LOGOUT')

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.endsWith('/v1/auth/login')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              accessToken: createFakeToken(),
              refreshToken: 'new-refresh-token',
              tokenType: 'Bearer',
              expiresIn: 3600,
            },
          }),
        }
      }
      if (urlStr.includes('/cart')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: { items: [] } }) }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
    })

    function FallbackProfile() {
      return <div>Fallback Profile An Toàn</div>
    }

    render(
      <MemoryRouter initialEntries={[{ pathname: '/login', state: { returnTo: 'https://evil.example.com/steal-cookie' } }]}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/account/profile" element={<FallbackProfile />} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    )

    expect(await screen.findByText('Chào mừng trở lại')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'test@example.com' } })
    fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'password123' } })
    fireEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))

    // External URL rejected -> redirected to /account/profile
    await waitFor(() => {
      expect(screen.getByText('Fallback Profile An Toàn')).toBeInTheDocument()
    })
  })
})
