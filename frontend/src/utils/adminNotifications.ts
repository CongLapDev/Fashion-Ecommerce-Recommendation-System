import type { AdminNotification } from '../types/adminNotification'

export const emptyUnreadByType = () => ({ ORDER_NEEDS_ACTION: 0, RETURN_REQUESTED: 0, REVIEW_PENDING: 0, LOW_STOCK_ALERT: 0 })

export const isNotificationReference = (id: string | null): id is string => !!id && /^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i.test(id)

export function notificationTarget(notification: AdminNotification): string | null {
  if (notification.refType === 'REVIEW' && notification.type === 'REVIEW_PENDING') return '/admin/reviews'
  if (!isNotificationReference(notification.refId)) return null
  const id = encodeURIComponent(notification.refId)
  if (notification.refType === 'ORDER' && notification.type === 'ORDER_NEEDS_ACTION') return `/admin/orders?orderId=${id}`
  if (notification.refType === 'RETURN' && notification.type === 'RETURN_REQUESTED') return `/admin/returns?returnId=${id}`
  if (notification.refType === 'INVENTORY' && notification.type === 'LOW_STOCK_ALERT') return `/admin/inventory?variantId=${id}`
  return null
}

const relative = new Intl.RelativeTimeFormat('vi', { numeric: 'auto' })
export function notificationTime(timestamp: string, now = Date.now()) {
  const seconds = Math.max(0, Math.floor((now - Date.parse(timestamp)) / 1000))
  if (!Number.isFinite(seconds)) return 'Không rõ thời gian'
  if (seconds < 60) return 'Vừa xong'
  if (seconds < 3600) return relative.format(-Math.floor(seconds / 60), 'minute')
  if (seconds < 86400) return relative.format(-Math.floor(seconds / 3600), 'hour')
  return relative.format(-Math.floor(seconds / 86400), 'day')
}
