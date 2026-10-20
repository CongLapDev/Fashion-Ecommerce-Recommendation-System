import type { Page } from './catalog'
import type { OrderStatus, PaymentStatus } from './order'

export type UserStatus = 'ACTIVE' | 'INACTIVE' | 'BANNED'
export type AdminUser = {
  id: string; email: string; fullName: string; avatarUrl: string | null; status: UserStatus
  emailVerified: boolean; createdAt: string; securityVersion: number; roles: string[]
}
export type UserFilters = { search?: string; role?: string; status?: string; verified?: string; from?: string; to?: string; page?: number; size?: number }
export type UserPage = Page<AdminUser>
export type AdminUserDetail = {
  user: AdminUser; phone: string | null
  orders: { totalOrders: number; deliveredOrders: number; returnedOrders: number; deliveredPaidAmount: number
    recentOrders: { id: string; orderNumber: string; status: OrderStatus; paymentStatus: PaymentStatus; totalAmount: number; orderedAt: string }[] }
  recommendation: { lastComputedAt: string | null; candidateCount: number | null; cacheAvailable: boolean }
  statusHistory: { adminId: string | null; previousStatus: UserStatus; status: UserStatus; reason: string; securityVersion: number; createdAt: string }[]
}
export type UserStatusCommand = { status: 'BANNED' | 'RESTORE'; reason: string; expectedSecurityVersion: number }
export type RecomputeResult = { status: string; userId: string; candidateCount: number; computedAt: string }
