import { api } from './client'
import type { CheckoutInput, CheckoutResult, OrderDetail, OrderPage, OrderStatus, SavedAddress } from '../types/order'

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
}
