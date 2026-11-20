import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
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
  expect(screen.getByText('1 / 10 lượt hiển thị')).toBeInTheDocument()
  expect(getRecommendationMetrics).toHaveBeenCalledWith({ range: '30days', minImpressions: 20 })
})
it('applies date/placement/pool/minimum sample filters', async () => {
  mount(); await screen.findByText('Chưa có sản phẩm đạt ngưỡng mẫu.')
  fireEvent.click(screen.getByRole('button', { name: '7 ngày' }))
  await waitFor(() => expect(getRecommendationMetrics).toHaveBeenLastCalledWith(expect.objectContaining({ range: '7days' })))
  fireEvent.change(screen.getByLabelText('Vị trí hiển thị'), { target: { value: 'PDP' } })
  fireEvent.change(screen.getByLabelText('Nguồn gợi ý'), { target: { value: 'PERSONALIZED' } })
  fireEvent.change(screen.getByLabelText('Lượt hiển thị tối thiểu'), { target: { value: '1' } })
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

it('opens help on demand and supports toggle, outside dismissal, Escape and focus restoration', async () => {
  mount(); await screen.findByText('50%')
  const trigger = screen.getByRole('button', { name: 'Giải thích: Tỷ lệ nhấn' })
  expect(screen.queryByText(/Cách tính: số lượt hiển thị có nhấn/)).not.toBeInTheDocument()
  fireEvent.click(trigger)
  const help = screen.getByRole('region', { name: 'Giải thích: Tỷ lệ nhấn' })
  expect(within(help).getByText(/100 lượt hiển thị có 10 lượt/)).toBeInTheDocument()
  expect(trigger).toHaveAttribute('aria-expanded', 'true')
  fireEvent.click(trigger)
  expect(help).not.toBeInTheDocument()
  fireEvent.click(trigger)
  fireEvent.pointerDown(screen.getByRole('heading', { name: 'Hiệu quả gợi ý' }))
  expect(screen.queryByRole('region', { name: 'Giải thích: Tỷ lệ nhấn' })).not.toBeInTheDocument()
  fireEvent.click(trigger)
  fireEvent.keyDown(document, { key: 'Escape' })
  expect(trigger).toHaveFocus()
  expect(trigger).toHaveAttribute('aria-expanded', 'false')
  fireEvent.click(trigger)
  fireEvent.click(screen.getByRole('button', { name: 'Đóng giải thích' }))
  expect(trigger).toHaveFocus()
})

it('translates report metadata, every known group code and unknown codes without changing API values', async () => {
  const points = (labels: string[]) => labels.map(label => ({ label, impressions: 10, clickedImpressions: 1, ctr: 10 }))
  vi.mocked(getRecommendationMetrics).mockResolvedValue({
    ...data,
    overview: { ...data.overview, placement: 'PDP', poolSource: 'PERSONALIZED' },
    series: {
      ...data.series,
      placements: points(['HOME', 'PDP', 'ADD_TO_CART', 'CART', 'CART_BESTSELLER']),
      pools: points(['PERSONALIZED', 'TRENDING', 'CATALOG_FALLBACK', 'BESTSELLER']),
      fallbacks: points(['NONE', 'CONTEXT_AUGMENTATION', 'LEGACY_POOL_ORIGIN_UNKNOWN', 'NO_TRENDING_POOL', 'GUEST', 'NO_PERSONALIZED_POOL', 'NO_POSITIVE_SALES']),
      origins: points(['POOL', 'CONTEXT_AUGMENTATION', 'SALES_RANKING', 'FUTURE_INTERNAL_CODE']),
    },
  })
  const { container } = mount(); await screen.findByText('50%')
  expect(screen.getByText(/Kỳ hiển thị: 22\/09\/2026 – 21\/10\/2026 · Chi tiết sản phẩm · Cá nhân hóa/)).toBeInTheDocument()
  expect(screen.getByText('Chưa có danh sách cá nhân hóa')).toBeInTheDocument()
  expect(screen.getByText('Xếp hạng bán chạy')).toBeInTheDocument()
  expect(screen.getByText('Chưa xác định')).toBeInTheDocument()
  expect(container.textContent).not.toMatch(/Impression|Clicked|CTR|Placement|Pool|PERSONALIZED|TRENDING|CATALOG_FALLBACK|HOME|PDP|ADD_TO_CART|CART|NONE|CONTEXT_AUGMENTATION|SALES_RANKING|FUTURE_INTERNAL_CODE|Asia\/Ho_Chi_Minh/)
  expect(screen.getByRole('option', { name: 'Cá nhân hóa' })).toHaveValue('PERSONALIZED')
  expect(screen.getByRole('option', { name: 'Chi tiết sản phẩm' })).toHaveValue('PDP')
})

it('explains current coverage separately from the selected reporting period', async () => {
  mount(); await screen.findByText('50%')
  fireEvent.click(screen.getByRole('button', { name: 'Giải thích: Độ phủ hồ sơ' }))
  expect(screen.getByRole('region', { name: 'Giải thích: Độ phủ hồ sơ' })).toHaveTextContent('trạng thái hiện tại, độc lập với khoảng ngày')
  fireEvent.focus(screen.getByRole('button', { name: 'Giải thích: Phạm vi đo lường' }))
  expect(screen.queryByRole('region', { name: 'Giải thích: Độ phủ hồ sơ' })).not.toBeInTheDocument()
})
