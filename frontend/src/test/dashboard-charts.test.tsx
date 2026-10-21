import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { DashboardCharts } from '../components/DashboardCharts'
import { DashboardUserGrowth } from '../components/DashboardUserGrowth'
import { dashboardReport } from './dashboard-fixtures'
beforeEach(() => {
  // Happy DOM has no layout; provide real dimensions at the chart's DOM boundary.
  vi.spyOn(Element.prototype, 'getBoundingClientRect').mockReturnValue({ x: 0, y: 0, top: 0, left: 0, right: 600, bottom: 300, width: 600, height: 300, toJSON: () => ({}) })
})
afterEach(() => { cleanup(); vi.restoreAllMocks() })

it('renders actual chart surfaces, visual legends, negative revenue and payment shares', async () => {
  const { container } = render(<DashboardCharts series={{ ...dashboardReport.series, payments: [{ label: 'COD', orders: 3, revenue: 300000 }, { label: 'ZALOPAY', orders: 1, revenue: 100000 }] }} />)
  expect(screen.getByText('Doanh thu sau điều chỉnh âm')).toBeInTheDocument()
  expect(screen.getByText('75%')).toBeInTheDocument()
  expect(screen.getByText('25%')).toBeInTheDocument()
  expect(screen.getByRole('img', { name: /donut cơ cấu thanh toán/ })).toBeInTheDocument()
  await waitFor(() => expect(container.querySelectorAll('.recharts-surface').length).toBe(2))
  expect(container.querySelector('.recharts-bar-rectangle path')).toHaveAttribute('fill', '#b54835')
  expect(container.querySelector('.recharts-line-dot')).toBeInTheDocument()
})

it('offers daily and cumulative growth without relabeling cumulative counts as total accounts', () => {
  render(<DashboardUserGrowth users={{ ...dashboardReport.users, registrations: [{ date: '2026-10-21', count: 3 }] }} window={dashboardReport.overview.window} />)
  expect(screen.getByRole('button', { name: 'Mỗi ngày' })).toHaveAttribute('aria-pressed', 'true')
  fireEvent.click(screen.getByRole('button', { name: 'Lũy kế trong kỳ' }))
  expect(screen.getByRole('button', { name: 'Lũy kế trong kỳ' })).toHaveAttribute('aria-pressed', 'true')
  expect(screen.getByText('Lũy kế đăng ký mới tính từ đầu kỳ báo cáo')).toBeInTheDocument()
})
