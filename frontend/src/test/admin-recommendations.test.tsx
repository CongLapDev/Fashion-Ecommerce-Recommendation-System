import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router-dom'
import { AuthContext, type AuthState } from '../auth/auth-context'
import { AdminRecommendationsPage } from '../pages/AdminRecommendationsPage'
import { getRecommendationMetrics, type MetricsReport } from '../api/recommendationMetrics'
vi.mock('../api/recommendationMetrics')
const data: MetricsReport = {
  minImpressions: 20,
  overview: { window: { from: '2026-09-22', to: '2026-10-21', fromInclusive: '', toExclusive: '', asOf: '2026-10-21T05:00:00Z' }, timezone: 'Asia/Ho_Chi_Minh', metricVersion: 'exposure-cohort-v1', counts: { impressions: 10, clickedImpressions: 1, ctr: 10, visibleRenders: 9, personalizedRenders: 1, personalizedRate: 11.11 }, measurementStartedAt: '2026-10-21T01:00:00Z', placement: null, poolSource: null },
  series: { daily: [{ label: '2026-10-21', impressions: 10, clickedImpressions: 1, ctr: 10 }], placements: [{ label: 'HOME', impressions: 10, clickedImpressions: 1, ctr: 10 }], pools: [], fallbacks: [], origins: [] }, products: [],
  coverage: { asOf: '2026-10-21T05:00:00Z', eligibleCustomers: 2, coveredCustomers: 1, coverage: 50, freshWithin24h: 1, oldestComputedAt: null, newestComputedAt: null, schemaVersion: 2 },
}
const auth: AuthState = { userId: 'admin', roles: ['ROLE_ADMIN'], ready: true, authenticated: true, accept: vi.fn(), logout: vi.fn(), requireAuth: vi.fn() }
beforeEach(() => { vi.resetAllMocks(); vi.mocked(getRecommendationMetrics).mockResolvedValue(data) })
afterEach(cleanup)
function mount() { return render(<AuthContext.Provider value={auth}><MemoryRouter><AdminRecommendationsPage /></MemoryRouter></AuthContext.Provider>) }
it('renders weighted CTR, sample counts, coverage and default min20 without fabricated zeroes', async () => {
  mount(); expect(await screen.findByText('Chưa có sản phẩm đạt ngưỡng mẫu.')).toBeInTheDocument()
  expect(screen.getByText('50%')).toBeInTheDocument(); expect(screen.getByText('11,11%')).toBeInTheDocument()
  expect(screen.getByText(/1 \/ 10 impression/)).toBeInTheDocument()
  expect(getRecommendationMetrics).toHaveBeenCalledWith({ range: '30days', minImpressions: 20 })
})
it('applies date/placement/pool/minimum sample filters', async () => {
  mount(); await screen.findByText('Chưa có sản phẩm đạt ngưỡng mẫu.')
  fireEvent.click(screen.getByRole('button', { name: '7 ngày' }))
  await waitFor(() => expect(getRecommendationMetrics).toHaveBeenLastCalledWith(expect.objectContaining({ range: '7days' })))
  fireEvent.change(screen.getByLabelText('Placement'), { target: { value: 'PDP' } })
  fireEvent.change(screen.getByLabelText('Pool Source'), { target: { value: 'PERSONALIZED' } })
  fireEvent.change(screen.getByLabelText('Mẫu impression tối thiểu (Top)'), { target: { value: '1' } })
  fireEvent.click(screen.getByRole('button', { name: 'Áp dụng' }))
  await waitFor(() => expect(getRecommendationMetrics).toHaveBeenLastCalledWith(expect.objectContaining({ placement: 'PDP', poolSource: 'PERSONALIZED', minImpressions: 1 })))
  fireEvent.click(screen.getByRole('button', { name: 'Tùy chọn ngày' }))
  fireEvent.change(screen.getByLabelText('Từ ngày'), { target: { value: '2026-10-01' } }); fireEvent.change(screen.getByLabelText('Đến ngày'), { target: { value: '2026-10-21' } })
  fireEvent.click(screen.getByRole('button', { name: 'Áp dụng' }))
  await waitFor(() => expect(getRecommendationMetrics).toHaveBeenLastCalledWith(expect.objectContaining({ range: 'custom', from: '2026-10-01', to: '2026-10-21' })))
})
it('keeps previous data with stale feedback when refresh fails', async () => {
  mount(); await screen.findByText('50%'); vi.mocked(getRecommendationMetrics).mockRejectedValueOnce(new TypeError('offline'))
  fireEvent.click(screen.getByRole('button', { name: 'Làm mới số liệu' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Đang giữ dữ liệu cũ')
  expect(screen.getByText('50%')).toBeInTheDocument(); expect(screen.getByText(/Dữ liệu cũ; bộ lọc mới/)).toBeInTheDocument()
})
