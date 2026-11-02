import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import * as api from '../api/return'
import { orderApi } from '../api/order'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { AdminReturnDetailPage } from '../pages/AdminReturnDetailPage'
import { AdminReturnsPage } from '../pages/AdminReturnsPage'
import { OrderDetailPage } from '../pages/OrderDetailPage'
import { deferred, eligibleReturn, returnDetail, returnOrder, returnSummary } from './return-fixtures'

vi.mock('../api/return')
vi.mock('../api/order', () => ({ orderApi: { get: vi.fn(), cancel: vi.fn() } }))
vi.mock('../components/AccountShell', () => ({ AccountShell: ({ children }: { children: React.ReactNode }) => <main>{children}</main> }))

const auth: AuthState = { userId: 'user-1', ready: true, authenticated: true, roles: ['ROLE_ADMIN'],
  accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }

function mount(path: string, extra?: React.ReactNode) {
  return render(<AuthContext.Provider value={auth}><MemoryRouter initialEntries={[path]}>{extra}<Routes>
    <Route path="/account/orders/:id" element={<OrderDetailPage />} />
    <Route path="/admin/returns" element={<AdminReturnsPage />} />
    <Route path="/admin/returns/:id" element={<AdminReturnDetailPage />} />
  </Routes></MemoryRouter></AuthContext.Provider>)
}
beforeEach(() => {
  vi.resetAllMocks()
  vi.mocked(orderApi.get).mockResolvedValue(returnOrder)
  vi.mocked(api.getReturnEligibility).mockResolvedValue(eligibleReturn)
  vi.mocked(api.getReturnRequest).mockResolvedValue(null)
  vi.mocked(api.getAdminReturnDetail).mockResolvedValue(returnDetail)
  vi.mocked(api.getAdminReturns).mockResolvedValue({ content: [returnSummary], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true })
})
afterEach(() => { cleanup(); vi.restoreAllMocks() })

it('opens the exact return referenced by a notification without mutating it', async () => {
  const id = '00000000-0000-4000-8000-000000000001'
  mount(`/admin/returns?returnId=${id}`)
  await waitFor(() => expect(api.getAdminReturnDetail).toHaveBeenCalledWith(id))
  expect(api.approveReturn).not.toHaveBeenCalled()
  expect(api.rejectReturn).not.toHaveBeenCalled()
})

describe('Customer return flow', () => {
  it('opens the form, validates a reason, blocks double submission and shows the created request', async () => {
    const pending = deferred<typeof returnSummary>()
    vi.mocked(api.createReturnRequest).mockReturnValue(pending.promise)
    mount('/account/orders/order-1')
    fireEvent.click(await screen.findByRole('button', { name: 'Yêu cầu hoàn hàng' }))
    const dialog = screen.getByRole('dialog')
    expect(within(dialog).getByRole('button', { name: 'Gửi yêu cầu' })).toBeDisabled()
    const textarea = within(dialog).getByRole('textbox', { name: /Lý do hoàn hàng/ })
    expect(textarea).toHaveAttribute('maxlength', '1000')
    fireEvent.change(textarea, { target: { value: ' Không vừa size ' } })
    const form = dialog.querySelector('form')!
    fireEvent.submit(form); fireEvent.submit(form)
    expect(api.createReturnRequest).toHaveBeenCalledTimes(1)
    expect(within(dialog).getByRole('button', { name: 'Đang gửi…' })).toBeDisabled()
    expect(within(dialog).getByRole('button', { name: 'Đóng' })).toBeDisabled()
    await act(async () => pending.resolve(returnSummary))
    expect(await screen.findByText('Chờ Admin liên hệ & xử lý')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Yêu cầu hoàn hàng' })).not.toBeInTheDocument()
  })
  it('hides return action after the deadline and allows retry when eligibility cannot load', async () => {
    vi.mocked(api.getReturnEligibility).mockRejectedValueOnce(new ApiError(503, 'NETWORK_UNAVAILABLE'))
      .mockResolvedValue({ ...eligibleReturn, eligible: false, reason: 'RETURN_WINDOW_EXPIRED' })
    mount('/account/orders/order-1')
    expect(await screen.findByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Yêu cầu hoàn hàng' })).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText(/đã quá thời hạn yêu cầu hoàn hàng 7 ngày/)).toBeInTheDocument()
  })
  it('shows a rejection reason without permitting another request', async () => {
    vi.mocked(api.getReturnRequest).mockResolvedValue({ ...returnSummary, status: 'REJECTED', adminNote: 'Hàng không đúng đơn', decidedAt: '2026-10-21T10:00:00Z' })
    mount('/account/orders/order-1')
    expect(await screen.findByText('Yêu cầu đã bị từ chối')).toBeInTheDocument()
    expect(screen.getByText(/Hàng không đúng đơn/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Yêu cầu hoàn hàng' })).not.toBeInTheDocument()
  })
  it('loads an approved request for a RETURNED order without claiming money was refunded', async () => {
    vi.mocked(orderApi.get).mockResolvedValue({ ...returnOrder, status: 'RETURNED' })
    vi.mocked(api.getReturnRequest).mockResolvedValue({ ...returnSummary, status: 'APPROVED', decidedAt: '2026-10-21T10:00:00Z' })
    mount('/account/orders/order-1')
    expect(await screen.findByText(/Đã chấp nhận hoàn hàng \(Đã hoàn kho/)).toBeInTheDocument()
    expect(screen.queryByText('Đã hoàn tiền')).not.toBeInTheDocument()
    expect(screen.queryByText('★ Viết đánh giá sản phẩm')).not.toBeInTheDocument()
  })
})

describe('Admin return list and detail', () => {
  it('renders account names/totals, filters, searches and paginates', async () => {
    vi.mocked(api.getAdminReturns).mockResolvedValue({ content: [returnSummary], page: 0, size: 20, totalElements: 25, totalPages: 2, last: false })
    mount('/admin/returns')
    expect(await screen.findByText('Tên tài khoản hiện tại')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Xem chi tiết hoàn hàng/ })).toHaveAttribute('href', expect.stringContaining('/admin/returns/return-1'))
    fireEvent.click(screen.getByRole('button', { name: 'Tất cả' }))
    await waitFor(() => expect(api.getAdminReturns).toHaveBeenLastCalledWith(expect.objectContaining({ status: '', page: 0 })))
    fireEvent.change(screen.getByRole('textbox', { name: /Tìm theo mã đơn/ }), { target: { value: '00001' } })
    fireEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))
    await waitFor(() => expect(api.getAdminReturns).toHaveBeenLastCalledWith(expect.objectContaining({ search: '00001' })))
    fireEvent.click(await screen.findByRole('button', { name: 'Trang sau' }))
    await waitFor(() => expect(api.getAdminReturns).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 })))
  })
  it('separates current account and original recipient, sends version and prevents double approve', async () => {
    const pending = deferred<typeof returnSummary>()
    vi.mocked(api.approveReturn).mockReturnValue(pending.promise)
    vi.mocked(api.getAdminReturnDetail).mockResolvedValueOnce(returnDetail).mockResolvedValue({ ...returnDetail,
      request: { ...returnSummary, status: 'APPROVED', version: 1 }, order: { ...returnOrder, status: 'RETURNED' } })
    mount('/admin/returns/return-1')
    expect(await screen.findByRole('heading', { name: 'Tài khoản khách hàng hiện tại' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Người nhận lúc đặt hàng' })).toBeInTheDocument()
    expect(screen.getByText('Tên tài khoản hiện tại')).toBeInTheDocument()
    expect(screen.getByText('Người nhận cũ')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Chấp nhận hoàn hàng' }))
    const dialog = screen.getByRole('dialog')
    expect(within(dialog).getByText(/Xác nhận đã nhận đủ hàng/)).toBeInTheDocument()
    fireEvent.change(within(dialog).getByRole('textbox'), { target: { value: 'Đã kiểm tra' } })
    fireEvent.submit(dialog.querySelector('form')!); fireEvent.submit(dialog.querySelector('form')!)
    expect(api.approveReturn).toHaveBeenCalledTimes(1)
    expect(api.approveReturn).toHaveBeenCalledWith('return-1', { expectedVersion: 0, adminNote: 'Đã kiểm tra' })
    expect(within(dialog).getByRole('button', { name: 'Đang xử lý…' })).toBeDisabled()
    await act(async () => pending.resolve({ ...returnSummary, status: 'APPROVED', version: 1 }))
    expect(await screen.findByText('Yêu cầu đã được chấp nhận')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Chấp nhận hoàn hàng' })).not.toBeInTheDocument()
    expect(screen.queryByText('Đã hoàn tiền')).not.toBeInTheDocument()
  })
  it('requires a rejection reason and reloads on version conflict instead of showing success', async () => {
    vi.mocked(api.rejectReturn).mockRejectedValue(new ApiError(409, 'RETURN_VERSION_CONFLICT'))
    vi.mocked(api.getAdminReturnDetail).mockResolvedValueOnce(returnDetail).mockResolvedValue({ ...returnDetail, request: { ...returnSummary, status: 'APPROVED', version: 1 } })
    mount('/admin/returns/return-1')
    fireEvent.click(await screen.findByRole('button', { name: 'Từ chối hoàn hàng' }))
    const dialog = screen.getByRole('dialog')
    expect(within(dialog).getByRole('button', { name: 'Xác nhận từ chối' })).toBeDisabled()
    fireEvent.change(within(dialog).getByRole('textbox'), { target: { value: 'Không đúng hàng' } })
    fireEvent.submit(dialog.querySelector('form')!)
    expect(await screen.findByText(/Yêu cầu vừa được Admin khác cập nhật/)).toBeInTheDocument()
    expect(await screen.findByText('Yêu cầu đã được chấp nhận')).toBeInTheDocument()
    expect(api.getAdminReturnDetail).toHaveBeenCalledTimes(2)
    expect(api.rejectReturn).toHaveBeenCalledWith('return-1', { expectedVersion: 0, reason: 'Không đúng hàng' })
    expect(screen.queryByRole('button', { name: 'Từ chối hoàn hàng' })).not.toBeInTheDocument()
  })
  it('does not render false empty state when the list request fails', async () => {
    vi.mocked(api.getAdminReturns).mockRejectedValue(new ApiError(503, 'NETWORK_UNAVAILABLE'))
    mount('/admin/returns')
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(screen.queryByText(/Không có yêu cầu phù hợp/)).not.toBeInTheDocument()
  })
  it('ignores stale list responses after filters change', async () => {
    const old = deferred<Awaited<ReturnType<typeof api.getAdminReturns>>>()
    vi.mocked(api.getAdminReturns).mockReturnValueOnce(old.promise).mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true })
    mount('/admin/returns')
    fireEvent.click(screen.getByRole('button', { name: 'Đã từ chối' }))
    await screen.findByText(/Không có yêu cầu phù hợp/)
    await act(async () => old.resolve({ content: [returnSummary], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }))
    expect(screen.queryByText('Tên tài khoản hiện tại')).not.toBeInTheDocument()
  })
  it('drops a late detail response after navigating to another request', async () => {
    const old = deferred<typeof returnDetail>()
    vi.mocked(api.getAdminReturnDetail).mockReturnValueOnce(old.promise).mockResolvedValue({ ...returnDetail,
      request: { ...returnSummary, id: 'return-2', orderNumber: 'FS-NEW' }, order: { ...returnOrder, orderNumber: 'FS-NEW' } })
    function NavigateRequest() { const navigate = useNavigate(); return <button onClick={() => navigate('/admin/returns/return-2')}>Yêu cầu khác</button> }
    mount('/admin/returns/return-1', <NavigateRequest />)
    fireEvent.click(screen.getByRole('button', { name: 'Yêu cầu khác' }))
    expect(await screen.findByRole('heading', { name: 'FS-NEW' })).toBeInTheDocument()
    await act(async () => old.resolve(returnDetail))
    expect(screen.getByRole('heading', { name: 'FS-NEW' })).toBeInTheDocument()
  })
})
