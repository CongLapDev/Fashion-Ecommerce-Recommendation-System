import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { orderApi } from '../api/order'
import { AccountShell } from '../components/AccountShell'
import type { OrderPage, OrderStatus } from '../types/order'
import { getErrorMessage } from '../utils/errors.js'
import { statusLabel } from '../utils/orderLabels'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const tabs: Array<{ label: string; value: OrderStatus | '' }> = [
  { label: 'Tất cả', value: '' }, { label: 'Chờ xử lý', value: 'PENDING' },
  { label: 'Đã xác nhận', value: 'CONFIRMED' }, { label: 'Đang giao', value: 'SHIPPED' },
  { label: 'Hoàn tất', value: 'COMPLETED' }, { label: 'Đã hủy', value: 'CANCELLED' },
]

export function OrdersPage() {
  const [status, setStatus] = useState<OrderStatus | ''>('')
  const [page, setPage] = useState(0)
  const [result, setResult] = useState<OrderPage | null>(null)
  const [error, setError] = useState('')
  useEffect(() => { setError(''); void orderApi.list(status, page).then(setResult).catch(cause => setError(getErrorMessage(cause))) }, [status, page])
  return <AccountShell title="Đơn hàng">
    <div className="order-tabs" role="tablist">{tabs.map(tab => <button type="button" role="tab" aria-selected={status === tab.value} className={status === tab.value ? 'active' : ''} key={tab.value} onClick={() => { setStatus(tab.value); setPage(0) }}>{tab.label}</button>)}</div>
    {error && <div className="notice error" role="alert">{error}</div>}
    {!result && !error && <p role="status">Đang tải đơn hàng…</p>}
    {result?.content.length === 0 && <div className="account-card"><p>Bạn chưa có đơn hàng phù hợp.</p><Link to="/">Tiếp tục mua sắm</Link></div>}
    <div className="grid gap-3">{result?.content.map(order => <Link className="order-row" to={`/account/orders/${order.id}`} key={order.id}>
      <div><strong>{order.orderNumber}</strong><p>{new Date(order.orderedAt).toLocaleString('vi-VN')}</p></div>
      <span className={`order-status status-${order.status.toLowerCase()}`}>{statusLabel(order.status)}</span>
      <strong>{money.format(order.totalAmount)}</strong>
    </Link>)}</div>
    {result && result.totalPages > 1 && <div className="order-pagination"><button disabled={page === 0} onClick={() => setPage(value => value - 1)}>Trước</button><span>Trang {page + 1}/{result.totalPages}</span><button disabled={result.last} onClick={() => setPage(value => value + 1)}>Sau</button></div>}
  </AccountShell>
}
