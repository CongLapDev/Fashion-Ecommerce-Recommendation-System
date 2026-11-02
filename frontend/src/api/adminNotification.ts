import { api, apiStream } from './client'
import type { Page } from '../types/catalog'
import type { AdminNotification, AdminNotificationUnreadCount } from '../types/adminNotification'

const base = '/v1/admin/notifications'
export const adminNotificationApi = {
  list: (page: number, unreadOnly: boolean, signal?: AbortSignal) =>
    api<Page<AdminNotification>>(`${base}?${new URLSearchParams({ page: String(page), size: '20', unreadOnly: String(unreadOnly) })}`, { signal }),
  count: (signal?: AbortSignal) => api<AdminNotificationUnreadCount>(`${base}/unread-count`, { signal }),
  read: (id: string, signal?: AbortSignal) => api<void>(`${base}/${encodeURIComponent(id)}/read`, { method: 'PUT', signal }),
  readAll: (signal?: AbortSignal) => api<void>(`${base}/read-all`, { method: 'PUT', signal }),
  stream: (signal: AbortSignal) => apiStream(`${base}/stream`, signal),
}
