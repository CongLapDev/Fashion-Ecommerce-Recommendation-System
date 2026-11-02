import type { OrderDetail } from '../types/order'
import type { ReturnDetailResponse, ReturnEligibilityResponse, ReturnSummaryResponse } from '../types/return'

export const returnOrder: OrderDetail = {
  id: 'order-1', orderNumber: 'FS-20261021-00001', status: 'DELIVERED', paymentStatus: 'PAID', paymentMethod: 'COD',
  shippingMethod: 'STANDARD', totalAmount: 210000, subtotal: 200000, discountAmount: 20000, shippingFee: 30000,
  couponCode: 'SAVE10', orderedAt: '2026-10-10T08:00:00Z', notes: null,
  shippingAddress: { name: 'Người nhận cũ', phone: '0900000000', street: 'Địa chỉ lúc đặt hàng', ward: 'P1', district: 'Q1', province: 'HCM' },
  items: [{ id: 'item-1', variantId: 'variant-1', productId: 'product-1', productName: 'Áo sơ mi', sku: 'SHIRT-M', size: 'M', color: 'Đen', quantity: 2, unitPrice: 100000, subtotal: 200000 }],
  history: [{ id: 'history-1', status: 'DELIVERED', note: null, createdAt: '2026-10-19T08:00:00Z', changedBy: null }],
}
export const eligibleReturn: ReturnEligibilityResponse = { eligible: true, reason: null, deliveredAt: '2026-10-19T08:00:00Z', deadline: '2026-10-26T08:00:00Z' }
export const returnSummary: ReturnSummaryResponse = {
  id: 'return-1', orderId: returnOrder.id, orderNumber: returnOrder.orderNumber, userId: 'user-1', status: 'REQUESTED',
  reason: 'Không vừa size', adminNote: null, requestedAt: '2026-10-21T08:00:00Z', decidedAt: null, decidedBy: null,
  version: 0, customerName: 'Tên tài khoản hiện tại', totalAmount: returnOrder.totalAmount,
}
export const returnDetail: ReturnDetailResponse = {
  request: returnSummary, order: returnOrder, customerName: 'Tên tài khoản hiện tại', customerEmail: 'customer@example.com',
  contactPhone: returnOrder.shippingAddress.phone, deliveredAt: eligibleReturn.deliveredAt, deadline: eligibleReturn.deadline,
}
export function deferred<T>() {
  let resolve!: (value: T) => void
  let reject!: (cause: unknown) => void
  const promise = new Promise<T>((done, fail) => { resolve = done; reject = fail })
  return { promise, resolve, reject }
}
