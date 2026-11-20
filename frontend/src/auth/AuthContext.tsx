import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, executeSingleFlightRefresh, notifyLogoutStarted, subscribeAuthEvents, tokens, type TokenPair } from '../api/client'
import { getErrorMessage } from '../utils/errors.js'
import { AuthContext, decodeRoles, decodeUserId, type AuthState, type RequireAuthOptions } from './auth-context'
import { SessionExpiredModal } from '../components/SessionExpiredModal'
import { AuthRequiredDialog } from '../components/AuthRequiredDialog'
import { rotateSessionId } from '../api/session'
import { transferGuestHistory } from '../utils/recentlyViewed'

const INTENT_MESSAGES: Record<string, string> = {
  wishlist: 'Đăng nhập để lưu sản phẩm yêu thích.',
  checkout: 'Đăng nhập để tiếp tục thanh toán.',
  review: 'Đăng nhập để viết đánh giá.',
  account: 'Đăng nhập để quản lý tài khoản.',
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [authenticated, setAuthenticated] = useState(() => Boolean(tokens.access()))
  const [ready, setReady] = useState(() => Boolean(tokens.access()) || !tokens.refresh())
  const [roles, setRoles] = useState<string[]>(() => decodeRoles(tokens.access()))
  const [userId, setUserId] = useState(() => decodeUserId(tokens.access()))

  // Modals state
  const [sessionExpiredOpen, setSessionExpiredOpen] = useState(false)
  const [authRequiredDialog, setAuthRequiredDialog] = useState<{
    open: boolean
    title?: string
    message?: string
    returnTo?: string
    triggerElement?: HTMLElement | null
  }>({ open: false })

  // Listen to API client events (tokens.set / tokens.clear)
  useEffect(() => {
    const unsubscribe = subscribeAuthEvents(event => {
      if (event.type === 'TOKENS_CHANGED') {
        setUserId(decodeUserId(event.pair.accessToken))
        setAuthenticated(true)
        setRoles(decodeRoles(event.pair.accessToken))
        setReady(true)
        setSessionExpiredOpen(false)
      } else if (event.type === 'SESSION_EXPIRED') {
        setUserId(null)
        setAuthenticated(false)
        setRoles([])
        setReady(true)
        setSessionExpiredOpen(true)
      } else if (event.type === 'LOGOUT') {
        setUserId(null)
        setAuthenticated(false)
        setRoles([])
        setReady(true)
        setSessionExpiredOpen(false)
      }
    })
    return unsubscribe
  }, [])

  // Initial token restore on mount if refreshToken exists but no accessToken in session
  useEffect(() => {
    if (ready) return
    if (!tokens.refresh()) {
      setReady(true)
      return
    }

    executeSingleFlightRefresh()
      .catch(error => {
        if (import.meta.env.DEV) console.warn(getErrorMessage(error))
      })
      .finally(() => setReady(true))
  }, [ready])

  const requireAuth = useCallback(
    (options?: RequireAuthOptions) => {
      if (authenticated) return true

      const intent = options?.intent
      const message =
        options?.message ??
        (intent ? INTENT_MESSAGES[intent] : undefined) ??
        'Vui lòng đăng nhập để tiếp tục.'

      setAuthRequiredDialog({
        open: true,
        title: options?.title ?? 'Bạn cần đăng nhập',
        message,
        returnTo: options?.returnTo,
        triggerElement: options?.triggerElement ?? (document.activeElement as HTMLElement | null),
      })
      return false
    },
    [authenticated]
  )

  const value = useMemo<AuthState>(
    () => ({
      userId,
      authenticated,
      ready,
      roles,
      accept(pair: TokenPair) {
        transferGuestHistory(decodeUserId(pair.accessToken))
        tokens.set(pair)
      },
      async logout() {
        const refreshToken = tokens.refresh()
        notifyLogoutStarted()
        rotateSessionId()
        tokens.clear('LOGOUT')
        try {
          if (refreshToken) {
            await api('/v1/auth/logout', {
              method: 'POST',
              body: JSON.stringify({ refreshToken }),
            })
          }
        } catch (error) {
          if (import.meta.env.DEV) console.warn(getErrorMessage(error))
        }
      },
      requireAuth,
    }),
    [authenticated, ready, roles, userId, requireAuth]
  )

  return (
    <AuthContext.Provider value={value}>
      {children}
      <SessionExpiredModal
        open={sessionExpiredOpen}
        onClose={() => setSessionExpiredOpen(false)}
      />
      <AuthRequiredDialog
        open={authRequiredDialog.open}
        title={authRequiredDialog.title}
        message={authRequiredDialog.message}
        returnTo={authRequiredDialog.returnTo}
        triggerElement={authRequiredDialog.triggerElement}
        onClose={() => setAuthRequiredDialog(prev => ({ ...prev, open: false }))}
      />
    </AuthContext.Provider>
  )
}
