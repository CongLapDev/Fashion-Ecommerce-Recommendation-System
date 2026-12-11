import { getSessionId } from './session'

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

export type AuthEvent =
  | { type: 'LOGOUT_STARTED' }
  | { type: 'TOKENS_CHANGED'; pair: TokenPair }
  | { type: 'SESSION_EXPIRED' }
  | { type: 'LOGOUT' }

type AuthListener = (event: AuthEvent) => void
const authListeners = new Set<AuthListener>()

export function subscribeAuthEvents(listener: AuthListener): () => void {
  authListeners.add(listener)
  return () => {
    authListeners.delete(listener)
  }
}

function emitAuthEvent(event: AuthEvent) {
  for (const listener of authListeners) {
    try {
      listener(event)
    } catch (err) {
      if (import.meta.env.DEV) console.error('Error in auth listener:', err)
    }
  }
}

export function notifyLogoutStarted() { emitAuthEvent({ type: 'LOGOUT_STARTED' }) }

let accessToken = typeof sessionStorage !== 'undefined' ? sessionStorage.getItem('accessToken') : null

export const tokens = {
  access: () => accessToken,
  set(pair: TokenPair, silent = false) {
    accessToken = pair.accessToken
    try {
      sessionStorage.setItem('accessToken', pair.accessToken)
      localStorage.setItem('refreshToken', pair.refreshToken)
    } catch {
      // ignore storage access issues in restricted envs
    }
    if (!silent) emitAuthEvent({ type: 'TOKENS_CHANGED', pair })
  },
  clear(reason: 'EXPIRED' | 'LOGOUT' = 'EXPIRED') {
    const hadToken = Boolean(
      accessToken ||
      (typeof localStorage !== 'undefined' && localStorage.getItem('refreshToken')) ||
      (typeof sessionStorage !== 'undefined' && sessionStorage.getItem('accessToken'))
    )
    accessToken = null
    try {
      sessionStorage.removeItem('accessToken')
      localStorage.removeItem('refreshToken')
    } catch {
      // ignore
    }
    if (hadToken) {
      emitAuthEvent({ type: reason === 'LOGOUT' ? 'LOGOUT' : 'SESSION_EXPIRED' })
    }
  },
  refresh: () => {
    try {
      return localStorage.getItem('refreshToken')
    } catch {
      return null
    }
  },
}

let activeRefreshPromise: Promise<TokenPair | null> | null = null

export async function executeSingleFlightRefresh(): Promise<TokenPair | null> {
  if (activeRefreshPromise) {
    return activeRefreshPromise
  }

  const refreshToken = tokens.refresh()
  if (!refreshToken) {
    tokens.clear('EXPIRED')
    return null
  }

  activeRefreshPromise = (async () => {
    let response: Response
    try {
      response = await request('/v1/auth/refresh', {
        method: 'POST',
        body: JSON.stringify({ refreshToken }),
      })
    } catch {
      throw new ApiError(0, 'NETWORK_UNAVAILABLE')
    }

    if (tokens.refresh() !== refreshToken) return null
    if (response.ok) {
      const refreshed = (await response.json()) as ApiEnvelope<TokenPair>
      if (tokens.refresh() !== refreshToken) return null
      tokens.set(refreshed.data)
      return refreshed.data
    }

    if ([400, 401, 403].includes(response.status)) {
      tokens.clear('EXPIRED')
      return null
    }

    throw new ApiError(response.status, 'AUTH_REFRESH_UNAVAILABLE')
  })().finally(() => {
    activeRefreshPromise = null
  })

  return activeRefreshPromise
}

export async function api<T>(path: string, init: RequestInit = {}, isRetry = false): Promise<T> {
  const response = await request(path, init)

  if (response.status === 401 && !path.startsWith('/v1/auth/') && !isRetry) {
    const refreshed = await executeSingleFlightRefresh()
    if (refreshed) {
      // Retry once after successful refresh
      return api<T>(path, init, true)
    }
  }

  const body = (await response.json().catch(() => null)) as ApiEnvelope<T> | ApiErrorEnvelope | null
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
  const token = tokens.access()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  const endpoint = path.split('?', 1)[0]
  if (endpoint === '/v1/events' || endpoint === '/v1/recommendations' || endpoint === '/v1/recommendations/cart' || endpoint === '/v1/auth/login' || endpoint === '/v1/auth/google') {
    headers.set('X-Session-Id', getSessionId())
  }
  return fetch(`${API_URL}${path}`, { ...init, headers })
}

export async function apiBlob(path: string, isRetry = false): Promise<Blob> {
  const response = await request(path, {})
  if (response.status === 401 && !isRetry) {
    const refreshed = await executeSingleFlightRefresh()
    if (refreshed) return apiBlob(path, true)
  }
  if (!response.ok) {
    const body = await response.json().catch(() => null) as ApiErrorEnvelope | null
    throw new ApiError(response.status, body?.errorCode ?? body?.error?.code ?? 'REQUEST_FAILED')
  }
  return response.blob()
}

/** Streaming responses use the same JWT header and single-flight refresh as JSON requests. */
export async function apiStream(path: string, signal: AbortSignal): Promise<Response> {
  let usedToken = tokens.access()
  const init = { signal, headers: { Accept: 'text/event-stream' } }
  let response = await request(path, init)
  if (response.status === 401 && !signal.aborted) {
    await response.body?.cancel()
    if (tokens.access() === usedToken) await executeSingleFlightRefresh()
    if (signal.aborted) throw new DOMException('Stream cancelled', 'AbortError')
    usedToken = tokens.access()
    if (usedToken) response = await request(path, init)
  }
  if (!response.ok) {
    await response.body?.cancel()
    if (response.status === 401 && usedToken === tokens.access()) tokens.clear('EXPIRED')
    throw new ApiError(response.status, response.status === 403 ? 'FORBIDDEN' : 'STREAM_UNAVAILABLE')
  }
  if (!response.headers.get('content-type')?.includes('text/event-stream') || !response.body) {
    await response.body?.cancel()
    throw new ApiError(502, 'STREAM_INVALID_RESPONSE')
  }
  return response
}

/** A POST stream may retry only a rejected 401, never an accepted chat turn. */
export async function apiPostStream(path: string, body: unknown, signal: AbortSignal, headers: Record<string, string> = {}): Promise<Response> {
  const init: RequestInit = { method: 'POST', body: JSON.stringify(body), signal, headers: { ...headers, Accept: 'text/event-stream' } }
  const usedToken = tokens.access()
  let response = await request(path, init)
  if (response.status === 401 && usedToken && !signal.aborted) {
    await response.body?.cancel()
    if (tokens.access() === usedToken) await executeSingleFlightRefresh()
    if (signal.aborted) throw new DOMException('Stream cancelled', 'AbortError')
    if (tokens.access()) response = await request(path, init)
  }
  if (!response.ok) {
    const error = await response.json().catch(() => null) as ApiErrorEnvelope | null
    throw new ApiError(response.status, error?.errorCode ?? error?.error?.code ?? 'CHAT_UNAVAILABLE')
  }
  if (!response.headers.get('content-type')?.includes('text/event-stream') || !response.body) {
    await response.body?.cancel()
    throw new ApiError(502, 'CHAT_INVALID_RESPONSE')
  }
  return response
}

/**
 * Kiểm tra role từ mảng roles (lấy từ AuthState.roles).
 * Dùng trong component: const { roles } = useAuth(); hasRole('ROLE_ADMIN', roles)
 * Không decode JWT — roles đã được centralize trong AuthContext.
 */
export function hasRole(role: string, roles: string[]): boolean {
  return roles.includes(role)
}
