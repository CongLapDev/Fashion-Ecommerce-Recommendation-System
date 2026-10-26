import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { getAdminPendingReturnsCount } from '../api/return'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { usePendingReturnsCount } from '../hooks/usePendingReturnsCount'
import { notifyReturnUpdated } from '../utils/returnEvents'
import { deferred } from './return-fixtures'

vi.mock('../api/return', () => ({ getAdminPendingReturnsCount: vi.fn() }))
const auth: AuthState = { userId: 'admin-1', ready: true, authenticated: true, roles: ['ROLE_ADMIN'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
function PendingCountProbe() {
  const data = usePendingReturnsCount()
  return <><span aria-label={`${data.count} yêu cầu chờ xử lý`}>{data.count}</span>{data.error && <button onClick={data.refresh}>Thử lại số đếm</button>}</>
}
function tree(value = auth) {
  return <AuthContext.Provider value={value}><PendingCountProbe /></AuthContext.Provider>
}
async function flush() { await act(async () => { await Promise.resolve() }) }
beforeEach(() => {
  vi.useFakeTimers()
  vi.resetAllMocks()
  vi.spyOn(document, 'hidden', 'get').mockReturnValue(false)
  vi.mocked(getAdminPendingReturnsCount).mockResolvedValue({ count: 2 })
})
afterEach(() => { cleanup(); vi.useRealTimers(); vi.restoreAllMocks() })

describe('Business pending-return count hook (separate from unread notifications)', () => {
  it('refreshes each 30s only while visible, refreshes on resume and stops after unmount', async () => {
    const view = render(tree())
    await flush()
    expect(getAdminPendingReturnsCount).toHaveBeenCalledTimes(1)
    expect(screen.getAllByLabelText('2 yêu cầu chờ xử lý')).toHaveLength(1)
    await act(async () => { await vi.advanceTimersByTimeAsync(30_000) })
    expect(getAdminPendingReturnsCount).toHaveBeenCalledTimes(2)
    vi.spyOn(document, 'hidden', 'get').mockReturnValue(true)
    fireEvent(document, new Event('visibilitychange'))
    await act(async () => { await vi.advanceTimersByTimeAsync(90_000) })
    expect(getAdminPendingReturnsCount).toHaveBeenCalledTimes(2)
    vi.spyOn(document, 'hidden', 'get').mockReturnValue(false)
    fireEvent(document, new Event('visibilitychange'))
    await flush()
    expect(getAdminPendingReturnsCount).toHaveBeenCalledTimes(3)
    view.unmount()
    await act(async () => { await vi.advanceTimersByTimeAsync(90_000) })
    expect(getAdminPendingReturnsCount).toHaveBeenCalledTimes(3)
  })
  it('refreshes immediately after decisions and keeps a stale count on errors', async () => {
    vi.mocked(getAdminPendingReturnsCount).mockResolvedValueOnce({ count: 2 }).mockRejectedValueOnce(new Error('offline')).mockResolvedValue({ count: 1 })
    render(tree())
    await flush()
    act(() => notifyReturnUpdated())
    await flush()
    expect(screen.getByRole('button', { name: 'Thử lại số đếm' })).toBeInTheDocument()
    expect(screen.getAllByLabelText('2 yêu cầu chờ xử lý')).toHaveLength(1)
    fireEvent.click(screen.getByRole('button', { name: 'Thử lại số đếm' }))
    await flush()
    expect(screen.getAllByLabelText('1 yêu cầu chờ xử lý')).toHaveLength(1)
  })
  it('does not lose an update event when an older count request is still pending', async () => {
    const pending = deferred<{ count: number }>()
    vi.mocked(getAdminPendingReturnsCount).mockReturnValueOnce(pending.promise).mockResolvedValue({ count: 1 })
    render(tree())
    act(() => notifyReturnUpdated())
    expect(getAdminPendingReturnsCount).toHaveBeenCalledTimes(1)
    await act(async () => pending.resolve({ count: 2 }))
    await flush()
    expect(getAdminPendingReturnsCount).toHaveBeenCalledTimes(2)
    expect(screen.getAllByLabelText('1 yêu cầu chờ xử lý')).toHaveLength(1)
  })
  it('never displays a previous admin count after account switching', async () => {
    const old = deferred<{ count: number }>(), current = deferred<{ count: number }>()
    vi.mocked(getAdminPendingReturnsCount).mockReturnValueOnce(old.promise).mockReturnValueOnce(current.promise)
    const view = render(tree())
    view.rerender(tree({ ...auth, userId: 'admin-2' }))
    await act(async () => old.resolve({ count: 99 }))
    expect(screen.queryByLabelText('99 yêu cầu chờ xử lý')).not.toBeInTheDocument()
    await act(async () => current.resolve({ count: 3 }))
    expect(screen.getAllByLabelText('3 yêu cầu chờ xử lý')).toHaveLength(1)
  })
  it('does not poll for a customer or an unready auth state', async () => {
    const view = render(tree({ ...auth, roles: ['ROLE_CUSTOMER'] }))
    await flush()
    expect(getAdminPendingReturnsCount).not.toHaveBeenCalled()
    view.rerender(tree({ ...auth, ready: false }))
    await flush()
    expect(getAdminPendingReturnsCount).not.toHaveBeenCalled()
  })
})
