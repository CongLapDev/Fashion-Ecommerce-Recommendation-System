import { api, apiBlob } from './client'
import type { DashboardFilters, DashboardOverview, DashboardOperations, DashboardOrder, DashboardSeries, DashboardProduct, DashboardCustomer, CustomersOverview, DashboardReport } from '../types/dashboard'

const base = '/v1/admin/dashboard'
function query(filters: DashboardFilters) { const params = new URLSearchParams(); for (const [key, value] of Object.entries(filters)) if (value) params.set(key, value); return params }
export const getDashboardOperations = () => api<DashboardOperations>(`${base}/operations`)
export const getRecentDashboardOrders = () => api<DashboardOrder[]>(`${base}/recent-orders`)
export async function getDashboardReport(filters: DashboardFilters): Promise<DashboardReport> {
  const overview = await api<DashboardOverview>(`${base}/overview?${query(filters)}`)
  const shared = query({ range: 'custom', from: overview.window.from, to: overview.window.to, asOf: overview.window.asOf })
  const [series, products, customers, users] = await Promise.all([
    api<DashboardSeries>(`${base}/series?${shared}`), api<DashboardProduct[]>(`${base}/top-products?${shared}`),
    api<DashboardCustomer[]>(`${base}/top-customers?${shared}`), api<CustomersOverview>(`${base}/customers-overview?${shared}`),
  ])
  return { overview, series, products, customers, users }
}
export const exportDashboard = (filters: DashboardFilters) => apiBlob(`${base}/export?${query(filters)}`)
