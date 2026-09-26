import { createContext, useContext } from 'react'
import type { TokenPair } from '../api/client'

export type AuthState = {
  authenticated: boolean
  ready: boolean
  /** Danh sách role của user hiện tại, ví dụ ["ROLE_CUSTOMER"] hay ["ROLE_ADMIN"] */
  roles: string[]
  accept: (pair: TokenPair) => void
  logout: () => Promise<void>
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

export const AuthContext = createContext<AuthState | null>(null)

export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('AuthProvider is missing')
  return value
}
