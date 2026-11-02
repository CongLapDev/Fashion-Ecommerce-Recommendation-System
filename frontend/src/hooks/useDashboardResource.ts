import { useCallback, useEffect, useRef, useState } from 'react'
import { getErrorMessage } from '../utils/errors.js'

export function useDashboardResource<T>(load: () => Promise<T>, pollMs?: number) {
  const [state, setState] = useState<{ data: T | null; error: string; loading: boolean; loadedWith?: typeof load }>({ data: null, error: '', loading: true })
  const refreshRef = useRef<() => Promise<void>>(async () => {})
  useEffect(() => {
    let cancelled = false, inFlight = false, queued = false, timer: ReturnType<typeof setInterval> | undefined
    async function run() {
      if (cancelled) return
      if (inFlight) { queued = true; return }
      inFlight = true
      setState(current => ({ ...current, loading: true, error: '' }))
      try {
        const data = await load()
        if (!cancelled) setState({ data, loading: false, error: '', loadedWith: load })
      } catch (cause) {
        if (!cancelled) setState(current => ({ ...current, loading: false, error: getErrorMessage(cause) }))
      } finally { inFlight = false; if (queued && !cancelled) { queued = false; void run() } }
    }
    refreshRef.current = run
    function stop() { if (timer) clearInterval(timer); timer = undefined }
    function visible() {
      stop()
      if (document.hidden) { queued = false; return }
      void run(); if (pollMs) timer = setInterval(() => void run(), pollMs)
    }
    if (pollMs) { visible(); document.addEventListener('visibilitychange', visible) } else void run()
    return () => { cancelled = true; stop(); document.removeEventListener('visibilitychange', visible) }
  }, [load, pollMs])
  const refresh = useCallback(() => refreshRef.current(), [])
  return { ...state, stale: state.data !== null && (Boolean(state.error) || state.loadedWith !== load), refresh }
}
