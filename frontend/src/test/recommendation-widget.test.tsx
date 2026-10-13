import { StrictMode } from 'react'
import { cleanup, render, renderHook, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import { fetchRecommendations } from '../api/recommendation'
import { tokens } from '../api/client'
import { useRecommendations } from '../hooks/useRecommendations'
import { RecommendationSection } from '../components/RecommendationSection'

const result = (ids: string[], source = 'personalized') => ({
  recommendations: ids.map(productId => ({ productId, baseScore: 0.8, finalScore: 0.9, source })),
  source, k: 12,
})
const response = (data: unknown, status = 200) => ({
  ok: status === 200, status, json: async () => ({ success: status === 200, data }),
})
const product = (id: string) => ({
  id, name: `Product ${id}`, slug: id, status: 'ACTIVE', basePrice: 100,
  avgRating: 0, reviewCount: 0, totalSold: 0, createdAt: '2026-10-14T00:00:00Z',
  category: { id: 'category', name: 'Category', slug: 'category', active: true, sortOrder: 1 },
  brand: { id: 'brand', name: 'Brand', slug: 'brand', active: true },
  variants: [], images: [], tags: [],
})

describe('recommendation best-effort widget', () => {
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
    tokens.clear('LOGOUT')
  })
  afterEach(() => { cleanup(); vi.unstubAllGlobals(); vi.restoreAllMocks() })

  it('preserves serving order and sends exclusion, JWT and session headers', async () => {
    const mock = vi.fn().mockResolvedValue(response(result(['b', 'a'])))
    vi.stubGlobal('fetch', mock)
    tokens.set({ accessToken: 'test-jwt', refreshToken: 'test-refresh', tokenType: 'Bearer', expiresIn: 900 }, true)
    expect((await fetchRecommendations({ excludeProductId: 'current', k: 12 })).recommendations.map(x => x.productId)).toEqual(['b', 'a'])
    const [url, options] = mock.mock.calls[0]
    expect(url).toContain('/v1/recommendations?excludeProductId=current&k=12')
    expect(options.headers.get('Authorization')).toBe('Bearer test-jwt')
    expect(options.headers.get('X-Session-Id')).toMatch(/^[a-f0-9-]{36}$/)
  })

  it.each([401, 429, 500])('hides errors %s without refresh or retry', async status => {
    const mock = vi.fn().mockResolvedValue(response(null, status))
    vi.stubGlobal('fetch', mock)
    localStorage.setItem('refreshToken', 'existing-refresh')
    const { result: hook } = renderHook(() => useRecommendations())
    await waitFor(() => expect(hook.current.loading).toBe(false))
    expect(hook.current.empty).toBe(true)
    expect(hook.current.productIds).toEqual([])
    expect(mock).toHaveBeenCalledTimes(1)
  })

  it('catches network errors', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('offline')))
    const { result: hook } = renderHook(() => useRecommendations())
    await waitFor(() => expect(hook.current.empty).toBe(true))
    expect(hook.current.source).toBeNull()
  })

  it('hides malformed responses without breaking the containing page', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response({ content: [] })))
    const { container } = widget()
    await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument())
    expect(container.querySelector('section')).toBeNull()
  })

  it('fetches once under StrictMode and does not refresh on rerender', async () => {
    const mock = vi.fn().mockResolvedValue(response(result(['b', 'a'])))
    vi.stubGlobal('fetch', mock)
    const { result: hook, rerender } = renderHook(() => useRecommendations(), {
      wrapper: ({ children }) => <StrictMode>{children}</StrictMode>,
    })
    await waitFor(() => expect(hook.current.productIds).toEqual(['b', 'a']))
    rerender()
    expect(mock).toHaveBeenCalledTimes(1)
  })

  it('ignores a stale response after PDP exclusion changes', async () => {
    let resolveOld!: (value: unknown) => void
    vi.stubGlobal('fetch', vi.fn()
      .mockImplementationOnce(() => new Promise(resolve => { resolveOld = resolve }))
      .mockResolvedValue(response(result(['new']))))
    const { result: hook, rerender } = renderHook(({ id }) => useRecommendations(id), { initialProps: { id: 'old' } })
    rerender({ id: 'new-current' })
    await waitFor(() => expect(hook.current.productIds).toEqual(['new']))
    resolveOld(response(result(['stale'])))
    await waitFor(() => expect(hook.current.loading).toBe(false))
    expect(hook.current.productIds).toEqual(['new'])
  })

  function widget(title?: string) {
    return render(<MemoryRouter><AuthProvider><RecommendationSection excludeProductId="current" title={title} /></AuthProvider></MemoryRouter>)
  }

  it('shows four skeletons then uses existing cards in serving order with trending label', async () => {
    let resolveRequest!: (value: unknown) => void
    vi.stubGlobal('fetch', vi.fn().mockImplementation((url: string) => url.includes('/recommendations')
      ? new Promise(resolve => { resolveRequest = resolve })
      : Promise.resolve(response(product(url.split('/').pop()!)))))
    widget()
    expect(screen.getByRole('status', { name: 'Đang tải gợi ý' }).children).toHaveLength(4)
    resolveRequest(response(result(['b', 'a'], 'trending')))
    await screen.findByRole('heading', { name: 'Product b' })
    expect(screen.getByRole('heading', { name: 'Xu hướng' })).toBeInTheDocument()
    expect(screen.getAllByRole('heading', { level: 3 }).map(x => x.textContent)).toEqual(['Product b', 'Product a'])
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
  })

  it('skips failed product details and defensively excludes the current product', async () => {
    const mock = vi.fn().mockImplementation((url: string) => {
      if (url.includes('/recommendations')) return Promise.resolve(response(result(['current', 'bad', 'good'], 'trending')))
      return Promise.resolve(response(product('good'), url.endsWith('/bad') ? 500 : 200))
    })
    vi.stubGlobal('fetch', mock)
    widget('Có thể bạn cũng thích')
    await screen.findByRole('heading', { name: 'Product good' })
    expect(screen.getByRole('heading', { name: 'Có thể bạn cũng thích' })).toBeInTheDocument()
    expect(screen.getByText('Xu hướng')).toBeInTheDocument()
    expect(screen.getAllByRole('heading', { level: 3 })).toHaveLength(1)
    expect(mock.mock.calls.some(([url]) => url.endsWith('/products/current'))).toBe(false)
  })

  it.each(['empty', 'detail-error'])('renders no section for %s', async mode => {
    vi.stubGlobal('fetch', vi.fn().mockImplementation((url: string) => Promise.resolve(url.includes('/recommendations')
      ? response(result(mode === 'empty' ? [] : ['bad'])) : response(null, 500))))
    const { container } = widget()
    await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument())
    expect(container.querySelector('section')).toBeNull()
  })
})
