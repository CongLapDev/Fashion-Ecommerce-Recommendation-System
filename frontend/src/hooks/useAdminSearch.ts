import { useEffect, useRef, useState } from 'react'
import { adminCatalogApi } from '../api/catalog'
import { adminOrderApi } from '../api/order'
import { getAdminUsers } from '../api/adminUser'
import { useAuth } from '../auth/auth-context'
import type { AdminSearchGroups, AdminSearchItem, AdminSearchKind } from '../types/adminSearch'
import { searchOrder, searchProduct, searchUser } from '../utils/adminSearch'
import { getErrorMessage } from '../utils/errors.js'

const kinds: AdminSearchKind[] = ['products', 'orders', 'users']
const empty = (loading = false): AdminSearchGroups => ({ products: { items: [], loading, error: '' }, orders: { items: [], loading, error: '' }, users: { items: [], loading, error: '' } })

function bounded<T>(load: (signal: AbortSignal) => Promise<T>, parent: AbortSignal): Promise<T> {
  const controller = new AbortController()
  let timer: ReturnType<typeof setTimeout>
  let abort: () => void
  const deadline = new Promise<never>((_, reject) => {
    abort = () => { controller.abort(); reject(new DOMException('Search cancelled', 'AbortError')) }
    parent.addEventListener('abort', abort, { once: true })
    timer = setTimeout(() => { reject(new Error('SEARCH_TIMEOUT')); controller.abort() }, 8000)
    if (parent.aborted) abort()
  })
  return Promise.race([Promise.resolve().then(() => {
    if (controller.signal.aborted) throw new DOMException('Search cancelled', 'AbortError')
    return load(controller.signal)
  }), deadline]).finally(() => { clearTimeout(timer); parent.removeEventListener('abort', abort) })
}

export function useAdminSearch(query: string, open: boolean) {
  const auth = useAuth()
  const identity = auth.ready && auth.authenticated && auth.roles.includes('ROLE_ADMIN') ? auth.userId : null
  const term = query.trim()
  const [attempt, setAttempt] = useState<{ term: string; kind: AdminSearchKind; version: number }>()
  const [state, setState] = useState<{ identity: string; term: string; groups: AdminSearchGroups }>()
  const snapshot = useRef(state); snapshot.current = state
  const scope = useRef('')
  useEffect(() => {
    const currentScope = identity && open && term ? `${identity}:${term}` : ''
    const sameScope = scope.current === currentScope
    scope.current = currentScope
    if (!currentScope || !identity) return
    const controller = new AbortController()
    let disposed = false
    const only = sameScope && attempt?.term === term && snapshot.current?.identity === identity && snapshot.current.term === term ? attempt.kind : undefined
    const requested = only ? [only] : kinds
    setState(previous => only && previous ? { ...previous, groups: { ...previous.groups, [only]: { items: [], loading: true, error: '' } } }
      : { identity, term, groups: empty(true) })
    const update = (kind: AdminSearchKind, items: AdminSearchItem[], error = '') => {
      if (!disposed) setState(previous => previous && previous.identity === identity && previous.term === term
        ? { ...previous, groups: { ...previous.groups, [kind]: { items, loading: false, error } } } : previous)
    }
    const timer = setTimeout(() => {
      const loaders: Record<AdminSearchKind, () => Promise<AdminSearchItem[]>> = {
        products: () => bounded(signal => adminCatalogApi.products(0, 5, term, signal), controller.signal).then(page => page.content.slice(0, 5).map(product => searchProduct(product, term))),
        orders: () => bounded(signal => adminOrderApi.list({ search: term, page: 0, size: 5 }, signal), controller.signal).then(page => page.content.slice(0, 5).map(searchOrder)),
        users: () => bounded(signal => getAdminUsers({ search: term, page: 0, size: 5 }, signal), controller.signal).then(page => page.content.slice(0, 5).map(searchUser)),
      }
      const jobs = requested.map(kind => loaders[kind]().then(items => { update(kind, items); return items }))
      void Promise.allSettled(jobs).then(results => results.forEach((result, index) => {
        if (result.status === 'rejected') update(requested[index], [], result.reason instanceof Error && result.reason.message === 'SEARCH_TIMEOUT'
          ? 'Tìm kiếm quá thời gian chờ. Vui lòng thử lại.' : getErrorMessage(result.reason))
      }))
    }, 300)
    return () => { disposed = true; clearTimeout(timer); controller.abort() }
  }, [identity, term, open, attempt])
  const groups = identity && open && term && state?.identity === identity && state.term === term ? state.groups : empty(!!term && open)
  return { groups, items: kinds.flatMap(kind => groups[kind].items), loading: kinds.some(kind => groups[kind].loading),
    retry: (kind: AdminSearchKind) => setAttempt(previous => ({ term, kind, version: (previous?.version ?? 0) + 1 })) }
}
