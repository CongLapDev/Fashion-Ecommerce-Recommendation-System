import type { ReturnStatus } from '../types/return'

export const returnLabels: Record<ReturnStatus, string> = {
  REQUESTED: 'Chờ Admin liên hệ & xử lý',
  APPROVED: 'Yêu cầu đã được chấp nhận',
  REJECTED: 'Yêu cầu đã bị từ chối',
}
export const returnAcceptedMessage = 'Đã chấp nhận hoàn hàng (Đã hoàn kho và lượt sử dụng ưu đãi).'
export const returnMoney = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const dateFormat = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short', timeZone: 'Asia/Ho_Chi_Minh' })
export function returnDate(value: string | null) {
  return value ? dateFormat.format(new Date(value)) : 'Chưa có thông tin'
}
