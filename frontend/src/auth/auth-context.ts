import { createContext, useContext } from 'react'
import type { TokenPair } from '../api/client'

export type RequireAuthOptions = {
  returnTo?: string
  intent?: 'wishlist' | 'checkout' | 'review' | 'account' | string
  message?: string
  title?: string
  triggerElement?: HTMLElement | null
}

export type AuthState = {
  userId: string | null
  authenticated: boolean
  ready: boolean
  /** Danh sách role của user hiện tại, ví dụ ["ROLE_CUSTOMER"] hay ["ROLE_ADMIN"] */
  roles: string[]
  accept: (pair: TokenPair) => void
  logout: () => Promise<void>
  requireAuth: (options?: RequireAuthOptions) => boolean
}

export function decodeUserId(token: string | null): string | null {
  if (!token) return null
  try {
    const payload: { sub?: unknown } = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return typeof payload.sub === 'string' && payload.sub.length > 0 ? payload.sub : null
  } catch {
    return null
  }
}

/** Đọc mảng roles từ JWT payload (không throw, trả mảng rỗng nếu lỗi) */
export function decodeRoles(token: string | null): string[] {
  if (!token) return []
  try {
    const payload = JSON.parse(
      atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))
    ) as { roles?: string[] }
    return payload.roles ?? []
  } catch {
    return []
  }
}

export function sanitizeReturnTo(target: unknown): string {
  if (typeof target !== 'string') return '/'
  const trimmed = target.trim()
  if (!trimmed || !trimmed.startsWith('/') || trimmed.startsWith('//') || trimmed.startsWith('/\\')) {
    return '/'
  }
  if (/^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(trimmed) || /[\0\r\n]/.test(trimmed)) {
    return '/'
  }
  try {
    const parsed = new URL(trimmed, 'http://localhost')
    if (parsed.origin !== 'http://localhost') return '/'
    if (/^\/(login|register|forgot-password|reset-password|resend-verification|verify-email)\/?$/i.test(parsed.pathname)) return '/'
    return `${parsed.pathname}${parsed.search}${parsed.hash}`
  } catch {
    return '/'
  }
}

export const AuthContext = createContext<AuthState | null>(null)

export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('AuthProvider is missing')
  return value
}
