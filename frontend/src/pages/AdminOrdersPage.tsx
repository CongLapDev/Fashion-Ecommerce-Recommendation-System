import { useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import type { OrderStatus, OrderSummary } from '../types/order'
import { useAdminOrders } from '../hooks/useAdminOrders'
import { AdminOrderDrawer } from '../components/AdminOrderDrawer'
import { AdminOrderDecision } from '../components/AdminOrderDecision'
import { actionLabels, nextOrderAction, orderMoney, orderStates, waitingTime, workTabs } from '../utils/adminOrders'
import { paymentStatusLabel, statusLabel } from '../utils/orderLabels'

export function AdminOrdersPage() {
  const [params, setParams] = useSearchParams()
  const data = useAdminOrders(params.toString())
  const [search, setSearch] = useState(() => params.get('search') ?? ''), [note, setNote] = useState('')
  const [decision, setDecision] = useState<{ order: OrderSummary; next: OrderStatus } | null>(null)
  const bare = !['queue', 'status', 'paymentMethod', 'paymentStatus', 'search'].some(key => params.has(key))
  const status = bare ? 'PENDING' : params.get('status') ?? '', method = bare ? 'COD' : params.get('paymentMethod') ?? ''
  const tab = workTabs.find(item => item.status === status && item.method === method)?.key
  const oldest = bare || params.get('oldestFirst') === 'true', disabled = !!data.busyId || data.loading
  function filters(values: Record<string, string>) {
    setParams(previous => {
      const p = new URLSearchParams(previous)
      if (bare) { p.set('status', 'PENDING'); p.set('paymentMethod', 'COD'); p.set('oldestFirst', 'true') }
      p.set('queue', 'custom'); p.delete('page')
      for (const [key, value] of Object.entries(values)) { if (value) p.set(key, value); else p.delete(key) }
      return p
    })
  }
  function submitSearch(event: FormEvent) { event.preventDefault(); filters({ search: search.trim() }) }
  async function action(order: OrderSummary, next: OrderStatus) {
    if (disabled) return
    if (next === 'CANCELLED' || next === 'DELIVERED') setDecision({ order, next })
    else if (await data.update(order, next, data.detail?.id === order.id ? note : '')) setNote('')
  }
  function closeDrawer() {
    data.close(); setNote('')
    if (params.has('orderId')) setParams(previous => { const p = new URLSearchParams(previous); p.delete('orderId'); return p }, { replace: true })
  }
  return <section className="mx-auto max-w-7xl px-4 py-7 sm:px-6">
    <header className="mb-6 flex flex-wrap items-start justify-between gap-4">
      <div><p className="text-xs font-semibold uppercase tracking-widest text-accent">Quản trị thương mại</p><h1 className="mt-2 text-3xl font-bold">Xử lý đơn hàng</h1><p className="mt-2 text-sm text-muted">Xác nhận, chuẩn bị và bàn giao đơn ngay tại danh sách.</p></div>
      <div className="text-right"><button type="button" disabled={disabled} onClick={() => void data.refresh()} className="rounded-md border border-line bg-white px-4 py-2 text-sm font-semibold disabled:opacity-50">{data.loading ? 'Đang tải…' : 'Làm mới'}</button><p className="mt-2 text-xs text-muted">{data.pollError ? 'Chưa kết nối được. Đang giữ dữ liệu gần nhất.' : data.updatedAt ? `Kiểm tra đơn mới lúc ${data.updatedAt.toLocaleTimeString('vi-VN')}` : 'Đang kết nối…'}</p></div>
    </header>
    <div className="mb-5 grid grid-cols-2 gap-2 lg:grid-cols-5" aria-label="Hàng đợi công việc">{workTabs.map(item => <button key={item.key} data-queue={item.key} type="button" aria-pressed={tab === item.key} disabled={!!data.busyId}
      onClick={() => filters({ status: item.status, paymentMethod: item.method, paymentStatus: '', oldestFirst: item.key === 'all' ? '' : 'true' })}
      className={`flex items-center justify-between gap-2 rounded-md border px-4 py-4 text-left text-sm font-semibold transition-colors disabled:opacity-50 ${tab === item.key ? 'border-primary bg-primary text-white' : 'border-line bg-white hover:bg-primary-soft'}`}>
      <span>{item.label}</span><span className={`rounded-full px-2 py-0.5 text-xs tabular-nums ${tab === item.key ? 'bg-white/20' : 'bg-panel text-muted'}`}>{data.queue ? data.queue[item.count] : '—'}</span></button>)}</div>
    {data.newOrders && <div role="status" className="mb-5 flex flex-wrap items-center justify-between gap-3 rounded-md border border-primary/30 bg-primary-soft px-4 py-3 text-sm"><span className="font-semibold text-primary">Có đơn hàng mới. Danh sách hiện tại được giữ nguyên để bạn tiếp tục xử lý.</span><button type="button" disabled={disabled} onClick={() => void data.refresh()} className="font-bold text-primary underline disabled:opacity-50">Cập nhật danh sách</button></div>}
    <form onSubmit={submitSearch} className="mb-4 flex flex-wrap items-end gap-3">
      <label className="field min-w-52 flex-1"><span>Tìm mã đơn</span><input value={search} onChange={e => setSearch(e.target.value)} maxLength={100} placeholder="Ví dụ: HCL…" /></label>
      <label className="field"><span>Trạng thái đơn</span><select value={status} disabled={!!data.busyId} onChange={e => filters({ status: e.target.value })}><option value="">Mọi trạng thái</option>{orderStates.map(value => <option key={value} value={value}>{statusLabel(value)}</option>)}</select></label>
      <label className="field"><span>Thanh toán</span><select value={params.get('paymentStatus') ?? ''} disabled={!!data.busyId} onChange={e => filters({ paymentStatus: e.target.value })}><option value="">Mọi trạng thái</option>{(['PENDING', 'PAID', 'FAILED', 'REFUNDED'] as const).map(value => <option key={value} value={value}>{paymentStatusLabel(value)}</option>)}</select></label>
      <label className="field"><span>Phương thức</span><select value={method} disabled={!!data.busyId} onChange={e => filters({ paymentMethod: e.target.value })}><option value="">Tất cả</option><option value="COD">COD</option><option value="ZALOPAY">ZaloPay</option></select></label>
      <button type="submit" disabled={!!data.busyId} className="mb-1 rounded-md bg-primary px-5 py-3 text-sm font-bold text-white disabled:opacity-50">Tìm kiếm</button>
    </form>
    <div className="mb-3 flex flex-wrap items-center justify-between gap-2 text-xs text-muted"><p>{data.result?.totalElements ?? 0} đơn phù hợp · Số lượng trên tab tính toàn hệ thống</p><label>Sắp xếp <select aria-label="Sắp xếp đơn hàng" value={oldest ? 'oldest' : 'newest'} disabled={!!data.busyId} onChange={e => filters({ oldestFirst: e.target.value === 'oldest' ? 'true' : '' })} className="ml-2 rounded border border-line bg-white p-2 text-ink"><option value="oldest">Cũ nhất trước</option><option value="newest">Mới nhất trước</option></select></label></div>
    {!data.detail && data.error && <p role="alert" className="notice error">{data.error}</p>}{!data.detail && data.notice && <p role="status" className="notice">{data.notice}</p>}
    {data.loading && <p role="status" className="mb-3 text-sm text-muted">Đang tải đơn hàng…</p>}
    <div className="overflow-x-auto rounded-md border border-line bg-white" aria-busy={data.loading}>
      <table className="w-full min-w-[1000px] text-left text-sm"><thead className="border-b border-line bg-panel text-xs text-muted"><tr><th className="px-4 py-3">Đơn hàng</th><th className="px-4 py-3">Người nhận</th><th className="px-4 py-3">Trạng thái</th><th className="px-4 py-3">Thanh toán</th><th className="px-4 py-3 text-right">Tổng tiền</th><th className="px-4 py-3 text-right">Thao tác</th></tr></thead>
        <tbody>{data.result?.content.map(order => { const next = nextOrderAction(order); return <tr key={order.id} data-order-id={order.id} className="border-b border-line last:border-b-0 hover:bg-canvas">
          <td className="px-4 py-4"><button type="button" disabled={!!data.busyId} onClick={() => { setNote(''); void data.open(order.id) }} className="font-mono font-bold text-primary underline-offset-4 hover:underline">{order.orderNumber}</button><p className="mt-1 text-xs text-muted">{new Date(order.orderedAt).toLocaleString('vi-VN')}</p><p className="mt-1 text-xs text-muted">{order.itemQuantity} sản phẩm</p>{order.status === 'PENDING' && order.paymentMethod === 'COD' && <p className="mt-1 text-xs font-semibold text-accent">{waitingTime(order.orderedAt)}</p>}</td>
          <td className="px-4 py-4"><p className="font-semibold">{order.recipientName}</p><a href={`tel:${order.recipientPhone}`} className="mt-1 block text-xs text-muted hover:underline">{order.recipientPhone}</a></td>
          <td className="px-4 py-4"><span className={`order-status status-${order.status.toLowerCase()}`}>{statusLabel(order.status)}</span></td>
          <td className="px-4 py-4"><span className="rounded border border-line bg-canvas px-2 py-1 text-xs font-semibold">{order.paymentMethod === 'COD' ? 'COD' : 'ZaloPay'}</span><p className="mt-2 text-xs text-muted">{paymentStatusLabel(order.paymentStatus)}</p></td>
          <td className="px-4 py-4 text-right font-semibold tabular-nums">{orderMoney(order.totalAmount)}</td>
          <td className="px-4 py-4"><div className="flex flex-col items-end gap-2">{next && <button type="button" disabled={disabled} onClick={() => void action(order, next)} className="whitespace-nowrap rounded-md bg-primary px-3 py-2 text-xs font-bold text-white hover:bg-primary-dark disabled:opacity-50">{data.busyId === order.id ? 'Đang cập nhật…' : actionLabels[next]}</button>}
            <button type="button" disabled={!!data.busyId || !!data.openingId} onClick={() => { setNote(''); void data.open(order.id) }} className="text-xs font-semibold text-primary underline underline-offset-4 disabled:opacity-50">{data.openingId === order.id ? 'Đang mở…' : 'Xem đơn'}</button>
            {['PENDING', 'CONFIRMED'].includes(order.status) && <details><summary className="cursor-pointer text-xs text-muted">Thao tác khác</summary><button type="button" disabled={disabled} onClick={() => void action(order, 'CANCELLED')} className="mt-2 rounded-md border border-line px-3 py-2 text-xs text-accent disabled:opacity-50">Hủy đơn</button></details>}</div></td>
        </tr> })}</tbody>
      </table>
      {!data.loading && !data.result?.content.length && <div className="px-5 py-12 text-center"><h2 className="text-lg font-semibold">Không có đơn hàng phù hợp</h2><p className="mt-2 text-sm text-muted">Bạn có thể chuyển hàng đợi hoặc thay đổi bộ lọc.</p></div>}
    </div>
    {data.result && data.result.totalPages > 1 && <nav className="order-pagination" aria-label="Phân trang đơn hàng"><button disabled={disabled || data.result.page === 0} onClick={() => setParams(p => { const q = new URLSearchParams(p); q.set('page', String(data.result!.page - 1)); return q })}>Trang trước</button><span>Trang {data.result.page + 1} / {data.result.totalPages}</span><button disabled={disabled || data.result.last} onClick={() => setParams(p => { const q = new URLSearchParams(p); q.set('page', String(data.result!.page + 1)); return q })}>Trang sau</button></nav>}
    {data.detail && <AdminOrderDrawer key={data.detail.id} order={data.detail} note={note} busy={!!data.busyId} suspended={!!decision} error={data.error} notice={data.notice} onNote={setNote} onClose={closeDrawer} onAction={next => void action(data.detail!, next)} />}
    {decision && <AdminOrderDecision order={decision.order} next={decision.next} initialNote={data.detail?.id === decision.order.id ? note : ''} busy={!!data.busyId} error={data.error} onClose={() => setDecision(null)} onConfirm={async value => { if (await data.update(decision.order, decision.next, value)) { setDecision(null); setNote('') } }} />}
  </section>
}
