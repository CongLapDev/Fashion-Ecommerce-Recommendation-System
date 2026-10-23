import { act, cleanup, renderHook } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { useDashboardResource } from '../hooks/useDashboardResource'
import { deferred } from './return-fixtures'
afterEach(() => { cleanup(); vi.useRealTimers(); Object.defineProperty(document, 'hidden', { configurable: true, value: false }) })
it('polls each 30 seconds, pauses while hidden and refreshes immediately on return', async () => {
  vi.useFakeTimers(); Object.defineProperty(document, 'hidden', { configurable: true, value: false })
  const load = vi.fn().mockResolvedValue({ count: 3 })
  const { result } = renderHook(() => useDashboardResource(load, 30000))
  await act(async () => {})
  expect(load).toHaveBeenCalledTimes(1)
  await act(async () => { await vi.advanceTimersByTimeAsync(29999) }); expect(load).toHaveBeenCalledTimes(1)
  await act(async () => { await vi.advanceTimersByTimeAsync(1) }); expect(load).toHaveBeenCalledTimes(2)
  act(() => { Object.defineProperty(document, 'hidden', { configurable: true, value: true }); document.dispatchEvent(new Event('visibilitychange')) })
  await act(async () => { await vi.advanceTimersByTimeAsync(90000) }); expect(load).toHaveBeenCalledTimes(2)
  await act(async () => { Object.defineProperty(document, 'hidden', { configurable: true, value: false }); document.dispatchEvent(new Event('visibilitychange')) }); expect(load).toHaveBeenCalledTimes(3)
  load.mockRejectedValueOnce(new Error('offline'))
  await act(async () => { await result.current.refresh() })
  expect(result.current.data).toEqual({ count: 3 }); expect(result.current.stale).toBe(true)
})
it('does not start hidden and ignores responses from a previous filter', async () => {
  vi.useFakeTimers(); Object.defineProperty(document, 'hidden', { configurable: true, value: true })
  const old = deferred<number>(), first = vi.fn(() => old.promise), second = vi.fn().mockResolvedValue(2)
  const { result, rerender } = renderHook(({ load }) => useDashboardResource(load, 30000), { initialProps: { load: first as () => Promise<number> } })
  expect(first).not.toHaveBeenCalled()
  await act(async () => { Object.defineProperty(document, 'hidden', { configurable: true, value: false }); document.dispatchEvent(new Event('visibilitychange')) })
  rerender({ load: second }); await act(async () => {})
  await act(async () => { old.resolve(1) }); expect(result.current.data).toBe(2)
})
it('drops a queued poll when the tab hides during a slow request', async () => {
  vi.useFakeTimers(); Object.defineProperty(document, 'hidden', { configurable: true, value: false })
  const pending = deferred<number>(), load = vi.fn().mockReturnValueOnce(pending.promise).mockResolvedValue(2)
  renderHook(() => useDashboardResource(load, 30000))
  await act(async () => { await vi.advanceTimersByTimeAsync(30000) })
  act(() => { Object.defineProperty(document, 'hidden', { configurable: true, value: true }); document.dispatchEvent(new Event('visibilitychange')) })
  await act(async () => { pending.resolve(1) }); expect(load).toHaveBeenCalledTimes(1)
  await act(async () => { Object.defineProperty(document, 'hidden', { configurable: true, value: false }); document.dispatchEvent(new Event('visibilitychange')) })
  expect(load).toHaveBeenCalledTimes(2)
})
