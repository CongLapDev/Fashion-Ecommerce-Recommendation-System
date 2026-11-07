import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { cartApi } from '../api/commerce'
import { executeSingleFlightRefresh, tokens } from '../api/client'
import { fetchCartRecommendations } from '../api/cartRecommendations'
const pair = { accessToken: 'fixture-access', refreshToken: 'fixture-refresh', tokenType: 'Bearer', expiresIn: 900 }
beforeEach(() => { localStorage.clear(); sessionStorage.clear(); tokens.clear('LOGOUT') })
afterEach(() => { tokens.clear('LOGOUT'); vi.unstubAllGlobals() })
it('does not refresh/replay a cart mutation after a 401', async () => {
  tokens.set(pair, true)
  const request = vi.fn().mockResolvedValue(new Response(JSON.stringify({ errorCode: 'INVALID_OR_EXPIRED_TOKEN' }), { status: 401 }))
  vi.stubGlobal('fetch', request)
  await expect(cartApi.add('variant', 1)).rejects.toMatchObject({ status: 401 })
  expect(request).toHaveBeenCalledTimes(1)
})
it('adds the session header to the new public cart recommendation endpoint', async () => {
  const request = vi.fn().mockResolvedValue(new Response(JSON.stringify({ data: { products: [], presentation: { recommendations: [] } } }), { status: 200 }))
  vi.stubGlobal('fetch', request)
  await fetchCartRecommendations({ placement: 'CART', guestVariantIds: [], guestExclusionVariantIds: [], limit: 8 }, new AbortController().signal)
  expect(request.mock.calls[0][1].headers.get('X-Session-Id')).toMatch(/^[a-f0-9-]{36}$/)
})
it('does not let a late refresh restore authentication after local logout', async () => {
  tokens.set(pair, true)
  let finish!: (response: Response) => void
  vi.stubGlobal('fetch', vi.fn().mockImplementation(() => new Promise(resolve => { finish = resolve })))
  const refresh = executeSingleFlightRefresh()
  tokens.clear('LOGOUT')
  finish(new Response(JSON.stringify({ data: { ...pair, accessToken: 'late-access', refreshToken: 'late-refresh' } }), { status: 200 }))
  expect(await refresh).toBeNull()
  expect(tokens.access()).toBeNull()
  expect(tokens.refresh()).toBeNull()
})
