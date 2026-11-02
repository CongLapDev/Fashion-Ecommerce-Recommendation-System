import { useCallback, useEffect, useRef, useState } from 'react'
import { adminNotificationApi } from '../api/adminNotification'
import { subscribeAuthEvents } from '../api/client'
import { useAuth } from '../auth/auth-context'
import type { AdminNotification, AdminUnreadByType } from '../types/adminNotification'
import { emptyUnreadByType } from '../utils/adminNotifications'
import { getErrorMessage } from '../utils/errors.js'
import { useAdminNotificationStream } from './useAdminNotificationStream'

type NotificationState = { identity: string; items: AdminNotification[]; count: number | null; byType: AdminUnreadByType; last: boolean; loading: boolean; error: string }

export function useAdminNotifications() {
  const auth = useAuth()
  const identity = auth.ready && auth.authenticated && auth.roles.includes('ROLE_ADMIN') ? auth.userId : null
  const [state, setState] = useState<NotificationState>()
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [pages, setPages] = useState(1)
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState('')
  const mutating = useRef(false)
  const revision = useRef(0)
  const seen = useRef(new Set<string>())
  const duringMutation = useRef(new Map<string, AdminNotification>())
  const previousFilter = useRef(unreadOnly)
  const owner = useRef(identity); owner.current = identity
  const mutation = useRef<AbortController>()
  const refreshRef = useRef<() => Promise<void>>(async () => {})
  const cancelRefresh = useRef<() => void>(() => {})
  const refresh = useCallback(() => { setActionError(''); return refreshRef.current() }, [])

  useEffect(() => {
    if (!identity) return
    setBusy(false); setActionError(''); mutating.current = false
    revision.current++; seen.current.clear(); duringMutation.current.clear()
    const controller = new AbortController()
    mutation.current = controller
    const unsubscribe = subscribeAuthEvents(event => {
      if (event.type === 'LOGOUT_STARTED' || event.type === 'LOGOUT' || event.type === 'SESSION_EXPIRED') {
        owner.current = null; controller.abort(); cancelRefresh.current(); setState(undefined); seen.current.clear()
      }
    })
    return () => { controller.abort(); unsubscribe() }
  }, [identity])

  useEffect(() => {
    if (!identity) return
    let disposed = false, running = false, again = false
    const controller = new AbortController()
    const cancel = () => { disposed = true; controller.abort() }
    cancelRefresh.current = cancel
    const keepItems = previousFilter.current === unreadOnly
    previousFilter.current = unreadOnly
    setState(previous => ({ identity, items: previous?.identity === identity && keepItems ? previous.items : [], count: previous?.identity === identity ? previous.count : null,
      byType: previous?.identity === identity ? previous.byType : emptyUnreadByType(), last: true, loading: true, error: '' }))
    async function synchronize() {
      if (disposed || owner.current !== identity || mutating.current) return
      if (running) { again = true; return }
      running = true
      const version = revision.current
      setState(previous => previous?.identity === identity ? { ...previous, loading: true, error: '' } : previous)
      try {
        const [results, count] = await Promise.all([
          Promise.all(Array.from({ length: pages }, (_, page) => adminNotificationApi.list(page, unreadOnly, controller.signal))),
          adminNotificationApi.count(controller.signal),
        ])
        if (!disposed && owner.current === identity) {
          if (version !== revision.current) { again = true; return }
          const items = [...new Map(results.flatMap(result => result.content).map(item => [item.id, item])).values()]
          items.forEach(item => seen.current.add(item.id))
          setState({ identity: identity!, items, count: count.count, byType: { ...emptyUnreadByType(), ...count.byType }, last: results[results.length - 1].last, loading: false, error: '' })
        }
      } catch (cause) {
        if (!disposed && owner.current === identity) setState(previous => previous ? { ...previous, loading: false, error: getErrorMessage(cause) } : previous)
      } finally {
        running = false
        if (again && !disposed) { again = false; void synchronize() }
      }
    }
    refreshRef.current = synchronize
    void synchronize()
    return cancel
  }, [identity, unreadOnly, pages])

  const receive = useCallback((data: string) => {
    if (!identity || owner.current !== identity) return
    let item: AdminNotification
    try { item = JSON.parse(data) } catch { return }
    if (!item || typeof item.id !== 'string' || typeof item.title !== 'string' || item.isRead !== false
      || !Object.prototype.hasOwnProperty.call(emptyUnreadByType(), item.type) || seen.current.has(item.id)) return
    seen.current.add(item.id); revision.current++
    if (mutating.current) duringMutation.current.set(item.id, item)
    setState(previous => previous?.identity === identity ? { ...previous,
      items: [item, ...previous.items.filter(existing => existing.id !== item.id)],
      count: previous.count === null ? null : previous.count + 1,
      byType: { ...previous.byType, [item.type]: previous.byType[item.type] + 1 },
    } : previous)
  }, [identity])
  const connection = useAdminNotificationStream(identity, refresh, receive)
  const mutate = useCallback(async (id?: string) => {
    const controller = mutation.current
    if (!identity || owner.current !== identity || !controller || controller.signal.aborted || mutating.current) return false
    mutating.current = true
    revision.current++; duringMutation.current.clear()
    setBusy(true); setActionError('')
    try {
      if (id) await adminNotificationApi.read(id, controller.signal)
      else await adminNotificationApi.readAll(controller.signal)
      if (owner.current !== identity || controller.signal.aborted) return false
      revision.current++
      const arrived = new Map(duringMutation.current)
      setState(previous => {
        if (!previous || previous.identity !== identity) return previous
        const byType = id ? { ...previous.byType } : emptyUnreadByType()
        const target = id ? previous.items.find(item => item.id === id && !item.isRead) : undefined
        if (target) byType[target.type] = Math.max(0, byType[target.type] - 1)
        if (!id) arrived.forEach(item => { byType[item.type]++ })
        const unread = id ? (previous.count === null ? null : Math.max(0, previous.count - (target ? 1 : 0))) : arrived.size
        const items = previous.items.map(item => (id ? item.id === id : !arrived.has(item.id)) ? { ...item, isRead: true } : item)
        return { ...previous, byType, count: unread, items: unreadOnly ? items.filter(item => !item.isRead) : items }
      })
      return true
    } catch (cause) {
      if (!controller.signal.aborted) setActionError(getErrorMessage(cause))
      return false
    } finally { if (!controller.signal.aborted) { mutating.current = false; setBusy(false); void refreshRef.current() } }
  }, [identity, unreadOnly])

  const current = identity && state?.identity === identity ? state : undefined
  return {
    items: current?.items ?? [], unreadCount: current?.count ?? null, unreadByType: current?.byType ?? emptyUnreadByType(), loading: current?.loading ?? true,
    error: current?.error ?? '', actionError, busy, connection, unreadOnly,
    refresh, markRead: (id: string) => mutate(id), markAllRead: () => mutate(),
    filter: (unread: boolean) => { setUnreadOnly(unread); setPages(1) },
    loadMore: () => setPages(value => value + 1), hasMore: current ? !current.last : false,
  }
}

export type AdminNotifications = ReturnType<typeof useAdminNotifications>
