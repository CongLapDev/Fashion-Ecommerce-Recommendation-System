import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { orderApi } from '../api/order'
import { AccountShell } from '../components/AccountShell'
import { CustomerReturnSection } from '../components/CustomerReturnSection'
import { useAuth } from '../auth/auth-context'
import type { OrderDetail } from '../types/order'
import { getErrorMessage } from '../utils/errors.js'
import { historyNoteLabel, paymentMethodLabel, paymentStatusLabel, statusLabel } from '../utils/orderLabels'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })

export function OrderDetailPage() {
  const { id = '' } = useParams()
  const { userId } = useAuth()
  return <OrderDetailContent key={`${userId}:${id}`} id={id} />
}

function OrderDetailContent({ id }: { id: string }) {
  const [order, setOrder] = useState<OrderDetail | null>(null)
  const [error, setError] = useState('')
  const [showCancel, setShowCancel] = useState(false)
  const [busy, setBusy] = useState(false)
  const submitting = useRef(false)
  const load = useCallback(() => orderApi.get(id).then(setOrder).catch(cause => setError(getErrorMessage(cause))), [id])
  useEffect(() => { void load() }, [load])

  async function cancel(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (submitting.current) return
    const reason = String(new FormData(event.currentTarget).get('reason') ?? '')
    submitting.current = true
    setBusy(true); setError('')
    try { setOrder(await orderApi.cancel(id, reason)); setShowCancel(false) }
    catch (cause) { setError(getErrorMessage(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }

  if (!order) return <AccountShell title="Chi tiết đơn hàng">{error ? <div className="notice error">{error}</div> : <p role="status">Đang tải…</p>}</AccountShell>
  const canCancel = order.status === 'PENDING' || order.status === 'CONFIRMED'
  const canResumeZaloPay = order.paymentMethod === 'ZALOPAY'
    && order.status === 'PENDING'
    && order.paymentStatus === 'PENDING'
    && Boolean(order.paymentUrl)
  return <AccountShell title={order.orderNumber}>
    <div className="mb-6 flex flex-wrap items-center justify-between gap-3"><Link to="/account/orders">← Danh sách đơn</Link><span className={`order-status status-${order.status.toLowerCase()}`}>{statusLabel(order.status)}</span></div>
    {error && <div className="notice error" role="alert">{error}</div>}
    {(order.status === 'DELIVERED' || order.status === 'COMPLETED' || order.status === 'RETURNED')
      && <CustomerReturnSection key={order.id} order={order} />}
    {canResumeZaloPay && <section className="mb-6 border-l-4 border-amber-500 bg-amber-50 p-5 text-amber-950">
      <h2 className="text-xl font-bold">Đơn hàng đang chờ thanh toán ZaloPay</h2>
      <p className="mt-2 leading-7">Đơn được giữ trong 15 phút. Hãy tiếp tục thanh toán trước khi hệ thống tự động hủy và hoàn lại tồn kho.</p>
      <a className="mt-4 inline-block rounded-md bg-primary px-5 py-3 font-bold text-white no-underline" href={order.paymentUrl ?? undefined}>
        Tiếp tục thanh toán ZaloPay
      </a>
    </section>}
    <div className="order-detail-grid">
      <section className="space-y-5">
        <div className="account-card max-w-none"><h2 className="text-2xl font-bold">Sản phẩm</h2>{order.items.map(item => <article className="flex gap-4 border-b border-line py-4 last:border-0" key={item.id}>{item.imageUrl ? <img className="h-28 w-20 object-cover" src={item.imageUrl} alt={item.productName} /> : <div className="h-28 w-20 bg-panel" />}<div className="flex-1"><strong>{item.productName}</strong><p className="text-sm text-muted">{[item.color, item.size, item.sku].filter(Boolean).join(' · ')}</p><p className="mt-2">{item.quantity} × {money.format(item.unitPrice)}</p>{(order.status === 'DELIVERED' || order.status === 'COMPLETED') && item.productId && <div className="mt-3"><Link to={`/products/${item.productId}?orderItemId=${item.id}`} className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary border border-primary/30 px-2.5 py-1 rounded hover:bg-primary/5 transition-colors">★ Viết đánh giá sản phẩm</Link></div>}</div><strong>{money.format(item.subtotal)}</strong></article>)}</div>
        <div className="account-card max-w-none"><h2 className="text-2xl font-bold">Lịch sử trạng thái</h2><ol className="order-timeline">{order.history.map(entry => { const note = historyNoteLabel(entry.note, entry.status); return <li key={entry.id}><span aria-hidden="true"/><div><strong>{statusLabel(entry.status)}</strong>{note && <p>{note}</p>}<small>{new Date(entry.createdAt).toLocaleString('vi-VN')}</small></div></li> })}</ol></div>
      </section>
      <aside className="space-y-5">
        <div className="account-card max-w-none"><h2 className="text-xl font-bold">Giao đến</h2><p className="mt-3 leading-7"><strong>{order.shippingAddress.name}</strong><br/>{order.shippingAddress.phone}<br/>{order.shippingAddress.street}, {order.shippingAddress.ward && `${order.shippingAddress.ward}, `}{order.shippingAddress.district}, {order.shippingAddress.province}</p></div>
        <div className="account-card max-w-none"><dl className="order-totals"><div><dt>Tạm tính</dt><dd>{money.format(order.subtotal)}</dd></div><div><dt>Giảm giá</dt><dd>− {money.format(order.discountAmount)}</dd></div><div><dt>Phí giao hàng</dt><dd>{money.format(order.shippingFee)}</dd></div><div className="total"><dt>Tổng cộng</dt><dd>{money.format(order.totalAmount)}</dd></div></dl><p className="mt-3 text-sm text-muted">{paymentMethodLabel(order.paymentMethod)} · {paymentStatusLabel(order.paymentStatus)}</p>{canCancel && <button className="primary bg-accent hover:bg-burgundy" onClick={() => setShowCancel(true)}>Hủy đơn hàng</button>}</div>
      </aside>
    </div>
    {showCancel && <dialog open className="cancel-dialog" aria-labelledby="cancel-title" onCancel={() => setShowCancel(false)}><form onSubmit={cancel}><h2 id="cancel-title" className="text-2xl font-bold">Xác nhận hủy đơn</h2><p className="mt-2 text-muted">Tồn kho sẽ được hoàn lại sau khi hủy.</p><label className="field"><span>Lý do (không bắt buộc)</span><textarea name="reason" maxLength={500}/></label><div className="flex gap-3"><button type="button" className="flex-1 border border-line p-3" onClick={() => setShowCancel(false)}>Giữ đơn</button><button className="flex-1 bg-accent p-3 font-bold text-white" disabled={busy}>{busy ? 'Đang hủy…' : 'Xác nhận hủy'}</button></div></form></dialog>}
  </AccountShell>
}
