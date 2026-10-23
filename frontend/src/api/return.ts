import { api, ApiError } from './client'
import type { AdminReturnFilters, ReturnDetailResponse, ReturnEligibilityResponse, ReturnPage, ReturnSummaryResponse } from '../types/return'

export const getReturnEligibility = (orderId: string) =>
  api<ReturnEligibilityResponse>(`/v1/orders/${encodeURIComponent(orderId)}/return-eligibility`)

export async function getReturnRequest(orderId: string): Promise<ReturnSummaryResponse | null> {
  try {
    return await api<ReturnSummaryResponse>(`/v1/orders/${encodeURIComponent(orderId)}/return-request`)
  } catch (cause) {
    if (cause instanceof ApiError && cause.status === 404 && cause.code === 'RETURN_NOT_FOUND') return null
    throw cause
  }
}

export const createReturnRequest = (orderId: string, data: { reason: string }) =>
  api<ReturnSummaryResponse>(`/v1/orders/${encodeURIComponent(orderId)}/return-request`, {
    method: 'POST', body: JSON.stringify({ reason: data.reason.trim() }),
  })

export function getAdminReturns({ page = 0, size = 20, status = '', search = '' }: AdminReturnFilters = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) })
  if (status) params.set('status', status)
  if (search.trim()) params.set('search', search.trim())
  return api<ReturnPage>(`/v1/admin/returns?${params}`)
}

export const getAdminPendingReturnsCount = () => api<{ count: number }>('/v1/admin/returns/pending-count')
export const getAdminReturnDetail = (id: string) => api<ReturnDetailResponse>(`/v1/admin/returns/${encodeURIComponent(id)}`)
export const approveReturn = (id: string, data: { expectedVersion: number; adminNote?: string }) =>
  api<ReturnSummaryResponse>(`/v1/admin/returns/${encodeURIComponent(id)}/approve`, {
    method: 'POST', body: JSON.stringify({ ...data, adminNote: data.adminNote?.trim() || undefined }),
  })
export const rejectReturn = (id: string, data: { expectedVersion: number; reason: string }) =>
  api<ReturnSummaryResponse>(`/v1/admin/returns/${encodeURIComponent(id)}/reject`, {
    method: 'POST', body: JSON.stringify({ ...data, reason: data.reason.trim() }),
  })
