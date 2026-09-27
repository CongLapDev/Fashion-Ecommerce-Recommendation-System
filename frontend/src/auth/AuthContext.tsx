import { useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, tokens } from '../api/client'
import { getErrorMessage } from '../utils/errors.js'
import { AuthContext, decodeRoles, type AuthState } from './auth-context'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [authenticated, setAuthenticated] = useState(Boolean(tokens.access()))
  const [ready, setReady] = useState(Boolean(tokens.access()) || !tokens.refresh())
  // Roles decode từ accessToken hiện tại; cập nhật cùng lúc với token
  const [roles, setRoles] = useState<string[]>(() => decodeRoles(tokens.access()))

  useEffect(() => {
    if (ready) return
    const refreshToken = tokens.refresh()
    api<import('../api/client').TokenPair>('/v1/auth/refresh', {
      method: 'POST',
      body: JSON.stringify({ refreshToken }),
    })
      .then(pair => {
        tokens.set(pair)
        setAuthenticated(true)
        setRoles(decodeRoles(pair.accessToken))
      })
      .catch((error) => {
        if (import.meta.env.DEV) console.warn(getErrorMessage(error))
        tokens.clear()
        setRoles([])
      })
      .finally(() => setReady(true))
  }, [ready])

  const value = useMemo<AuthState>(() => ({
    authenticated,
    ready,
    roles,
    accept(pair) {
      tokens.set(pair)
      setAuthenticated(true)
      setRoles(decodeRoles(pair.accessToken))
    },
    async logout() {
      const refreshToken = tokens.refresh()
      try {
        if (refreshToken)
          await api('/v1/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }) })
      } catch (error) {
        if (import.meta.env.DEV) console.warn(getErrorMessage(error))
      } finally {
        tokens.clear()
        setAuthenticated(false)
        setRoles([])
      }
    },
  }), [authenticated, ready, roles])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
