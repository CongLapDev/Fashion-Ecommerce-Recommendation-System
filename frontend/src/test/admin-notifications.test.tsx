import { act, cleanup, fireEvent, render, renderHook, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { adminNotificationApi } from '../api/adminNotification'
import { ApiError, notifyLogoutStarted, tokens } from '../api/client'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { AdminNotificationBell } from '../components/admin/AdminNotificationBell'
import { AdminLayout } from '../components/AdminLayout'
import { useAdminNotifications } from '../hooks/useAdminNotifications'
import { emptyUnreadByType } from '../utils/adminNotifications'
import { useAdminNotificationStream } from '../hooks/useAdminNotificationStream'
import type { AdminNotification, AdminNotificationUnreadCount } from '../types/adminNotification'
import { deferred } from './return-fixtures'
import { notificationTarget } from '../utils/adminNotifications'

vi.mock('../api/adminNotification', () => ({ adminNotificationApi: { list: vi.fn(), count: vi.fn(), read: vi.fn(), readAll: vi.fn(), stream: vi.fn() } }))
vi.mock('../api/profile', () => ({ getMyProfile: async () => ({ fullName: 'Admin', email: 'admin@example.test' }) }))
vi.mock('../components/admin/AdminSearch', () => ({ AdminSearch: () => <button>Tìm kiếm</button> }))
const uuid = (number: number) => `00000000-0000-4000-8000-${String(number).padStart(12, '0')}`
const auth: AuthState = { userId: uuid(99), ready: true, authenticated: true, roles: ['ROLE_ADMIN'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
const notification = (number: number): AdminNotification => ({ id: uuid(number), type: 'ORDER_NEEDS_ACTION', title: `Đơn hàng ${number}`, content: 'Cần xác nhận', refType: 'ORDER', refId: uuid(100 + number), createdAt: new Date().toISOString(), isRead: false, readAt: null })
let records: AdminNotification[]
let channels: ReadableStreamDefaultController<Uint8Array>[]
let cancelled = vi.fn<() => void>()
function channel() {
  return new Response(new ReadableStream<Uint8Array>({ start(controller) { channels.push(controller) }, cancel() { cancelled() } }), { headers: { 'Content-Type': 'text/event-stream' } })
}
function Location() { const location = useLocation(); return <p>{location.pathname}{location.search}</p> }
function TestBell() { return <AdminNotificationBell data={useAdminNotifications()} /> }
function mount(sidebar = false) { return render(<AuthContext.Provider value={auth}><MemoryRouter>{sidebar ? <AdminLayout><Location /></AdminLayout> : <><TestBell /><Location /></>}</MemoryRouter></AuthContext.Provider>) }
async function flush() { await act(async () => { for (let i = 0; i < 10; i++) await Promise.resolve() }) }
beforeEach(() => {
  vi.resetAllMocks(); records = [notification(1), notification(2)]; channels = []; cancelled = vi.fn()
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(true)
  vi.mocked(adminNotificationApi.list).mockImplementation(async (page, unreadOnly) => {
    const visible = records.filter(item => !unreadOnly || !item.isRead)
    return { content: visible.slice(page * 20, (page + 1) * 20), page, size: 20, totalElements: visible.length, totalPages: Math.ceil(visible.length / 20), last: (page + 1) * 20 >= visible.length }
  })
  vi.mocked(adminNotificationApi.count).mockImplementation(async () => {
    const byType = emptyUnreadByType()
    records.filter(item => !item.isRead).forEach(item => { byType[item.type]++ })
    return { count: Object.values(byType).reduce((sum, count) => sum + count, 0), byType }
  })
  vi.mocked(adminNotificationApi.read).mockImplementation(async id => { records = records.map(item => item.id === id ? { ...item, isRead: true, readAt: new Date().toISOString() } : item) })
  vi.mocked(adminNotificationApi.readAll).mockImplementation(async () => { records = records.map(item => ({ ...item, isRead: true, readAt: new Date().toISOString() })) })
  vi.mocked(adminNotificationApi.stream).mockImplementation(async () => channel())
})
afterEach(() => { cleanup(); tokens.clear('LOGOUT'); vi.useRealTimers(); vi.restoreAllMocks() })

describe('Chuông thông báo quản trị', () => {
  it('shares one stream across all four sidebar badges and the bell; zero counts remain hidden', async () => {
    records = [notification(1), { ...notification(2), type: 'RETURN_REQUESTED' }, { ...notification(3), type: 'REVIEW_PENDING' }, { ...notification(4), type: 'LOW_STOCK_ALERT' }]
    mount(true)
    await screen.findByRole('button', { name: 'Thông báo, 4 chưa đọc' })
    for (const kind of ['orders', 'returns', 'reviews', 'inventory']) expect(document.querySelector(`.admin-menu-badge-${kind}`)).toHaveTextContent('1')
    expect(adminNotificationApi.stream).toHaveBeenCalledTimes(1)
    expect(document.querySelector('.admin-pending-badge')).toBeNull()
    fireEvent.click(screen.getByRole('button', { name: 'Thông báo, 4 chưa đọc' }))
    fireEvent.click(screen.getByRole('button', { name: 'Đánh dấu tất cả đã đọc' }))
    await screen.findByRole('button', { name: 'Thông báo, 0 chưa đọc' })
    expect(document.querySelectorAll('.admin-menu-badge')).toHaveLength(0)
  })

  it('increments each incoming type immediately while REST is pending and deduplicates SSE ids', async () => {
    mount(true); await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' }); await flush()
    vi.mocked(adminNotificationApi.count).mockReturnValue(new Promise(() => {}))
    const arrivals: AdminNotification[] = [{ ...notification(3), type: 'RETURN_REQUESTED' }, { ...notification(4), type: 'REVIEW_PENDING' }, { ...notification(5), type: 'LOW_STOCK_ALERT' }, notification(6)]
    act(() => {
      for (const item of [...arrivals, ...arrivals]) channels[0].enqueue(new TextEncoder().encode(`event: notification\nid: ${item.id}\ndata: ${JSON.stringify(item)}\n\n`))
    })
    await screen.findByRole('button', { name: 'Thông báo, 6 chưa đọc' })
    expect(document.querySelector('.admin-menu-badge-orders')).toHaveTextContent('3')
    for (const kind of ['returns', 'reviews', 'inventory']) expect(document.querySelector(`.admin-menu-badge-${kind}`)).toHaveTextContent('1')
    expect(document.querySelectorAll('.admin-menu-badge')).toHaveLength(4)
  })

  it('decrements only the read notification type before the REST refresh completes', async () => {
    records.push({ ...notification(3), type: 'REVIEW_PENDING' })
    mount(true); await screen.findByRole('button', { name: 'Thông báo, 3 chưa đọc' }); await flush()
    vi.mocked(adminNotificationApi.count).mockReturnValue(new Promise(() => {}))
    fireEvent.click(screen.getByRole('button', { name: 'Thông báo, 3 chưa đọc' }))
    fireEvent.click(screen.getByRole('button', { name: /Đơn hàng 1/ }))
    await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' })
    expect(document.querySelector('.admin-menu-badge-orders')).toHaveTextContent('1')
    expect(document.querySelector('.admin-menu-badge-reviews')).toHaveTextContent('1')
  })

  it('does not restore pre-read counts from an older REST snapshot', async () => {
    mount(true); await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' }); await flush()
    const stale = deferred<AdminNotificationUnreadCount>()
    vi.mocked(adminNotificationApi.count).mockReturnValueOnce(stale.promise).mockReturnValue(new Promise(() => {}))
    act(() => channels[0].enqueue(new TextEncoder().encode('event: notifications-changed\ndata: {}\n\n'))); await flush()
    fireEvent.click(screen.getByRole('button', { name: 'Thông báo, 2 chưa đọc' }))
    fireEvent.click(screen.getByRole('button', { name: 'Đánh dấu tất cả đã đọc' }))
    await screen.findByRole('button', { name: 'Thông báo, 0 chưa đọc' })
    await act(async () => stale.resolve({ count: 2, byType: { ...emptyUnreadByType(), ORDER_NEEDS_ACTION: 2 } }))
    expect(document.querySelectorAll('.admin-menu-badge')).toHaveLength(0)
  })

  it('preserves new arrivals while a mark-all operation is in progress', async () => {
    mount(true); await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' }); await flush()
    const finish = deferred<void>()
    vi.mocked(adminNotificationApi.readAll).mockImplementation(() => {
      records = records.map(item => ({ ...item, isRead: true })); return finish.promise
    })
    fireEvent.click(screen.getByRole('button', { name: 'Thông báo, 2 chưa đọc' }))
    fireEvent.click(screen.getByRole('button', { name: 'Đánh dấu tất cả đã đọc' }))
    const item: AdminNotification = { ...notification(3), type: 'LOW_STOCK_ALERT' }; records.unshift(item)
    act(() => channels[0].enqueue(new TextEncoder().encode(`event: notification\ndata: ${JSON.stringify(item)}\n\n`))); await flush()
    await act(async () => finish.resolve())
    await screen.findByRole('button', { name: 'Thông báo, 1 chưa đọc' })
    expect(document.querySelector('.admin-menu-badge-inventory')).toHaveTextContent('1')
    expect(document.querySelector('.admin-menu-badge-orders')).toBeNull()
  })

  it('hides badges during initial load/failure without rendering raw loading or error markers', async () => {
    vi.mocked(adminNotificationApi.count).mockRejectedValue(new Error('offline'))
    mount(true); await flush()
    expect(document.querySelectorAll('.admin-menu-badge')).toHaveLength(0)
    expect(document.querySelector('.admin-navigation')).not.toHaveTextContent('…')
    expect(document.querySelector('.admin-navigation')).not.toHaveTextContent(' !')
  })

  it('loads the badge, opening does not read, and duplicate SSE signals never double-count', async () => {
    mount()
    const trigger = await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' })
    fireEvent.click(trigger)
    expect(await screen.findByText('Đơn hàng 1')).toBeInTheDocument()
    expect(adminNotificationApi.read).not.toHaveBeenCalled(); expect(adminNotificationApi.readAll).not.toHaveBeenCalled()
    records.unshift(notification(3))
    act(() => channels[0].enqueue(new TextEncoder().encode('event: notification\ndata: {}\n\nevent: notification\ndata: {}\n\n')))
    expect(await screen.findByRole('button', { name: 'Thông báo, 3 chưa đọc' })).toBeInTheDocument()
    expect(screen.getAllByText('Đơn hàng 3')).toHaveLength(1)
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(trigger).toHaveFocus()
  })

  it('marks all read, supports the unread filter, and navigates to the exact order without changing business status', async () => {
    mount(); fireEvent.click(await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' }))
    fireEvent.click(screen.getByRole('button', { name: /Đơn hàng 1/ }))
    expect(await screen.findByText(`/admin/orders?orderId=${uuid(101)}`)).toBeInTheDocument()
    expect(adminNotificationApi.read).toHaveBeenCalledWith(uuid(1), expect.any(AbortSignal))
    fireEvent.click(await screen.findByRole('button', { name: 'Thông báo, 1 chưa đọc' }))
    fireEvent.click(screen.getByRole('button', { name: 'Chưa đọc' }))
    await waitFor(() => expect(screen.queryByText('Đơn hàng 1')).not.toBeInTheDocument())
    fireEvent.click(screen.getByRole('button', { name: 'Đánh dấu tất cả đã đọc' }))
    expect(await screen.findByRole('button', { name: 'Thông báo, 0 chưa đọc' })).toBeInTheDocument()
    expect(await screen.findByText('Không có thông báo mới')).toBeInTheDocument()
  })

  it('keeps the panel open on read failure and shows reload recovery', async () => {
    vi.mocked(adminNotificationApi.read).mockRejectedValue(new Error('offline'))
    mount(); fireEvent.click(await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' }))
    fireEvent.click(screen.getByRole('button', { name: /Đơn hàng 1/ }))
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Thông báo quản trị' })).toBeInTheDocument()
    expect(screen.queryByText(`/admin/orders?orderId=${uuid(101)}`)).not.toBeInTheDocument()
  })

  it('paginates and displays 99+ while preserving loaded items', async () => {
    records = Array.from({ length: 105 }, (_, index) => notification(index + 1))
    mount(); fireEvent.click(await screen.findByRole('button', { name: 'Thông báo, 105 chưa đọc' }))
    expect(screen.getByText('99+')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Tải thêm' }))
    expect(await screen.findByText('Đơn hàng 21')).toBeInTheDocument()
    expect(screen.getByText('Đơn hàng 1')).toBeInTheDocument()
  })

  it('retries REST errors and stops the stream immediately when logout begins', async () => {
    vi.mocked(adminNotificationApi.list).mockRejectedValue(new Error('offline'))
    mount(); await flush()
    fireEvent.click(screen.getByRole('button', { name: /Thông báo,/ }))
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    vi.mocked(adminNotificationApi.list).mockResolvedValue({ content: records, page: 0, size: 20, totalElements: 2, totalPages: 1, last: true })
    fireEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByRole('button', { name: 'Thông báo, 2 chưa đọc' })).toBeInTheDocument()
    act(() => notifyLogoutStarted()); await flush()
    expect(cancelled).toHaveBeenCalledTimes(1)
  })

  it('reconnects with exponential delays and resynchronizes after reconnect; unmount cancels all timers', async () => {
    vi.useFakeTimers()
    vi.mocked(adminNotificationApi.stream).mockRejectedValueOnce(new Error('offline')).mockRejectedValueOnce(new Error('offline'))
    const sync = vi.fn(), view = renderHook(() => useAdminNotificationStream(auth.userId, sync))
    await flush(); expect(view.result.current).toBe('reconnecting')
    await act(async () => vi.advanceTimersByTimeAsync(2000)); expect(adminNotificationApi.stream).toHaveBeenCalledTimes(2)
    await act(async () => vi.advanceTimersByTimeAsync(3999)); expect(adminNotificationApi.stream).toHaveBeenCalledTimes(2)
    await act(async () => vi.advanceTimersByTimeAsync(1)); expect(view.result.current).toBe('connected'); expect(sync).toHaveBeenCalledTimes(1)
    view.unmount(); await flush(); expect(cancelled).toHaveBeenCalledTimes(1)
    await act(async () => vi.advanceTimersByTimeAsync(120_000)); expect(adminNotificationApi.stream).toHaveBeenCalledTimes(3)
  })

  it('stops retrying on forbidden and replaces a connection after same-user token renewal', async () => {
    vi.mocked(adminNotificationApi.stream).mockRejectedValueOnce(new ApiError(403, 'FORBIDDEN'))
    const view = renderHook(() => useAdminNotificationStream(auth.userId, vi.fn()))
    await flush(); expect(view.result.current).toBe('forbidden')
    act(() => tokens.set({ accessToken: `header.${btoa(JSON.stringify({ sub: auth.userId }))}.fixture`, refreshToken: 'fixture', expiresIn: 900, tokenType: 'Bearer' }))
    await waitFor(() => expect(view.result.current).toBe('connected'))
    view.unmount(); await flush(); expect(cancelled).toHaveBeenCalledTimes(1)
  })

  it('only builds whitelisted internal references', () => {
    expect(notificationTarget(notification(1))).toBe(`/admin/orders?orderId=${uuid(101)}`)
    expect(notificationTarget({ ...notification(1), refId: '//evil.example' })).toBeNull()
    expect(notificationTarget({ ...notification(1), type: 'RETURN_REQUESTED', refType: 'RETURN' })).toBe(`/admin/returns?returnId=${uuid(101)}`)
    expect(notificationTarget({ ...notification(1), type: 'LOW_STOCK_ALERT', refType: 'INVENTORY' })).toBe(`/admin/inventory?variantId=${uuid(101)}`)
  })

  it('detects a silent stream, handles offline/online and leaves no reconnect timers after cleanup', async () => {
    vi.useFakeTimers()
    const sync = vi.fn(), view = renderHook(() => useAdminNotificationStream(auth.userId, sync))
    await flush(); expect(view.result.current).toBe('connected')
    await act(async () => vi.advanceTimersByTimeAsync(45_000))
    expect(cancelled).toHaveBeenCalledTimes(1)
    expect(view.result.current).toBe('reconnecting')
    await act(async () => vi.advanceTimersByTimeAsync(2000))
    expect(view.result.current).toBe('connected')
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false)
    act(() => fireEvent(window, new Event('offline')))
    await flush(); expect(view.result.current).toBe('offline')
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(true)
    act(() => fireEvent(window, new Event('online')))
    await act(async () => vi.advanceTimersByTimeAsync(0))
    expect(view.result.current).toBe('connected')
    view.unmount(); await flush()
    expect(vi.getTimerCount()).toBe(0)
    expect(cancelled).toHaveBeenCalledTimes(3)
  })
})
