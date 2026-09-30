const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api'

export type ApiEnvelope<T> = { success: true; data: T; message: string }
export type TokenPair = { accessToken: string; refreshToken: string; tokenType: string; expiresIn: number }
type ApiErrorEnvelope = { success: false; errorCode?: string; error?: { code?: string } }

export class ApiError extends Error {
  constructor(public readonly status: number, public readonly code: string) {
    super('API request failed')
    this.name = 'ApiError'
  }
}

let accessToken = sessionStorage.getItem('accessToken')
export const tokens = {
  access: () => accessToken,
  set(pair: TokenPair) { accessToken = pair.accessToken; sessionStorage.setItem('accessToken', pair.accessToken); localStorage.setItem('refreshToken', pair.refreshToken) },
  clear() { accessToken = null; sessionStorage.removeItem('accessToken'); localStorage.removeItem('refreshToken') },
  refresh: () => localStorage.getItem('refreshToken'),
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  let response = await request(path, init)
  if (response.status === 401 && !path.startsWith('/v1/auth/')) {
    const refreshToken = tokens.refresh()
    if (refreshToken) {
      const refresh = await request('/v1/auth/refresh', { method: 'POST', body: JSON.stringify({ refreshToken }) })
      if (refresh.ok) {
        const refreshed = await refresh.json() as ApiEnvelope<TokenPair>
        tokens.set(refreshed.data)
        response = await request(path, init)
      } else tokens.clear()
    }
  }
  const body = await response.json().catch(() => null) as ApiEnvelope<T> | ApiErrorEnvelope | null
  if (!response.ok) {
    const errorCode = body && 'errorCode' in body ? body.errorCode : undefined
    const legacyErrorCode = body && 'error' in body ? body.error?.code : undefined
    throw new ApiError(response.status, errorCode ?? legacyErrorCode ?? 'REQUEST_FAILED')
  }
  if (response.status === 204) return undefined as T
  return (body as ApiEnvelope<T>).data
}

async function request(path: string, init: RequestInit) {
  const headers = new Headers(init.headers)
  if (!(init.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  if (tokens.access()) headers.set('Authorization', `Bearer ${tokens.access()}`)
  return fetch(`${API_URL}${path}`, { ...init, headers })
}

/**
 * Kiểm tra role từ mảng roles (lấy từ AuthState.roles).
 * Dùng trong component: const { roles } = useAuth(); hasRole('ROLE_ADMIN', roles)
 * Không decode JWT — roles đã được centralize trong AuthContext.
 */
export function hasRole(role: string, roles: string[]): boolean {
  return roles.includes(role)
}
