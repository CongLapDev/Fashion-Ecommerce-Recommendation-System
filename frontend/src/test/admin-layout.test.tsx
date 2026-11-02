import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { getMyProfile } from '../api/profile'
import { AdminLayout } from '../components/AdminLayout'

vi.mock('../api/profile', () => ({ getMyProfile: vi.fn() }))
vi.mock('../components/admin/AdminNotificationBell', () => ({ AdminNotificationBell: () => <button type="button" aria-label="Thông báo" /> }))
vi.mock('../components/admin/AdminSearch', () => ({ AdminSearch: () => <button type="button" aria-label="Tìm kiếm quản trị" /> }))
vi.mock('../hooks/useAdminNotifications', () => ({ useAdminNotifications: () => ({ unreadByType: { ORDER_NEEDS_ACTION: 2, RETURN_REQUESTED: 3, REVIEW_PENDING: 1, LOW_STOCK_ALERT: 0 } }) }))
const auth: AuthState = { userId: 'admin-1', authenticated: true, ready: true, roles: ['ROLE_ADMIN'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
let desktop = true
let resize: ((event: MediaQueryListEvent) => void) | undefined

function mount(value = auth) {
  return render(<AuthContext.Provider value={value}><MemoryRouter initialEntries={['/admin']}><Routes>
    <Route element={<AdminLayout />}>
      <Route path="/admin" element={<main>Tổng quan kiểm thử</main>} />
      <Route path="/admin/orders" element={<main>Đơn hàng kiểm thử</main>} />
      <Route path="/admin/catalog" element={<main>Sản phẩm kiểm thử</main>} />
      <Route path="/admin/returns" element={<main>Hoàn hàng kiểm thử</main>} />
    </Route>
    <Route path="/login" element={<p>Trang đăng nhập kiểm thử</p>} />
    <Route path="/account/profile" element={<p>Hồ sơ cá nhân kiểm thử</p>} />
  </Routes></MemoryRouter></AuthContext.Provider>)
}

beforeEach(() => {
  vi.resetAllMocks()
  desktop = true; resize = undefined
  vi.stubGlobal('matchMedia', vi.fn(() => ({ matches: desktop, addEventListener: (_: string, callback: typeof resize) => { resize = callback }, removeEventListener: vi.fn() })))
  vi.spyOn(document, 'hidden', 'get').mockReturnValue(false)
  vi.mocked(getMyProfile).mockResolvedValue({ fullName: 'An Nguyễn', email: 'admin@example.test', avatarUrl: 'https://example.test/avatar.png' })
  vi.mocked(auth.logout).mockResolvedValue(undefined)
})
afterEach(() => { cleanup(); vi.restoreAllMocks(); vi.unstubAllGlobals() })

describe('Khung quản trị đợt 1', () => {
  it('keeps profile mounted while navigating; active states and unread badges follow routes', async () => {
    mount()
    await screen.findByRole('button', { name: 'Tài khoản: An Nguyễn' })
    for (const label of ['Đơn hàng', 'Sản phẩm', 'Yêu cầu hoàn hàng']) {
      const link = screen.getByRole('link', { name: new RegExp(label) })
      fireEvent.click(link)
      expect(link).toHaveAttribute('aria-current', 'page')
      expect(screen.getByRole('link', { name: 'Tổng quan' })).not.toHaveAttribute('aria-current')
    }
    expect(getMyProfile).toHaveBeenCalledTimes(1)
    expect(screen.getByLabelText('3 thông báo chưa đọc')).toBeInTheDocument()
    expect(screen.getByLabelText('2 thông báo chưa đọc')).toBeInTheDocument()
    expect(document.querySelector('.admin-menu-badge-inventory')).toBeNull()
    expect(screen.getByLabelText('Thông báo')).not.toBeDisabled()
    expect(screen.getByLabelText('Tìm kiếm quản trị')).not.toBeDisabled()
  })

  it('falls back after a broken avatar and opens profile disclosure with working link and Escape', async () => {
    mount()
    const trigger = await screen.findByRole('button', { name: 'Tài khoản: An Nguyễn' })
    fireEvent.error(trigger.querySelector('img')!)
    expect(within(trigger).getByText('A')).toBeInTheDocument()
    fireEvent.click(trigger)
    expect(trigger).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('link', { name: 'Hồ sơ cá nhân' })).toHaveAttribute('href', '/account/profile')
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(trigger).toHaveFocus()
    expect(screen.queryByRole('link', { name: 'Hồ sơ cá nhân' })).not.toBeInTheDocument()
    fireEvent.click(trigger)
    fireEvent.click(screen.getByRole('link', { name: 'Hồ sơ cá nhân' }))
    expect(await screen.findByText('Hồ sơ cá nhân kiểm thử')).toBeInTheDocument()
  })

  it('shows a safe fallback and can retry a failed profile request', async () => {
    vi.mocked(getMyProfile).mockRejectedValueOnce(new Error('offline')).mockResolvedValueOnce({ fullName: '', username: 'admin', email: 'admin@example.test' })
    mount()
    fireEvent.click(screen.getByRole('button', { name: 'Tài khoản: Tài khoản quản trị' }))
    fireEvent.click(await screen.findByRole('button', { name: 'Thử lại hồ sơ' }))
    expect(await screen.findByRole('button', { name: 'Tài khoản: admin' })).toBeInTheDocument()
  })

  it('does not retain the previous administrator profile when identity changes', async () => {
    const view = mount()
    await screen.findByRole('button', { name: 'Tài khoản: An Nguyễn' })
    vi.mocked(getMyProfile).mockReturnValueOnce(new Promise(() => {}))
    view.rerender(<AuthContext.Provider value={{ ...auth, userId: 'admin-2' }}><MemoryRouter><AdminLayout><p>Trang mới</p></AdminLayout></MemoryRouter></AuthContext.Provider>)
    expect(screen.queryByText('An Nguyễn')).not.toBeInTheDocument()
  })

  it('traps mobile focus, makes the workspace inert and restores focus/scroll on Escape or backdrop', async () => {
    desktop = false
    mount()
    const trigger = screen.getByRole('button', { name: 'Mở menu quản trị' })
    fireEvent.click(trigger)
    const dialog = screen.getByRole('dialog', { name: 'Menu quản trị' })
    const first = within(dialog).getByRole('link', { name: /HCL FASHION/ })
    const last = within(dialog).getByRole('button', { name: 'Đăng xuất' })
    expect(first).toHaveFocus()
    expect(document.querySelector<HTMLElement>('.admin-workspace')!.inert).toBe(true)
    expect(document.body.style.overflow).toBe('hidden')
    fireEvent.keyDown(document, { key: 'Tab', shiftKey: true })
    expect(last).toHaveFocus()
    fireEvent.keyDown(document, { key: 'Tab' })
    expect(first).toHaveFocus()
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(trigger).toHaveFocus()
    expect(document.body.style.overflow).toBe('')
    expect(document.querySelector<HTMLElement>('.admin-workspace')!.inert).toBeFalsy()
    fireEvent.click(trigger)
    fireEvent.click(screen.getByRole('button', { name: 'Đóng menu quản trị' }))
    expect(trigger).toHaveFocus()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    await screen.findByRole('button', { name: 'Tài khoản: An Nguyễn' })
  })

  it('closes a mobile drawer after navigation and releases scroll lock on desktop resize', async () => {
    desktop = false
    mount()
    fireEvent.click(screen.getByRole('button', { name: 'Mở menu quản trị' }))
    fireEvent.click(screen.getByRole('link', { name: /^Đơn hàng/ }))
    expect(await screen.findByText('Đơn hàng kiểm thử')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Mở menu quản trị' }))
    act(() => resize?.({ matches: true } as MediaQueryListEvent))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(document.body.style.overflow).toBe('')
  })

  it('waits for logout and redirects; shows feedback if logout rejects', async () => {
    vi.mocked(auth.logout).mockRejectedValueOnce(new Error('offline')).mockResolvedValueOnce(undefined)
    mount()
    fireEvent.click(screen.getByRole('button', { name: 'Đăng xuất' }))
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Đăng xuất' }))
    expect(await screen.findByText('Trang đăng nhập kiểm thử')).toBeInTheDocument()
    await waitFor(() => expect(auth.logout).toHaveBeenCalledTimes(2))
  })
})
