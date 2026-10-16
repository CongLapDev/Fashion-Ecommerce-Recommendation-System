import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../api/client'
import { getSessionId, rotateSessionId } from '../api/session'

const originalFetch = global.fetch

describe('behavior session', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  afterEach(() => {
    global.fetch = originalFetch
    vi.restoreAllMocks()
  })

  it('persists one UUID and rotates it on logout boundary', () => {
    const first = getSessionId()
    expect(getSessionId()).toBe(first)
    expect(first).toMatch(/^[0-9a-f-]{36}$/i)

    const rotated = rotateSessionId()
    expect(rotated).not.toBe(first)
    expect(getSessionId()).toBe(rotated)
  })

  it.each(['/v1/events', '/v1/recommendations', '/v1/recommendations?k=20', '/v1/auth/login', '/v1/auth/google'])(
    'sends X-Session-Id to behavior-aware endpoint %s',
    async (path) => {
      global.fetch = vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: async () => ({ success: true, data: { status: 'ok' }, message: 'ok' }),
      }) as typeof fetch

      const sessionId = getSessionId()
      await api(path, { method: 'POST', body: '{}' })

      const init = vi.mocked(global.fetch).mock.calls[0][1]
      expect(new Headers(init?.headers).get('X-Session-Id')).toBe(sessionId)
    }
  )

  it('does not send X-Session-Id to unrelated endpoints', async () => {
    global.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: { status: 'ok' }, message: 'ok' }),
    }) as typeof fetch

    await api('/v1/products')

    const init = vi.mocked(global.fetch).mock.calls[0][1]
    expect(new Headers(init?.headers).has('X-Session-Id')).toBe(false)
  })
})
