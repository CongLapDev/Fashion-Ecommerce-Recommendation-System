import { afterEach, expect, it, vi } from 'vitest'
import { sendTelemetry } from '../api/recommendationTelemetry'
import { tokens } from '../api/client'
const event = { renderId: 'render', productId: 'product', token: 'metadata', eventType: 'CLICK' as const, implicit: true }
function login(id: string, roles = ['ROLE_CUSTOMER']) { tokens.set({ accessToken: `header.${btoa(JSON.stringify({ sub: id, roles }))}.signature`, refreshToken: 'fixture', tokenType: 'Bearer', expiresIn: 900 }, true) }
afterEach(() => { tokens.clear('LOGOUT'); vi.unstubAllGlobals(); vi.useRealTimers() })
it('drops queued events after account switch/logout and never sends Admin telemetry', async () => {
  const fetch = vi.fn(); vi.stubGlobal('fetch', fetch)
  login('other'); await sendTelemetry('customer', [event]); tokens.clear('LOGOUT'); await sendTelemetry('customer', [event])
  login('customer', ['ROLE_CUSTOMER', 'ROLE_ADMIN']); await sendTelemetry('customer', [event]); expect(fetch).not.toHaveBeenCalled()
})
it('uses JWT keepalive without auth refresh and retries transient failure with the same idempotency keys', async () => {
  vi.useFakeTimers(); login('customer')
  const fetch = vi.fn().mockRejectedValueOnce(new TypeError('offline')).mockResolvedValueOnce(new Response(JSON.stringify({ success: true, data: { accepted: 1 } }), { status: 200 }))
  vi.stubGlobal('fetch', fetch)
  const pending = sendTelemetry('customer', [event]); await vi.advanceTimersByTimeAsync(800); await pending
  expect(fetch).toHaveBeenCalledTimes(2)
  expect(fetch.mock.calls[0][1].keepalive).toBe(true)
  expect(fetch.mock.calls[0][1].body).toBe(fetch.mock.calls[1][1].body)
  expect(new Headers(fetch.mock.calls[0][1].headers).get('Authorization')).toContain('Bearer ')
})
it('does not retry signature rejection or trigger login refresh', async () => {
  login('customer'); const fetch = vi.fn().mockResolvedValue(new Response(JSON.stringify({ error: { code: 'TELEMETRY_TOKEN_INVALID' } }), { status: 400 })); vi.stubGlobal('fetch', fetch)
  await sendTelemetry('customer', [event]); expect(fetch).toHaveBeenCalledTimes(1)
})
