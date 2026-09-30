import { api } from './client'
import type { Page } from '../types/catalog'
import type { Coupon, CouponInput, CouponValidation, CouponValidationInput } from '../types/promotion'

type CouponQuery = { page: number; size: number; q?: string; active?: boolean }

function queryString(query: CouponQuery) {
  const params = new URLSearchParams({ page: String(query.page), size: String(query.size) })
  if (query.q) params.set('q', query.q)
  if (query.active !== undefined) params.set('active', String(query.active))
  return params.toString()
}

export const couponApi = {
  validate: (value: CouponValidationInput) => api<CouponValidation>('/v1/coupons/validate', {
    method: 'POST',
    body: JSON.stringify(value),
  }),
}

export const adminCouponApi = {
  list: (query: CouponQuery) => api<Page<Coupon>>(`/v1/admin/coupons?${queryString(query)}`),
  save: (value: CouponInput, id?: string) => api<Coupon>(`/v1/admin/coupons${id ? `/${id}` : ''}`, {
    method: id ? 'PUT' : 'POST',
    body: JSON.stringify(value),
  }),
  delete: (id: string) => api<void>(`/v1/admin/coupons/${id}`, { method: 'DELETE' }),
}
