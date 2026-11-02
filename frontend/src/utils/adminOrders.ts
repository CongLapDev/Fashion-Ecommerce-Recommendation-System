import type { OrderStatus, OrderSummary } from '../types/order'

export const orderStates: OrderStatus[] = ['PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'COMPLETED', 'CANCELLED', 'RETURNED']
export const workTabs = [
  { key: 'cod', label: 'COD chờ xác nhận', status: 'PENDING', method: 'COD', count: 'codPending' },
  { key: 'confirmed', label: 'Chờ chuẩn bị', status: 'CONFIRMED', method: '', count: 'confirmed' },
  { key: 'processing', label: 'Chờ bàn giao', status: 'PROCESSING', method: '', count: 'processing' },
  { key: 'shipped', label: 'Đang giao', status: 'SHIPPED', method: '', count: 'shipped' },
  { key: 'all', label: 'Tất cả', status: '', method: '', count: 'total' },
] as const
const next: Partial<Record<OrderStatus, OrderStatus>> = { PENDING: 'CONFIRMED', CONFIRMED: 'PROCESSING', PROCESSING: 'SHIPPED', SHIPPED: 'DELIVERED', DELIVERED: 'COMPLETED' }
export const actionLabels: Partial<Record<OrderStatus, string>> = {
  CONFIRMED: 'Xác nhận đơn', PROCESSING: 'Chuẩn bị hàng', SHIPPED: 'Bàn giao vận chuyển', DELIVERED: 'Xác nhận đã giao', COMPLETED: 'Hoàn tất đơn', CANCELLED: 'Hủy đơn',
}
export function nextOrderAction(order: OrderSummary) {
  if (order.paymentMethod === 'ZALOPAY' && order.paymentStatus !== 'PAID') return undefined
  return next[order.status]
}
export const orderMoney = (value: number) => new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(value)
export function waitingTime(orderedAt: string) {
  const minutes = Math.max(0, Math.floor((Date.now() - new Date(orderedAt).getTime()) / 60000))
  if (minutes < 1) return 'Vừa đặt'
  if (minutes < 60) return `Đã chờ ${minutes} phút`
  if (minutes < 1440) return `Đã chờ ${Math.floor(minutes / 60)} giờ ${minutes % 60} phút`
  return `Đã chờ ${Math.floor(minutes / 1440)} ngày`
}
