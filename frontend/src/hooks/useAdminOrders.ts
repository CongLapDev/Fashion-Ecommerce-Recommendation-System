import { useCallback, useEffect, useRef, useState } from 'react'
import { adminOrderApi } from '../api/order'
import { ApiError } from '../api/client'
import type { AdminOrderPage, OrderDetail, OrderStatus, OrderSummary, OrderWorkQueue, PaymentMethod, PaymentStatus } from '../types/order'
import { orderStates } from '../utils/adminOrders'
import { getErrorMessage } from '../utils/errors'
import { statusLabel } from '../utils/orderLabels'

export function useAdminOrders(query: string) {
  const [result, setResult] = useState<AdminOrderPage | null>(null)
  const [queue, setQueue] = useState<OrderWorkQueue | null>(null)
  const [newOrders, setNewOrders] = useState(false)
  const [pollError, setPollError] = useState(false)
  const [updatedAt, setUpdatedAt] = useState<Date | null>(null)
  const [loading, setLoading] = useState(true)
  const [busyId, setBusyId] = useState<string | null>(null)
  const [openingId, setOpeningId] = useState<string | null>(null)
  const [detail, setDetail] = useState<OrderDetail | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const generation = useRef(0), opening = useRef(0), actionBusy = useRef(false)
  const baseline = useRef<string | null | undefined>(undefined)
  const latest = useRef<string | null>(null)
  const alive = useRef(true)
  const invalidateList = useCallback(() => { generation.current++ }, [])
  const invalidateAll = useCallback(() => { alive.current = false; generation.current++; opening.current++ }, [])
  useEffect(() => { alive.current = true; return invalidateAll }, [invalidateAll])

  const load = useCallback(async () => {
    const id = ++generation.current
    setLoading(true)
    const p = new URLSearchParams(query)
    const bare = !p.has('status') && !p.has('queue') && !p.has('paymentMethod') && !p.has('paymentStatus') && !p.has('search')
    try {
      const value = await adminOrderApi.list({
        status: bare ? 'PENDING' : orderStates.includes(p.get('status') as OrderStatus) ? p.get('status') as OrderStatus : '',
        paymentMethod: bare ? 'COD' : (['COD', 'ZALOPAY'].includes(p.get('paymentMethod') ?? '') ? p.get('paymentMethod') as PaymentMethod : ''),
        paymentStatus: ['PENDING', 'PAID', 'FAILED', 'REFUNDED'].includes(p.get('paymentStatus') ?? '') ? p.get('paymentStatus') as PaymentStatus : '',
        search: (p.get('search') ?? '').slice(0, 100), page: Math.max(0, Number(p.get('page')) || 0), size: 20,
        oldestFirst: bare || p.get('oldestFirst') === 'true',
      })
      if (id === generation.current) { setResult(value); setError(''); return true }
    } catch (cause) {
      if (id === generation.current) setError(getErrorMessage(cause))
    } finally { if (id === generation.current) setLoading(false) }
    return false
  }, [query])
  useEffect(() => { void load(); return invalidateList }, [load, invalidateList])

  useEffect(() => {
    let active = true, fetching = false
    async function poll() {
      if (document.visibilityState === 'hidden' || fetching) return
      fetching = true
      try {
        const value = await adminOrderApi.workQueue()
        if (!active) return
        latest.current = value.latestOrderId
        if (baseline.current === undefined) baseline.current = value.latestOrderId
        else if (value.latestOrderId !== null && value.latestOrderId !== baseline.current) setNewOrders(true)
        setQueue(value); setPollError(false); setUpdatedAt(new Date())
      } catch { if (active) setPollError(true) }
      finally { fetching = false }
    }
    void poll()
    const interval = window.setInterval(() => void poll(), 30000)
    const visible = () => { if (document.visibilityState === 'visible') void poll() }
    document.addEventListener('visibilitychange', visible)
    return () => { active = false; window.clearInterval(interval); document.removeEventListener('visibilitychange', visible) }
  }, [])

  const open = useCallback(async (id: string) => {
    const requestId = ++opening.current
    setOpeningId(id); setError(''); setNotice('')
    try {
      const value = await adminOrderApi.get(id)
      if (requestId === opening.current && alive.current) setDetail(value)
    } catch (cause) { if (requestId === opening.current && alive.current) setError(getErrorMessage(cause)) }
    finally { if (requestId === opening.current && alive.current) setOpeningId(null) }
  }, [])
  const linkedId = new URLSearchParams(query).get('orderId')
  useEffect(() => { if (linkedId) void open(linkedId) }, [linkedId, open])

  async function refresh() {
    // Acknowledge only the marker seen before the refresh; later arrivals remain detectable.
    const marker = latest.current
    if (await load()) {
      baseline.current = marker
      setNewOrders(latest.current !== null && latest.current !== marker)
    }
  }
  async function update(order: OrderSummary, next: OrderStatus, note: string) {
    if (actionBusy.current) return false
    actionBusy.current = true; setBusyId(order.id); setError(''); setNotice('')
    opening.current++; setOpeningId(null)
    try {
      const value = await adminOrderApi.updateStatus(order.id, next, note, order.status)
      if (!alive.current) return false
      setDetail(previous => previous?.id === value.id ? value : previous)
      await load()
      if (alive.current) {
        setNotice(`Đã chuyển ${value.orderNumber} sang “${statusLabel(value.status)}”.`)
        void adminOrderApi.workQueue().then(value => {
          if (alive.current) setQueue(value)
        }).catch(() => { if (alive.current) setPollError(true) })
      }
      return true
    } catch (cause) {
      if (!alive.current) return false
      const stale = cause instanceof ApiError && (cause.status === 409 || cause.code === 'INVALID_STATUS_TRANSITION')
      let reloaded = false
      if (stale) {
        reloaded = await load()
        try { const value = await adminOrderApi.get(order.id); if (alive.current) setDetail(previous => previous?.id === value.id ? value : previous) } catch { /* list reload still provides recovery */ }
      }
      if (alive.current) setError(stale
        ? reloaded ? 'Đơn hàng đã thay đổi hoặc chưa đủ điều kiện. Dữ liệu đã được tải lại; hãy kiểm tra trước khi thao tác tiếp.'
          : 'Đơn hàng đã thay đổi. Chưa tải được dữ liệu mới; hãy bấm Làm mới trước khi thao tác tiếp.'
        : getErrorMessage(cause))
      return false
    } finally { actionBusy.current = false; if (alive.current) setBusyId(null) }
  }
  return { result, queue, loading, busyId, openingId, detail, error, notice, newOrders, pollError, updatedAt,
    open, close: () => { opening.current++; setDetail(null) }, refresh, update }
}
