import type { OrderStatus, PaymentMethod, PaymentStatus } from '../types/order'

export function statusLabel(status: OrderStatus) {
  return ({ PENDING: 'Chờ xử lý', CONFIRMED: 'Đã xác nhận', PROCESSING: 'Đang chuẩn bị', SHIPPED: 'Đang giao', DELIVERED: 'Đã giao', COMPLETED: 'Hoàn tất', CANCELLED: 'Đã hủy', RETURNED: 'Đã trả hàng' })[status]
}

export function paymentMethodLabel(method: PaymentMethod) {
  return ({ COD: 'Thanh toán khi nhận hàng', ZALOPAY: 'ZaloPay' })[method]
}

export function paymentStatusLabel(status: PaymentStatus) {
  return ({ PENDING: 'Chờ thanh toán', PAID: 'Đã thanh toán', FAILED: 'Thanh toán thất bại', REFUNDED: 'Cần hoàn tiền thủ công' })[status]
}

const SYSTEM_HISTORY_NOTES: Record<string, string> = {
  'Return approved; manual refund not confirmed': 'Đã chấp nhận hoàn hàng. Đã hoàn kho và lượt sử dụng ưu đãi; admin sẽ chủ động liên hệ hỗ trợ bạn.',
  'Order placed': 'Đơn hàng đã được đặt thành công.',
  'Cancelled by customer': 'Khách hàng đã hủy đơn.',
  'ZaloPay payment confirmed': 'Thanh toán ZaloPay đã được xác nhận.',
  'ZaloPay payment failed': 'Thanh toán ZaloPay không thành công.',
  'ZaloPay payment expired': 'Thời gian thanh toán ZaloPay đã hết hạn.',
  'Payment provider initialization failed': 'Không thể khởi tạo cổng thanh toán.',
}

export function historyNoteLabel(note: string | null | undefined, status: OrderStatus) {
  if (!note) return ''
  const normalized = note.trim()
  if (SYSTEM_HISTORY_NOTES[normalized]) return SYSTEM_HISTORY_NOTES[normalized]
  if (/^Updated by admin to [A-Z_]+$/.test(normalized)) {
    return `Quản trị viên đã cập nhật trạng thái thành “${statusLabel(status)}”.`
  }
  return normalized
}
