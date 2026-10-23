import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router-dom'
import * as api from '../api/dashboard'
import { AdminDashboardPage } from '../pages/AdminDashboardPage'
import { dashboardOperations, dashboardReport } from './dashboard-fixtures'
import { AuthContext, type AuthState } from '../auth/auth-context'
vi.mock('../api/dashboard')
vi.mock('../components/DashboardCharts', () => ({ DashboardCharts: () => null }))
vi.mock('../components/DashboardUserGrowth', () => ({ DashboardUserGrowth: () => null }))
beforeEach(() => {
  vi.resetAllMocks()
  vi.mocked(api.getDashboardReport).mockResolvedValue(dashboardReport)
  vi.mocked(api.getDashboardOperations).mockResolvedValue(dashboardOperations)
  vi.mocked(api.getRecentDashboardOrders).mockResolvedValue([])
  Object.defineProperty(document, 'hidden', { configurable: true, value: false })
})
afterEach(() => { cleanup(); vi.restoreAllMocks() })
const auth: AuthState = { userId: 'admin-1', ready: true, authenticated: true, roles: ['ROLE_ADMIN'], accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
function mount() { return render(<AuthContext.Provider value={auth}><MemoryRouter><AdminDashboardPage /></MemoryRouter></AuthContext.Provider>) }
it('renders negative adjusted revenue, undefined AOV and actionable COD-only links', async () => {
  mount()
  expect(await screen.findByText('COD-OLD')).toBeInTheDocument()
  expect((await screen.findByRole('heading', { name: /^Doanh thu sau điều chỉnh/ })).closest('article')).toHaveTextContent(/-90\.000\s*₫/)
  const aov = screen.getByText('AOV trước điều chỉnh trả').closest('article')!
  expect(within(aov).getByText('—')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: /COD chờ xác nhận/ })).toHaveAttribute('href', '/admin/orders?paymentMethod=COD&status=PENDING')
  expect(api.getDashboardReport).toHaveBeenCalledWith({ range: '30days' })
})
it('changes period without refetching operations, applies custom dates, and rejects oversized periods', async () => {
  mount(); await screen.findByText('COD-OLD')
  fireEvent.click(screen.getByRole('button', { name: '7 ngày' }))
  await waitFor(() => expect(api.getDashboardReport).toHaveBeenLastCalledWith({ range: '7days' }))
  expect(api.getDashboardOperations).toHaveBeenCalledTimes(1)
  fireEvent.click(screen.getByRole('button', { name: 'Tùy chọn ngày' }))
  fireEvent.change(screen.getByLabelText('Từ ngày (giờ Việt Nam)'), { target: { value: '2026-10-01' } })
  fireEvent.change(screen.getByLabelText('Đến ngày (giờ Việt Nam)'), { target: { value: '2026-10-21' } })
  fireEvent.click(screen.getByRole('button', { name: 'Áp dụng' }))
  await waitFor(() => expect(api.getDashboardReport).toHaveBeenLastCalledWith({ range: 'custom', from: '2026-10-01', to: '2026-10-21' }))
  fireEvent.change(screen.getByLabelText('Từ ngày (giờ Việt Nam)'), { target: { value: '2024-01-01' } })
  fireEvent.click(screen.getByRole('button', { name: 'Áp dụng' }))
  expect(screen.getByRole('alert')).toHaveTextContent('tối đa 366 ngày')
})
it('preserves old report on refresh error and prevents exporting stale results', async () => {
  mount(); await screen.findByRole('heading', { name: /^Doanh thu sau điều chỉnh/ })
  vi.mocked(api.getDashboardReport).mockRejectedValueOnce(new Error('offline'))
  fireEvent.click(screen.getByRole('button', { name: 'Làm mới báo cáo' }))
  expect(await screen.findByText(/Đang giữ dữ liệu cũ/)).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: /^Doanh thu sau điều chỉnh/ }).closest('article')).toHaveTextContent(/-90\.000\s*₫/)
  expect(screen.getByRole('button', { name: 'Xuất CSV' })).toBeDisabled()
})
it('exports the displayed window with its server asOf', async () => {
  vi.mocked(api.exportDashboard).mockResolvedValue(new Blob(['csv']))
  vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:dashboard')
  vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {})
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {})
  mount(); await screen.findByRole('heading', { name: /^Doanh thu sau điều chỉnh/ })
  fireEvent.click(screen.getByRole('button', { name: 'Xuất CSV' }))
  await waitFor(() => expect(api.exportDashboard).toHaveBeenCalledWith({ range: 'custom', from: '2026-09-22', to: '2026-10-21', asOf: '2026-10-21T05:00:00Z' }))
})
