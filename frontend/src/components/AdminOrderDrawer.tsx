import { useEffect, useRef } from 'react'
import type { OrderDetail, OrderStatus } from '../types/order'
import { actionLabels, nextOrderAction, orderMoney } from '../utils/adminOrders'
import { historyNoteLabel, paymentMethodLabel, paymentStatusLabel, statusLabel } from '../utils/orderLabels'

export function AdminOrderDrawer({ order, note, busy, suspended, error, notice, onNote, onClose, onAction }: {
  order: OrderDetail; note: string; busy: boolean; suspended: boolean; error: string; notice: string
  onNote: (value: string) => void; onClose: () => void; onAction: (next: OrderStatus) => void
}) {
  const panel = useRef<HTMLDivElement>(null)
  const controls = useRef({ onClose, busy, suspended })
  useEffect(() => { controls.current = { onClose, busy, suspended } }, [onClose, busy, suspended])
  useEffect(() => {
    const previous = document.activeElement as HTMLElement | null
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'; panel.current?.focus()
    function keydown(event: KeyboardEvent) {
      if (controls.current.suspended) return
      if (event.key === 'Escape') { event.preventDefault(); if (!controls.current.busy) controls.current.onClose(); return }
      if (event.key !== 'Tab') return
      const nodes = panel.current?.querySelectorAll<HTMLElement>('button:not(:disabled), a[href], textarea:not(:disabled)')
      if (!nodes?.length) { event.preventDefault(); panel.current?.focus(); return }
      const first = nodes[0], last = nodes[nodes.length - 1]
      if (event.shiftKey && (document.activeElement === first || document.activeElement === panel.current)) { event.preventDefault(); last.focus() }
      else if (!event.shiftKey && (document.activeElement === last || document.activeElement === panel.current)) { event.preventDefault(); first.focus() }
    }
    document.addEventListener('keydown', keydown)
    return () => { document.body.style.overflow = overflow; document.removeEventListener('keydown', keydown); if (previous?.isConnected) previous.focus() }
  }, [])
  const next = nextOrderAction(order)
  return <div className="fixed inset-0 z-40 flex justify-end bg-ink/40" aria-hidden={suspended || undefined}>
    <div ref={panel} role="dialog" aria-modal="true" aria-labelledby="admin-order-title" tabIndex={-1} className="flex h-dvh w-full max-w-2xl flex-col bg-canvas text-ink shadow-xl">
      <header className="flex items-start justify-between gap-4 border-b border-line px-5 py-5 sm:px-7">
        <div><p className="text-xs font-semibold text-muted">Chi tiết đơn hàng</p><h2 id="admin-order-title" className="mt-1 text-2xl font-bold">{order.orderNumber}</h2><p className="mt-2 text-sm text-muted">{new Date(order.orderedAt).toLocaleString('vi-VN')}</p></div>
        <button type="button" disabled={busy} onClick={onClose} className="rounded-md border border-line px-4 py-2 text-sm font-semibold disabled:opacity-50">Đóng</button>
      </header>
      <div className="min-h-0 flex-1 overflow-y-auto px-5 py-6 sm:px-7">
        <div className="flex flex-wrap items-center gap-3"><span className={`order-status status-${order.status.toLowerCase()}`}>{statusLabel(order.status)}</span><span className="text-sm">{paymentMethodLabel(order.paymentMethod)} · {paymentStatusLabel(order.paymentStatus)}</span></div>
        <section className="mt-6 rounded-md border border-line bg-white p-4" aria-label="Thông tin người nhận">
          <h3 className="font-bold">Người nhận</h3><p className="mt-2 font-semibold">{order.shippingAddress.name}</p><a href={`tel:${order.shippingAddress.phone}`} className="mt-1 inline-block text-sm font-semibold text-primary underline">{order.shippingAddress.phone}</a>
          <p className="mt-2 text-sm leading-6 text-muted">{[order.shippingAddress.street, order.shippingAddress.ward, order.shippingAddress.district, order.shippingAddress.province].filter(Boolean).join(', ')}</p>
          {order.notes && <p className="mt-3 whitespace-pre-wrap border-t border-line pt-3 text-sm"><strong>Ghi chú khách: </strong>{order.notes}</p>}
        </section>
        <section className="mt-6" aria-label="Sản phẩm trong đơn"><h3 className="font-bold">Sản phẩm · {order.items.reduce((sum, item) => sum + item.quantity, 0)} sản phẩm</h3>
          <ul className="mt-3 divide-y divide-line">{order.items.map(item => <li key={item.id} className="flex gap-3 py-4">
            {item.imageUrl && <img src={item.imageUrl} alt="" className="h-20 w-16 shrink-0 bg-panel object-cover" />}
            <div className="min-w-0 flex-1"><p className="text-sm font-semibold">{item.productName}</p><p className="mt-1 text-xs text-muted">{[item.sku, item.size, item.color].filter(Boolean).join(' · ')}</p><p className="mt-2 text-sm">{item.quantity} × {orderMoney(item.unitPrice)}</p></div><p className="text-sm font-semibold tabular-nums">{orderMoney(item.subtotal)}</p>
          </li>)}</ul>
          <dl className="space-y-2 border-t border-line pt-4 text-sm"><div className="flex justify-between"><dt>Tiền hàng</dt><dd>{orderMoney(order.subtotal)}</dd></div><div className="flex justify-between"><dt>Giảm giá {order.couponCode && `(${order.couponCode})`}</dt><dd>−{orderMoney(order.discountAmount)}</dd></div><div className="flex justify-between"><dt>Phí giao hàng</dt><dd>{orderMoney(order.shippingFee)}</dd></div><div className="flex justify-between pt-2 text-base font-bold"><dt>Tổng tiền</dt><dd>{orderMoney(order.totalAmount)}</dd></div></dl>
        </section>
        <section className="mt-7" aria-label="Lịch sử đơn hàng"><h3 className="font-bold">Lịch sử xử lý</h3><ol className="mt-4 space-y-4 border-l-2 border-line pl-4">{order.history.map(item => <li key={item.id}><p className="text-sm font-semibold">{statusLabel(item.status)}</p><p className="mt-1 text-xs text-muted">{new Date(item.createdAt).toLocaleString('vi-VN')}</p>{item.note && <p className="mt-1 whitespace-pre-wrap text-sm text-muted">{historyNoteLabel(item.note, item.status)}</p>}</li>)}</ol></section>
      </div>
      <footer className="shrink-0 border-t border-line bg-white px-5 py-4 sm:px-7">
        {error && <p role="alert" className="mb-3 text-sm text-accent">{error}</p>}{notice && <p role="status" className="mb-3 text-sm text-primary">{notice}</p>}
        {(next || ['PENDING', 'CONFIRMED'].includes(order.status)) && <label className="field"><span>Ghi chú cập nhật (khách có thể xem)</span><textarea rows={2} maxLength={1000} value={note} disabled={busy} onChange={e => onNote(e.target.value)} placeholder="Bổ sung thông tin xử lý nếu cần" /></label>}
        <div className="mt-3 flex flex-wrap justify-between gap-3">{['PENDING', 'CONFIRMED'].includes(order.status) ? <button type="button" disabled={busy} onClick={() => onAction('CANCELLED')} className="rounded-md border border-line px-4 py-2 text-sm text-accent disabled:opacity-50">Hủy đơn</button> : <span />}
          {next ? <button type="button" disabled={busy} onClick={() => onAction(next)} className="rounded-md bg-primary px-5 py-3 text-sm font-bold text-white hover:bg-primary-dark disabled:opacity-50">{busy ? 'Đang cập nhật…' : actionLabels[next]}</button> : <p className="text-sm text-muted">{order.paymentMethod === 'ZALOPAY' && order.paymentStatus !== 'PAID' && order.status === 'PENDING' ? 'Chờ ZaloPay xác nhận thanh toán.' : 'Đơn hàng không còn bước xử lý tiếp theo.'}</p>}
        </div>
      </footer>
    </div>
  </div>
}
