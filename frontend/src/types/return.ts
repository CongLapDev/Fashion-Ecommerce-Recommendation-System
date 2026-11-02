import type { Page } from './catalog'
import type { OrderDetail } from './order'

export type ReturnStatus = 'REQUESTED' | 'APPROVED' | 'REJECTED'
export type ReturnEligibilityResponse = {
  eligible: boolean
  reason: string | null
  deliveredAt: string | null
  deadline: string | null
}
export type ReturnSummaryResponse = {
  id: string
  orderId: string
  orderNumber: string
  userId: string
  status: ReturnStatus
  reason: string
  adminNote: string | null
  requestedAt: string
  decidedAt: string | null
  decidedBy: string | null
  version: number
  customerName: string | null
  totalAmount: number
}
export type ReturnDetailResponse = {
  request: ReturnSummaryResponse
  order: OrderDetail
  customerName: string | null
  customerEmail: string | null
  contactPhone: string | null
  deliveredAt: string | null
  deadline: string | null
}
export type ReturnPage = Page<ReturnSummaryResponse>
export type AdminReturnFilters = { page?: number; size?: number; status?: ReturnStatus | ''; search?: string }

export function isReturnStatus(value: string): value is ReturnStatus {
  return value === 'REQUESTED' || value === 'APPROVED' || value === 'REJECTED'
}
