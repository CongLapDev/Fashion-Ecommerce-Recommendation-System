import { StrictMode, type ReactNode } from 'react'
import { act, cleanup, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { useRecommendationTelemetry } from '../hooks/useRecommendationTelemetry'
import { sendTelemetry } from '../api/recommendationTelemetry'
import type { RecommendationResult } from '../api/recommendation'
vi.mock('../api/recommendationTelemetry')
const response: RecommendationResult = { source: 'personalized', k: 12, responseId: 'response', renderId: 'render', placement: 'HOME', recommendations: [{ productId: 'product', baseScore: 1, finalScore: 1, source: 'personalized', poolSource: 'PERSONALIZED', telemetryToken: 'signed-server-metadata', position: 1 }] }
const auth: AuthState = { userId: 'customer', roles: ['ROLE_CUSTOMER'], ready: true, authenticated: true, accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
const observers: { callback: IntersectionObserverCallback; observe: ReturnType<typeof vi.fn>; disconnect: ReturnType<typeof vi.fn> }[] = []
beforeEach(() => {
  vi.useFakeTimers(); vi.resetAllMocks(); observers.length = 0
  vi.mocked(sendTelemetry).mockResolvedValue()
  Object.defineProperty(document, 'hidden', { configurable: true, value: false })
  vi.stubGlobal('IntersectionObserver', class {
    observe = vi.fn(); unobserve = vi.fn(); disconnect = vi.fn()
    constructor(public callback: IntersectionObserverCallback) { observers.push(this) }
  })
})
afterEach(() => { cleanup(); vi.useRealTimers(); vi.unstubAllGlobals(); Object.defineProperty(document, 'hidden', { configurable: true, value: false }) })
function mount(state = auth, strict = false) {
  const wrapper = ({ children }: { children: ReactNode }) => <AuthContext.Provider value={state}>{strict ? <StrictMode>{children}</StrictMode> : children}</AuthContext.Provider>
  const hook = renderHook(({ data }) => useRecommendationTelemetry(data), { initialProps: { data: response }, wrapper })
  const card = document.createElement('div'); card.innerHTML = '<article><img class="product-img--primary"></article>'; document.body.append(card)
  const image = card.querySelector('img')!
  Object.defineProperty(image, 'complete', { configurable: true, value: true }); Object.defineProperty(image, 'naturalWidth', { configurable: true, value: 100 })
  act(() => hook.result.current.observe('product', card))
  function intersection(ratio: number) { act(() => observers[observers.length - 1]?.callback([{ target: card, intersectionRatio: ratio, isIntersecting: ratio > 0, boundingClientRect: card.getBoundingClientRect(), intersectionRect: card.getBoundingClientRect(), rootBounds: null, time: performance.now() }], {} as IntersectionObserver)) }
  return { ...hook, card, image, intersection }
}
const advance = (ms: number) => act(async () => { await vi.advanceTimersByTimeAsync(ms) })
it('requires 50% area for a continuous second, then sends one debounced impression', async () => {
  const h = mount(); h.intersection(0.5)
  await advance(999); expect(sendTelemetry).not.toHaveBeenCalled()
  await advance(251)
  expect(sendTelemetry).toHaveBeenCalledWith('customer', [expect.objectContaining({ renderId: 'render', productId: 'product', eventType: 'IMPRESSION', implicit: false })])
  h.intersection(1); await advance(2000); expect(sendTelemetry).toHaveBeenCalledTimes(1)
})
it('suspends background dwell for any covering dialog, while allowing its own cards', async () => {
  const h = mount(); h.intersection(1); await advance(600)
  const modal = document.createElement('div')
  modal.setAttribute('role', 'dialog'); modal.setAttribute('aria-modal', 'true')
  await act(async () => { document.body.append(modal) })
  await advance(1500)
  expect(sendTelemetry).not.toHaveBeenCalled()
  await act(async () => { modal.remove() })
  await advance(999); expect(sendTelemetry).not.toHaveBeenCalled()
  await advance(251); expect(sendTelemetry).toHaveBeenCalledTimes(1)
})
it('resets dwell on viewport exit instead of adding partial time', async () => {
  const h = mount(); h.intersection(0.6); await advance(600); h.intersection(0.49); await advance(1000)
  h.intersection(0.5); await advance(999); expect(sendTelemetry).not.toHaveBeenCalled(); await advance(251); expect(sendTelemetry).toHaveBeenCalledTimes(1)
})
it('resets dwell while hidden and waits a full second when visible again', async () => {
  const h = mount(); h.intersection(1); await advance(600)
  act(() => { Object.defineProperty(document, 'hidden', { configurable: true, value: true }); document.dispatchEvent(new Event('visibilitychange')) })
  await advance(2000); expect(sendTelemetry).not.toHaveBeenCalled()
  act(() => { Object.defineProperty(document, 'hidden', { configurable: true, value: false }); document.dispatchEvent(new Event('visibilitychange')) })
  await advance(999); expect(sendTelemetry).not.toHaveBeenCalled(); await advance(251); expect(sendTelemetry).toHaveBeenCalledTimes(1)
})
it('deduplicates fast clicks and flags the implicit impression for atomic server insertion', async () => {
  const h = mount(); act(() => { h.result.current.click('product'); h.result.current.click('product') }); await advance(250)
  expect(sendTelemetry).toHaveBeenCalledWith('customer', [expect.objectContaining({ eventType: 'CLICK', implicit: true })])
  h.intersection(1); await advance(2000); expect(sendTelemetry).toHaveBeenCalledTimes(1)
})
it('links a normal click to its queued impression and flushes on unmount', async () => {
  const h = mount(); h.intersection(1); await advance(1000)
  act(() => h.result.current.click('product')); h.unmount()
  expect(sendTelemetry).toHaveBeenCalledWith('customer', [expect.objectContaining({ eventType: 'IMPRESSION', implicit: false }), expect.objectContaining({ eventType: 'CLICK', implicit: false })])
})
it('does not count a card while its image is loading and starts dwell only after load', async () => {
  const h = mount(); Object.defineProperty(h.image, 'complete', { configurable: true, value: false }); h.intersection(1); await advance(2000); expect(sendTelemetry).not.toHaveBeenCalled()
  act(() => { Object.defineProperty(h.image, 'complete', { configurable: true, value: true }); h.image.dispatchEvent(new Event('load')) })
  await advance(999); expect(sendTelemetry).not.toHaveBeenCalled(); await advance(251); expect(sendTelemetry).toHaveBeenCalledTimes(1)
})
it('excludes guest and mixed Admin/Customer accounts even if metadata is present', async () => {
  const guest = mount({ ...auth, userId: null, authenticated: false, roles: [] }); act(() => guest.result.current.click('product')); guest.unmount()
  const admin = mount({ ...auth, roles: ['ROLE_CUSTOMER', 'ROLE_ADMIN'] }); act(() => admin.result.current.click('product')); await advance(2000)
  expect(sendTelemetry).not.toHaveBeenCalled(); expect(observers).toHaveLength(0)
})
it('keeps the server render ID and dwell across StrictMode and ordinary rerenders', async () => {
  const h = mount(auth, true); h.intersection(1); await advance(500); h.rerender({ data: { ...response } }); await advance(750)
  expect(sendTelemetry).toHaveBeenCalledTimes(1); expect(vi.mocked(sendTelemetry).mock.calls[0][1][0].renderId).toBe('render')
  h.rerender({ data: { ...response } }); await advance(2000); expect(sendTelemetry).toHaveBeenCalledTimes(1)
})
