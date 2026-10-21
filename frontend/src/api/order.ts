import { api } from './client'
import type { CheckoutInput, CheckoutResult, CreateAddressInput, OrderDetail, OrderPage, OrderStatus, PaymentReturnResponse, PaymentStatus, SavedAddress, ZaloPayReturnPayload } from '../types/order'

export const orderApi = {
  checkout: (input: CheckoutInput) => api<CheckoutResult>('/v1/orders/checkout', {
    method: 'POST',
    body: JSON.stringify(input),
  }),
  list: (status: OrderStatus | '', page: number, size = 10) => {
    const query = new URLSearchParams({ page: String(page), size: String(size) })
    if (status) query.set('status', status)
    return api<OrderPage>(`/v1/orders?${query}`)
  },
  get: (id: string) => api<OrderDetail>(`/v1/orders/${id}`),
  cancel: (id: string, reason?: string) => api<OrderDetail>(`/v1/orders/${id}/cancel`, {
    method: 'POST',
    body: JSON.stringify({ reason: reason || undefined }),
  }),
  addresses: () => api<SavedAddress[]>('/v1/users/me/addresses'),
  addAddress: (input: CreateAddressInput) => api<SavedAddress>('/v1/users/me/addresses', {
    method: 'POST',
    body: JSON.stringify(input),
  }),
  verifyZaloPayReturn: (payload: ZaloPayReturnPayload) =>
    api<PaymentReturnResponse>('/v1/payments/zalopay/verify-return', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
}

type AdminOrderFilters = {
  status?: OrderStatus | ''
  paymentStatus?: PaymentStatus | ''
  paymentMethod?: import('../types/order').PaymentMethod | ''
  search?: string
  page?: number
  size?: number
}

export const adminOrderApi = {
  list: ({ status = '', paymentStatus = '', paymentMethod = '', search = '', page = 0, size = 20 }: AdminOrderFilters = {}) => {
    const query = new URLSearchParams({ page: String(page), size: String(size) })
    if (status) query.set('status', status)
    if (paymentStatus) query.set('paymentStatus', paymentStatus)
    if (paymentMethod) query.set('paymentMethod', paymentMethod)
    if (search) query.set('search', search)
    return api<OrderPage>(`/v1/admin/orders?${query}`)
  },
  get: (id: string) => api<OrderDetail>(`/v1/admin/orders/${id}`),
  updateStatus: (id: string, status: OrderStatus, note?: string) =>
    api<OrderDetail>(`/v1/admin/orders/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status, note: note?.trim() || undefined }),
    }),
}
