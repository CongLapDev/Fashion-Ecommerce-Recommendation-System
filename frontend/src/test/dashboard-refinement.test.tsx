import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter, useNavigate } from 'react-router-dom'
import { adminInventoryApi } from '../api/inventory'
import { AdminInventoryPage } from '../pages/AdminInventoryPage'
import { DashboardOperationsPanel } from '../components/DashboardOperationsPanel'
import { dashboardOperations } from './dashboard-fixtures'
import { registrationSeries } from '../utils/dashboardGrowth'

vi.mock('../api/inventory')
beforeEach(() => { vi.mocked(adminInventoryApi.list).mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 21, totalPages: 2, last: false }) })
afterEach(() => { cleanup(); vi.resetAllMocks() })

it('links each stock alert to its exact server filter and active catalog scope', () => {
  render(<MemoryRouter><DashboardOperationsPanel data={dashboardOperations} loading={false} error="" stale={false} refresh={vi.fn()} /></MemoryRouter>)
  expect(screen.getByRole('link', { name: /SKU sắp hết hàng/ })).toHaveAttribute('href', '/admin/inventory?stockStatus=LOW&activeOnly=true')
  expect(screen.getByRole('link', { name: /SKU hết hàng/ })).toHaveAttribute('href', '/admin/inventory?stockStatus=OUT_OF_STOCK&activeOnly=true')
})

it('applies deep-linked stock filter, preserves it on paging/search and restores filters on Back', async () => {
  function Back() { const navigate = useNavigate(); return <button onClick={() => navigate(-1)}>Quay lại kiểm thử</button> }
  render(<MemoryRouter initialEntries={['/admin/inventory?stockStatus=LOW&activeOnly=true']}><AdminInventoryPage /><Back /></MemoryRouter>)
  await waitFor(() => expect(adminInventoryApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ stockStatus: 'LOW', activeOnly: true, page: 0 })))
  expect(screen.getByRole('combobox', { name: 'Trạng thái tồn kho' })).toHaveValue('LOW')
  fireEvent.click(screen.getByRole('button', { name: 'Trang sau' }))
  await waitFor(() => expect(adminInventoryApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ stockStatus: 'LOW', activeOnly: true, page: 1 })))
  fireEvent.change(screen.getByRole('combobox'), { target: { value: 'OUT_OF_STOCK' } })
  await waitFor(() => expect(adminInventoryApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ stockStatus: 'OUT_OF_STOCK', activeOnly: true, page: 0 })))
  fireEvent.click(screen.getByRole('button', { name: 'Quay lại kiểm thử' }))
  await waitFor(() => expect(screen.getByRole('combobox')).toHaveValue('LOW'))
  fireEvent.change(screen.getByRole('searchbox'), { target: { value: 'PH11' } })
  fireEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))
  await waitFor(() => expect(adminInventoryApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ q: 'PH11', stockStatus: 'LOW', activeOnly: true, page: 0 })))
})

it('zero-fills registration days and calculates cumulative growth only inside the selected window', () => {
  expect(registrationSeries([{ date: '2026-10-02', count: 2 }, { date: '2026-10-04', count: 3 }], '2026-10-01', '2026-10-04')).toEqual([
    { date: '2026-10-01', count: 0, cumulative: 0 }, { date: '2026-10-02', count: 2, cumulative: 2 }, { date: '2026-10-03', count: 0, cumulative: 2 }, { date: '2026-10-04', count: 3, cumulative: 5 },
  ])
})
