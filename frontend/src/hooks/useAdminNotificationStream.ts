import { useEffect, useRef, useState } from 'react'
import { adminNotificationApi } from '../api/adminNotification'
import { ApiError, subscribeAuthEvents } from '../api/client'
import { decodeUserId } from '../auth/auth-context'
import { readSse } from '../utils/sse'

export type NotificationStreamStatus = 'connecting' | 'connected' | 'reconnecting' | 'offline' | 'forbidden'

export function useAdminNotificationStream(identity: string | null, synchronize: () => void, onNotification?: (data: string) => void) {
  const sync = useRef(synchronize); sync.current = synchronize
  const receive = useRef(onNotification); receive.current = onNotification
  const [state, setState] = useState<{ identity: string; status: NotificationStreamStatus }>()
  useEffect(() => {
    if (!identity) return
    let stopped = false, generation = 0, failures = 0
    let controller: AbortController | undefined
    let timer: ReturnType<typeof setTimeout> | undefined
    let watchdog: ReturnType<typeof setTimeout> | undefined
    const status = (value: NotificationStreamStatus) => { if (!stopped) setState({ identity, status: value }) }
    function stop() { stopped = true; generation++; clearTimeout(timer); clearTimeout(watchdog); controller?.abort() }
    function restart() {
      generation++; clearTimeout(timer); clearTimeout(watchdog); controller?.abort()
      if (!stopped) timer = setTimeout(() => void connect(), 0)
    }
    async function connect() {
      if (stopped) return
      if (!navigator.onLine) { status('offline'); return }
      const current = ++generation
      controller = new AbortController()
      const active = controller
      const openedAt = Date.now()
      status(failures ? 'reconnecting' : 'connecting')
      const activity = () => { clearTimeout(watchdog); watchdog = setTimeout(() => active.abort(), 45_000) }
      try {
        const response = await adminNotificationApi.stream(active.signal)
        if (stopped || current !== generation) { await response.body?.cancel(); return }
        status('connected'); activity(); sync.current()
        await readSse(response, active.signal, event => {
          if (current !== generation || stopped) return
          if (event.event === 'notification' || event.event === 'notifications-changed') {
            failures = 0
            if (event.event === 'notification') receive.current?.(event.data)
            sync.current()
          }
        }, () => { if (Date.now() - openedAt >= 20_000) failures = 0; activity() })
      } catch (error) {
        if (current !== generation || stopped) return
        if (error instanceof ApiError && error.status === 403) { status('forbidden'); return }
      } finally { if (current === generation) clearTimeout(watchdog) }
      if (stopped || current !== generation) return
      status(navigator.onLine ? 'reconnecting' : 'offline')
      timer = setTimeout(() => void connect(), Math.min(30_000, 2000 * 2 ** Math.min(failures++, 4)))
    }
    const unsubscribe = subscribeAuthEvents(event => {
      if (event.type === 'LOGOUT_STARTED' || event.type === 'LOGOUT' || event.type === 'SESSION_EXPIRED') stop()
      else if (event.type === 'TOKENS_CHANGED') {
        if (decodeUserId(event.pair.accessToken) !== identity) stop()
        else restart()
      }
    })
    const offline = () => { generation++; clearTimeout(timer); clearTimeout(watchdog); controller?.abort(); status('offline') }
    window.addEventListener('offline', offline)
    window.addEventListener('online', restart)
    void connect()
    return () => { stop(); unsubscribe(); window.removeEventListener('offline', offline); window.removeEventListener('online', restart) }
  }, [identity])
  return identity && state?.identity === identity ? state.status : 'connecting'
}
