import { api } from './client'
import type { AdminUser, AdminUserDetail, UserFilters, UserPage, UserStatusCommand, RecomputeResult } from '../types/adminUser'

export function getAdminUsers(filters: UserFilters, signal?: AbortSignal) {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(filters)) if (value !== '' && value !== undefined) params.set(key, String(value))
  return api<UserPage>(`/v1/admin/users?${params}`, { signal })
}
export const getAdminUser = (id: string) => api<AdminUserDetail>(`/v1/admin/users/${encodeURIComponent(id)}`)
export const changeUserStatus = (id: string, command: UserStatusCommand) => api<AdminUser>(`/v1/admin/users/${encodeURIComponent(id)}/status`, { method: 'PATCH', body: JSON.stringify(command) })
export const recomputeUser = (id: string) => api<RecomputeResult>(`/v1/admin/recommendations/users/${encodeURIComponent(id)}/recompute`, { method: 'POST' })
