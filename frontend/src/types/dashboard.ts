import type { OrderStatus, PaymentMethod, PaymentStatus } from './order'

export type DashboardRange = 'today' | '7days' | '30days' | 'custom'
export type DashboardFilters = { range: DashboardRange; from?: string; to?: string; asOf?: string }
export type ReportWindow = { from: string; to: string; fromInclusive: string; toExclusive: string; asOf: string }
export type DashboardKpis = { deliveredRevenue: number; returnDeduction: number; adjustedRevenue: number; placedOrders: number; deliveredOrders: number; approvedReturns: number; aov: number | null; cancellationRate: number | null }
export type DashboardOverview = { window: ReportWindow; timezone: string; current: DashboardKpis; previous: DashboardKpis; growthPercent: Record<string, number | null>; excludedDeliveryEvidence: number }
export type DashboardOrder = { id: string; orderNumber: string; userId: string; status: OrderStatus; paymentStatus: PaymentStatus; paymentMethod: PaymentMethod; totalAmount: number; orderedAt: string }
export type DashboardOperations = { updatedAt: string; codPending: { count: number; oldest: DashboardOrder[] }; pendingReviews: number; stock: { lowStockSkus: number; outOfStockSkus: number }; catalog: { totalProducts: number; active: number; draft: number; inactive: number } }
export type DashboardSeries = {
  daily: { date: string; deliveredRevenue: number; returnDeduction: number; deliveredOrders: number }[]
  statuses: { label: string; orders: number; revenue: number }[]
  payments: { label: string; orders: number; revenue: number }[]
  categories: { id: string | null; name: string; deliveredRevenue: number; returnDeduction: number; adjustedRevenue: number; historicalApproximation: boolean }[]
}
export type DashboardProduct = { id: string | null; name: string; imageUrl: string | null; soldQuantity: number; soldAmount: number; returnedQuantity: number; returnAmount: number }
export type DashboardCustomer = { id: string; name: string; email: string | null; orders: number; deliveredRevenue: number; returnDeduction: number }
export type CustomersOverview = { totalUsers: number; newUsers: number; newestToday: { id: string; fullName: string; email: string; avatarUrl: string | null; verified: boolean; createdAt: string }[]; registrations: { date: string; count: number }[] }
export type DashboardReport = { overview: DashboardOverview; series: DashboardSeries; products: DashboardProduct[]; customers: DashboardCustomer[]; users: CustomersOverview }
