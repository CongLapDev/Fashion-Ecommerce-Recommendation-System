export type AdminNotificationType = 'ORDER_NEEDS_ACTION' | 'RETURN_REQUESTED' | 'REVIEW_PENDING' | 'LOW_STOCK_ALERT'
export type AdminUnreadByType = Record<AdminNotificationType, number>
export type AdminNotificationUnreadCount = { count: number; byType: AdminUnreadByType }

export type AdminNotification = {
  id: string
  type: AdminNotificationType
  title: string
  content: string | null
  refType: 'ORDER' | 'RETURN' | 'REVIEW' | 'INVENTORY' | null
  refId: string | null
  createdAt: string
  isRead: boolean
  readAt: string | null
}
