import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { adminOrderApi } from '../api/order'
import type { OrderDetail, OrderPage, OrderStatus, PaymentStatus, PaymentMethod } from '../types/order'
import { getErrorMessage } from '../utils/errors.js'
import { statusLabel } from '../utils/orderLabels'

const pageSize = 20
const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const statusTabs: Array<{ label: string; value: OrderStatus | '' }> = [
  { label: 'Tất cả', value: '' },
  { label: 'Chờ xử lý', value: 'PENDING' },
  { label: 'Đã xác nhận', value: 'CONFIRMED' },
  { label: 'Đang chuẩn bị', value: 'PROCESSING' },
  { label: 'Đang giao', value: 'SHIPPED' },
  { label: 'Đã giao', value: 'DELIVERED' },
  { label: 'Hoàn tất', value: 'COMPLETED' },
  { label: 'Đã hủy', value: 'CANCELLED' },
  { label: 'Đã hoàn hàng', value: 'RETURNED' },
]
const nextStatuses: Partial<Record<OrderStatus, OrderStatus[]>> = {
  PENDING: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['PROCESSING', 'CANCELLED'],
  PROCESSING: ['SHIPPED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: ['COMPLETED'],
}
const paymentLabels: Record<PaymentStatus, string> = {
  PENDING: 'Chờ thanh toán', PAID: 'Đã thanh toán', FAILED: 'Thất bại', REFUNDED: 'Cần hoàn tiền',
}

export function AdminOrdersPage() {
  const [params] = useSearchParams()
  return <AdminOrders key={params.toString()} params={params} />
}

function AdminOrders({ params }: { params: URLSearchParams }) {
  const [result, setResult] = useState<OrderPage | null>(null)
  const [status, setStatus] = useState<OrderStatus | ''>(() => statusTabs.some(tab => tab.value === params.get('status')) ? params.get('status') as OrderStatus : '')
  const [paymentStatus, setPaymentStatus] = useState<PaymentStatus | ''>(() => ['PENDING','PAID','FAILED','REFUNDED'].includes(params.get('paymentStatus') ?? '') ? params.get('paymentStatus') as PaymentStatus : '')
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod | ''>(() => ['COD','ZALOPAY'].includes(params.get('paymentMethod') ?? '') ? params.get('paymentMethod') as PaymentMethod : '')
  const [searchInput, setSearchInput] = useState(() => (params.get('search') ?? '').slice(0, 100))
  const [search, setSearch] = useState(() => (params.get('search') ?? '').slice(0, 100))
  const [page, setPage] = useState(0)
  const [detail, setDetail] = useState<OrderDetail | null>(null)
  const [note, setNote] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setResult(await adminOrderApi.list({ status, paymentStatus, paymentMethod, search, page, size: pageSize }))
    } catch (cause) {
      setError(getErrorMessage(cause))
    } finally {
      setLoading(false)
    }
  }, [page, paymentStatus, paymentMethod, search, status])

  useEffect(() => { void load() }, [load])
  const linkedOrder = params.get('orderId')
  useEffect(() => {
    let active = true
    if (linkedOrder) void adminOrderApi.get(linkedOrder).then(value => { if (active) setDetail(value) }).catch(cause => { if (active) setError(getErrorMessage(cause)) })
    return () => { active = false }
  }, [linkedOrder])

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setPage(0)
    setSearch(searchInput.trim())
  }

  async function openOrder(id: string) {
    setError('')
    setNotice('')
    try {
      setDetail(await adminOrderApi.get(id))
      setNote('')
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  async function updateStatus(next: OrderStatus) {
    if (!detail) return
    setSaving(true)
    setError('')
    setNotice('')
    try {
      const updated = await adminOrderApi.updateStatus(detail.id, next, note)
      setDetail(updated)
      setNote('')
      setNotice(`Đã chuyển ${updated.orderNumber} sang “${statusLabel(updated.status)}”.`)
      await load()
    } catch (cause) {
      setError(getErrorMessage(cause))
    } finally {
      setSaving(false)
    }
  }

  const orders = result?.content ?? []

  return (
    <section className="mx-auto max-w-7xl px-5 py-8">
      <header className="mb-7 flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase tracking-[.18em] text-accent">Quản trị thương mại</p>
          <h1 className="mt-2 font-display text-3xl font-bold">Đơn hàng</h1>
          <p className="mt-2 text-sm text-muted">Theo dõi thanh toán và cập nhật tiến độ xử lý theo đúng vòng đời đơn hàng.</p>
        </div>
        <p className="text-sm text-muted"><strong className="text-ink">{result?.totalElements ?? 0}</strong> đơn hàng</p>
      </header>

      <div className="order-tabs" role="tablist" aria-label="Lọc trạng thái đơn hàng">
        {statusTabs.map(tab => (
          <button key={tab.value} type="button" role="tab" aria-selected={status === tab.value}
            className={status === tab.value ? 'active' : ''}
            onClick={() => { setStatus(tab.value); setPage(0) }}>{tab.label}</button>
        ))}
      </div>

      <form className="mb-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-[minmax(220px,1fr)_220px_180px_auto]" onSubmit={submitSearch}>
        <label className="field"><span className="sr-only">Tìm mã đơn hàng</span><input value={searchInput}
          onChange={event => setSearchInput(event.target.value)} placeholder="Tìm theo mã đơn hàng" /></label>
        <label className="field"><span className="sr-only">Trạng thái thanh toán</span><select value={paymentStatus}
          onChange={event => { setPaymentStatus(event.target.value as PaymentStatus | ''); setPage(0) }}>
          <option value="">Mọi trạng thái thanh toán</option>
          {(Object.keys(paymentLabels) as PaymentStatus[]).map(value => <option key={value} value={value}>{paymentLabels[value]}</option>)}
        </select></label>
        <label className="field"><span className="sr-only">Phương thức thanh toán</span><select value={paymentMethod}
          onChange={event => { setPaymentMethod(event.target.value as PaymentMethod | ''); setPage(0) }}>
          <option value="">Mọi phương thức</option><option value="COD">COD</option><option value="ZALOPAY">ZaloPay</option>
        </select></label>
        <button className="rounded-md bg-primary px-5 py-3 font-bold text-white" type="submit">Tìm kiếm</button>
      </form>

      {error && <div className="notice error" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}
      {loading && <p role="status">Đang tải đơn hàng…</p>}
      {!loading && orders.length === 0 && <div className="account-card">Không có đơn hàng phù hợp.</div>}

      {!loading && orders.length > 0 && (
        <div className="overflow-x-auto rounded-md border border-line bg-white">
          <table className="w-full min-w-[820px] border-collapse text-left text-sm">
            <thead className="bg-panel text-xs uppercase tracking-wide text-muted"><tr>
              <th className="px-4 py-3">Mã đơn</th><th className="px-4 py-3">Thời gian</th>
              <th className="px-4 py-3">Trạng thái</th><th className="px-4 py-3">Thanh toán</th>
              <th className="px-4 py-3 text-right">Tổng tiền</th><th className="px-4 py-3"><span className="sr-only">Thao tác</span></th>
            </tr></thead>
            <tbody>{orders.map(order => <tr key={order.id} className="border-t border-line">
              <td className="px-4 py-3 font-mono font-semibold">{order.orderNumber}</td>
              <td className="px-4 py-3 text-muted">{new Date(order.orderedAt).toLocaleString('vi-VN')}</td>
              <td className="px-4 py-3"><span className={`order-status status-${order.status.toLowerCase()}`}>{statusLabel(order.status)}</span></td>
              <td className="px-4 py-3">{paymentLabels[order.paymentStatus]}</td>
              <td className="px-4 py-3 text-right font-semibold tabular-nums">{money.format(order.totalAmount)}</td>
              <td className="px-4 py-3 text-right"><button type="button" className="font-semibold text-primary underline underline-offset-2"
                onClick={() => void openOrder(order.id)}>Chi tiết</button></td>
            </tr>)}</tbody>
          </table>
        </div>
      )}

      {result && result.totalPages > 1 && <nav className="order-pagination" aria-label="Phân trang đơn hàng">
        <button disabled={page === 0 || loading} onClick={() => setPage(value => value - 1)}>Trang trước</button>
        <span>Trang {page + 1} / {result.totalPages}</span>
        <button disabled={result.last || loading} onClick={() => setPage(value => value + 1)}>Trang sau</button>
      </nav>}

      {detail && <OrderAdminPanel order={detail} note={note} saving={saving} onNote={setNote}
        onClose={() => setDetail(null)} onUpdate={updateStatus} />}
    </section>
  )
}

type OrderAdminPanelProps = {
  order: OrderDetail
  note: string
  saving: boolean
  onNote: (value: string) => void
  onClose: () => void
  onUpdate: (status: OrderStatus) => Promise<void>
}

function OrderAdminPanel({ order, note, saving, onNote, onClose, onUpdate }: OrderAdminPanelProps) {
  const available = nextStatuses[order.status] ?? []
  return <dialog open className="cancel-dialog max-h-[88dvh] overflow-y-auto" aria-labelledby="admin-order-title">
    <div className="flex items-start justify-between gap-4">
      <div><p className="text-xs font-bold uppercase tracking-[.18em] text-accent">Chi tiết đơn hàng</p>
        <h2 id="admin-order-title" className="mt-2 font-display text-2xl font-bold">{order.orderNumber}</h2></div>
      <button type="button" className="text-button" onClick={onClose}>Đóng</button>
    </div>
    <dl className="mt-6 grid gap-3 text-sm sm:grid-cols-2">
      <div><dt className="text-muted">Người nhận</dt><dd className="font-semibold">{order.shippingAddress.name}</dd></div>
      <div><dt className="text-muted">Điện thoại</dt><dd>{order.shippingAddress.phone}</dd></div>
      <div><dt className="text-muted">Trạng thái</dt><dd>{statusLabel(order.status)}</dd></div>
      <div><dt className="text-muted">Thanh toán</dt><dd>{paymentLabels[order.paymentStatus]}</dd></div>
      <div className="sm:col-span-2"><dt className="text-muted">Địa chỉ</dt><dd>{[order.shippingAddress.street, order.shippingAddress.ward, order.shippingAddress.district, order.shippingAddress.province].filter(Boolean).join(', ')}</dd></div>
      <div><dt className="text-muted">Phương thức</dt><dd>{order.paymentMethod}</dd></div>
      <div><dt className="text-muted">Tổng tiền</dt><dd className="font-bold">{money.format(order.totalAmount)}</dd></div>
    </dl>
    <div className="mt-6 border-t border-line pt-5">
      <label className="field"><span>Ghi chú cập nhật</span><textarea maxLength={1000} value={note}
        onChange={event => onNote(event.target.value)} placeholder="Ghi chú nội bộ, không bắt buộc" /></label>
      {available.length > 0 ? <div className="mt-4 flex flex-wrap gap-2">{available.map(next =>
        <button key={next} type="button" disabled={saving}
          className={next === 'CANCELLED' ? 'rounded-md border border-red-300 bg-red-50 px-4 py-2 font-bold text-red-800 disabled:opacity-50' : 'rounded-md bg-primary px-4 py-2 font-bold text-white disabled:opacity-50'}
          onClick={() => void onUpdate(next)}>{statusLabel(next)}</button>)}</div>
        : <p className="text-sm text-muted">Đơn hàng không còn bước chuyển trạng thái khả dụng.</p>}
    </div>
  </dialog>
}
