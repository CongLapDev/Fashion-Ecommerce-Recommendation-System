import { useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, tokens } from '../api/client'
import { getErrorMessage } from '../utils/errors.js'
import { AuthContext, type AuthState } from './auth-context'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [authenticated, setAuthenticated] = useState(Boolean(tokens.access()))
  const [ready, setReady] = useState(Boolean(tokens.access()) || !tokens.refresh())
  useEffect(() => {
    if (ready) return
    const refreshToken = tokens.refresh()
    api<import('../api/client').TokenPair>('/v1/auth/refresh', { method: 'POST', body: JSON.stringify({ refreshToken }) })
      .then(pair => { tokens.set(pair); setAuthenticated(true) })
      .catch((error) => {
        if (import.meta.env.DEV) console.warn(getErrorMessage(error))
        tokens.clear()
      })
      .finally(() => setReady(true))
  }, [ready])
  const value = useMemo<AuthState>(() => ({
    authenticated, ready,
    accept(pair) { tokens.set(pair); setAuthenticated(true) },
    async logout() { const refreshToken = tokens.refresh(); try { if (refreshToken) await api('/v1/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }) }) } catch (error) { if (import.meta.env.DEV) console.warn(getErrorMessage(error)) } finally { tokens.clear(); setAuthenticated(false) } },
  }), [authenticated, ready])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
