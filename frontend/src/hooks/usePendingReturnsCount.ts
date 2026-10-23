import { useEffect, useState } from 'react'
import { getAdminPendingReturnsCount } from '../api/return'
import { useAuth } from '../auth/auth-context'
import { RETURN_UPDATED } from '../utils/returnEvents'

type CountState = { identity: string | null; count: number | null; error: boolean }

export function usePendingReturnsCount() {
  const { ready, authenticated, userId, roles } = useAuth()
  const enabled = ready && authenticated && roles.includes('ROLE_ADMIN')
  const [state, setState] = useState<CountState>({ identity: null, count: null, error: false })
  const [retry, setRetry] = useState(0)

  useEffect(() => {
    if (!enabled || !userId) return
    let disposed = false
    let inFlight = false
    let refreshAgain = false
    let timer: ReturnType<typeof setInterval> | undefined
    async function refresh() {
      if (disposed || document.hidden) return
      if (inFlight) { refreshAgain = true; return }
      inFlight = true
      try {
        const result = await getAdminPendingReturnsCount()
        if (!disposed) setState({ identity: userId, count: result.count, error: false })
      } catch {
        if (!disposed) setState(previous => ({ identity: userId, count: previous.identity === userId ? previous.count : null, error: true }))
      } finally {
        inFlight = false
        if (refreshAgain && !disposed) { refreshAgain = false; void refresh() }
      }
    }
    function visibilityChanged() {
      clearInterval(timer)
      if (!document.hidden) {
        void refresh()
        timer = setInterval(() => { void refresh() }, 30_000)
      }
    }
    function updated() { void refresh() }
    visibilityChanged()
    document.addEventListener('visibilitychange', visibilityChanged)
    window.addEventListener(RETURN_UPDATED, updated)
    return () => {
      disposed = true
      clearInterval(timer)
      document.removeEventListener('visibilitychange', visibilityChanged)
      window.removeEventListener(RETURN_UPDATED, updated)
    }
  }, [enabled, userId, retry])

  return {
    count: enabled && state.identity === userId ? state.count : null,
    error: enabled && state.identity === userId && state.error,
    refresh: () => setRetry(value => value + 1),
  }
}
