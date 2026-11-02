import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import * as api from '../api/adminUser'
import { ApiError } from '../api/client'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { AdminUsersPage } from '../pages/AdminUsersPage'
import { AdminUserDetailPage } from '../pages/AdminUserDetailPage'
import type { AdminUserDetail } from '../types/adminUser'
import { deferred } from './return-fixtures'

vi.mock('../api/adminUser')
const auth: AuthState = { userId: 'admin-1', ready: true, authenticated: true, roles: ['ROLE_ADMIN'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
const detail: AdminUserDetail = {
  user: { id: 'user-1', email: 'customer@example.test', fullName: 'Khách thử nghiệm', avatarUrl: null, status: 'ACTIVE', emailVerified: true, createdAt: '2026-10-21T00:00:00Z', securityVersion: 0, roles: ['ROLE_CUSTOMER'] },
  phone: null, orders: { totalOrders: 0, deliveredOrders: 0, returnedOrders: 0, deliveredPaidAmount: 0, recentOrders: [] },
  recommendation: { lastComputedAt: null, candidateCount: 0, cacheAvailable: true }, statusHistory: [],
}
function mount(path: string) { return render(<AuthContext.Provider value={auth}><MemoryRouter initialEntries={[path]}><Routes><Route path="/admin/users" element={<AdminUsersPage />} /><Route path="/admin/users/:id" element={<AdminUserDetailPage />} /></Routes></MemoryRouter></AuthContext.Provider>) }
beforeEach(() => {
  vi.resetAllMocks()
  vi.mocked(api.getAdminUser).mockResolvedValue(detail)
  vi.mocked(api.getAdminUsers).mockResolvedValue({ content: [detail.user], page: 0, size: 20, totalElements: 21, totalPages: 2, last: false })
})
afterEach(() => cleanup())

it('renders user list and sends search, role, status, date and pagination filters', async () => {
  mount('/admin/users?from=2026-10-01&to=2026-10-21')
  expect(await screen.findByText('customer@example.test')).toBeInTheDocument()
  fireEvent.change(screen.getByLabelText('Vai trò'), { target: { value: 'ROLE_CUSTOMER' } })
  await waitFor(() => expect(api.getAdminUsers).toHaveBeenLastCalledWith(expect.objectContaining({ role: 'ROLE_CUSTOMER', from: '2026-10-01', to: '2026-10-21' })))
  fireEvent.change(screen.getByLabelText('Trạng thái'), { target: { value: 'BANNED' } })
  await screen.findByText('customer@example.test')
  fireEvent.change(screen.getByLabelText('Tìm theo tên hoặc email'), { target: { value: 'customer' } })
  fireEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))
  await screen.findByText('customer@example.test')
  fireEvent.click(screen.getByRole('button', { name: 'Trang sau' }))
  await waitFor(() => expect(api.getAdminUsers).toHaveBeenLastCalledWith(expect.objectContaining({ search: 'customer', status: 'BANNED', page: 1 })))
})

it('requires reason, sends version and prevents duplicate ban', async () => {
  const pending = deferred<typeof detail.user>()
  vi.mocked(api.changeUserStatus).mockReturnValue(pending.promise)
  const banned = { ...detail.user, status: 'BANNED' as const, securityVersion: 1 }
  vi.mocked(api.getAdminUser).mockResolvedValueOnce(detail).mockResolvedValue({ ...detail, user: banned })
  mount('/admin/users/user-1')
  fireEvent.click(await screen.findByRole('button', { name: 'Khóa tài khoản' }))
  const dialog = screen.getByRole('dialog'), submit = within(dialog).getByRole('button', { name: 'Xác nhận' })
  expect(submit).toBeDisabled()
  fireEvent.change(within(dialog).getByRole('textbox'), { target: { value: ' Kiểm tra vi phạm ' } })
  fireEvent.submit(dialog.querySelector('form')!); fireEvent.submit(dialog.querySelector('form')!)
  expect(api.changeUserStatus).toHaveBeenCalledTimes(1)
  expect(api.changeUserStatus).toHaveBeenCalledWith('user-1', { status: 'BANNED', reason: 'Kiểm tra vi phạm', expectedSecurityVersion: 0 })
  await act(async () => pending.resolve(banned))
  expect(await screen.findByRole('button', { name: 'Mở khóa tài khoản' })).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

it('restores banned account and explicitly shows INACTIVE instead of activation', async () => {
  const banned = { ...detail.user, status: 'BANNED' as const, securityVersion: 1, emailVerified: false }
  const inactive = { ...banned, status: 'INACTIVE' as const }
  vi.mocked(api.getAdminUser).mockResolvedValueOnce({ ...detail, user: banned }).mockResolvedValue({ ...detail, user: inactive })
  vi.mocked(api.changeUserStatus).mockResolvedValue(inactive)
  mount('/admin/users/user-1')
  fireEvent.click(await screen.findByRole('button', { name: 'Mở khóa tài khoản' }))
  fireEvent.change(within(screen.getByRole('dialog')).getByRole('textbox'), { target: { value: 'Đã kiểm tra' } })
  fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Xác nhận' }))
  expect(await screen.findByText('Đã mở khóa; tài khoản vẫn chưa kích hoạt.')).toBeInTheDocument()
  expect(api.changeUserStatus).toHaveBeenCalledWith('user-1', { status: 'RESTORE', reason: 'Đã kiểm tra', expectedSecurityVersion: 1 })
})

it('handles stale status with reload and last-admin guard with an actionable error', async () => {
  vi.mocked(api.changeUserStatus).mockRejectedValueOnce(new ApiError(400, 'LAST_ACTIVE_ADMIN')).mockRejectedValueOnce(new ApiError(409, 'USER_STATUS_CONFLICT'))
  mount('/admin/users/user-1')
  fireEvent.click(await screen.findByRole('button', { name: 'Khóa tài khoản' }))
  fireEvent.change(within(screen.getByRole('dialog')).getByRole('textbox'), { target: { value: 'Reason' } })
  fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Xác nhận' }))
  expect(await screen.findByText('Không thể khóa Admin hoạt động cuối cùng.')).toBeInTheDocument()
  fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Xác nhận' }))
  await waitFor(() => expect(api.getAdminUser).toHaveBeenCalledTimes(2))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

it('recompute is single-flight and reports zero candidates without claiming personalization', async () => {
  const pending = deferred<{ status: string; userId: string; candidateCount: number; computedAt: string }>()
  vi.mocked(api.recomputeUser).mockReturnValue(pending.promise)
  mount('/admin/users/user-1')
  const button = await screen.findByRole('button', { name: 'Tính lại gợi ý' })
  fireEvent.click(button); fireEvent.click(button)
  expect(api.recomputeUser).toHaveBeenCalledTimes(1)
  expect(api.recomputeUser).toHaveBeenCalledWith('user-1')
  expect(screen.getByRole('button', { name: 'Đang tính gợi ý…' })).toBeDisabled()
  await act(async () => pending.resolve({ status: 'RECOMPUTED', userId: 'user-1', candidateCount: 0, computedAt: '2026-10-21T01:00:00Z' }))
  expect(await screen.findByText(/Người dùng có thể chưa đủ hành vi tương tác/)).toBeInTheDocument()
})

it('recompute conflicts and cache outages remain visible instead of false success', async () => {
  vi.mocked(api.getAdminUser).mockResolvedValue({ ...detail, recommendation: { lastComputedAt: null, candidateCount: null, cacheAvailable: false } })
  vi.mocked(api.recomputeUser).mockRejectedValue(new ApiError(409, 'RECOMPUTE_IN_PROGRESS'))
  mount('/admin/users/user-1')
  fireEvent.click(await screen.findByRole('button', { name: 'Tính lại gợi ý' }))
  expect(await screen.findByText(/Người dùng này đang được tính gợi ý/)).toBeInTheDocument()
  expect(screen.getByText('Chưa đọc được bộ nhớ đệm')).toBeInTheDocument()
})

it('hides the self-ban action', async () => {
  vi.mocked(api.getAdminUser).mockResolvedValue({ ...detail, user: { ...detail.user, id: 'admin-1', roles: ['ROLE_ADMIN'] } })
  mount('/admin/users/admin-1')
  expect(await screen.findByText('Bạn không thể tự khóa tài khoản đang sử dụng.')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Khóa tài khoản' })).not.toBeInTheDocument()
})
