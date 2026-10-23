import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { ApiError } from '../api/client'
import { approveReturn, getAdminReturnDetail, rejectReturn } from '../api/return'
import { useAuth } from '../auth/auth-context'
import { ReturnDecisionDialog } from '../components/ReturnDecisionDialog'
import { ReturnStatusBadge } from '../components/ReturnStatusBadge'
import { useReturnResource } from '../hooks/useReturnResource'
import { getErrorMessage } from '../utils/errors.js'
import { paymentMethodLabel, paymentStatusLabel, statusLabel } from '../utils/orderLabels'
import { notifyReturnUpdated } from '../utils/returnEvents'
import { returnAcceptedMessage, returnDate, returnMoney } from '../utils/returnLabels'

export function AdminReturnDetailPage() {
  const { id = '' } = useParams()
  const { userId } = useAuth()
  return <ReturnDetail key={`${userId}:${id}`} id={id} />
}

function ReturnDetail({ id }: { id: string }) {
  const [params] = useSearchParams()
  const load = useCallback(() => getAdminReturnDetail(id), [id])
  const { data, loading, error, refresh } = useReturnResource(load)
  const [action, setAction] = useState<'approve' | 'reject' | null>(null)
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState('')
  const [notice, setNotice] = useState('')
  const submitting = useRef(false)
  const mounted = useRef(true)
  useEffect(() => { mounted.current = true; return () => { mounted.current = false } }, [])

  async function decide(note: string) {
    if (!action || !data || submitting.current) return
    submitting.current = true
    setBusy(true); setActionError(''); setNotice('')
    try {
      const input = { expectedVersion: data.request.version }
      const result = action === 'approve' ? await approveReturn(id, { ...input, adminNote: note || undefined })
        : await rejectReturn(id, { ...input, reason: note })
      notifyReturnUpdated()
      if (!mounted.current) return
      setAction(null)
      setNotice(result.status === 'APPROVED' ? returnAcceptedMessage : 'Đã từ chối yêu cầu hoàn hàng. Lý do đã được phản hồi cho khách.')
      await refresh()
    } catch (cause) {
      if (!mounted.current) return
      if (cause instanceof ApiError && cause.status === 409) {
        setAction(null)
        setActionError(cause.code === 'RETURN_VERSION_CONFLICT' || cause.code === 'RETURN_ALREADY_DECIDED'
          ? 'Yêu cầu vừa được Admin khác cập nhật. Dữ liệu mới nhất đã được yêu cầu tải lại; vui lòng kiểm tra trước khi thao tác tiếp.'
          : getErrorMessage(cause))
        notifyReturnUpdated()
        await refresh()
      } else setActionError(getErrorMessage(cause))
    } finally {
      submitting.current = false
      if (mounted.current) setBusy(false)
    }
  }

  return <section className="mx-auto max-w-6xl px-5 py-8">
    <Link className="text-sm font-semibold text-primary" to={`/admin/returns?${params}`}>← Danh sách yêu cầu hoàn hàng</Link>
    <header className="my-6 flex flex-wrap items-center justify-between gap-4">
      <div><p className="text-xs font-bold uppercase tracking-[.18em] text-accent">Xử lý hoàn hàng</p>
        <h1 className="mt-2 text-3xl font-bold">{data ? data.order.orderNumber : 'Chi tiết yêu cầu hoàn hàng'}</h1></div>
      <button type="button" disabled={loading || busy} onClick={() => void refresh()}
        className="rounded-md border border-line px-4 py-2 font-semibold disabled:opacity-60">Làm mới</button>
    </header>
    {notice && <p className="notice" role="status">{notice}</p>}
    {actionError && !action && <p className="notice error" role="alert">{actionError}</p>}
    {error && <div className="notice error" role="alert"><p>{error}</p><button type="button" className="mt-2 font-bold underline" onClick={() => void refresh()}>Thử lại</button></div>}
    {loading && <p role="status">Đang tải chi tiết hoàn hàng…</p>}
    {data && <div className="space-y-5">
      <div className="account-card max-w-none">
        <ReturnStatusBadge status={data.request.status} />
        <dl className="mt-4 grid gap-4 text-sm sm:grid-cols-2">
          <div><dt className="text-muted">Ngày giao hàng</dt><dd>{returnDate(data.deliveredAt)}</dd></div>
          <div><dt className="text-muted">Ngày gửi yêu cầu</dt><dd>{returnDate(data.request.requestedAt)}</dd></div>
          <div className="sm:col-span-2"><dt className="text-muted">Lý do khách yêu cầu hoàn hàng</dt><dd className="mt-1 whitespace-pre-wrap break-words font-semibold">{data.request.reason}</dd></div>
          {data.request.decidedAt && <div><dt className="text-muted">Ngày quyết định</dt><dd>{returnDate(data.request.decidedAt)}</dd></div>}
          {data.request.adminNote && <div className="sm:col-span-2"><dt className="text-muted">{data.request.status === 'REJECTED' ? 'Lý do từ chối' : 'Ghi chú xử lý (khách hàng có thể xem)'}</dt>
            <dd className="whitespace-pre-wrap break-words">{data.request.adminNote}</dd></div>}
        </dl>
        {data.request.status === 'APPROVED' && <p className="notice">{returnAcceptedMessage} Việc chuyển tiền được xử lý bên ngoài hệ thống.</p>}
      </div>
      <div className="grid gap-5 md:grid-cols-2">
        <section className="account-card max-w-none"><h2 className="text-xl font-bold">Tài khoản khách hàng hiện tại</h2>
          <dl className="mt-4 space-y-3 text-sm"><div><dt className="text-muted">Họ tên tài khoản</dt><dd>{data.customerName || 'Chưa có thông tin'}</dd></div>
            <div><dt className="text-muted">Email tài khoản</dt><dd className="break-all">{data.customerEmail || 'Chưa có thông tin'}</dd></div></dl></section>
        <section className="account-card max-w-none"><h2 className="text-xl font-bold">Người nhận lúc đặt hàng</h2>
          <p className="mt-4 leading-7"><strong>{data.order.shippingAddress.name}</strong><br />{data.order.shippingAddress.phone}<br />
            {[data.order.shippingAddress.street, data.order.shippingAddress.ward, data.order.shippingAddress.district, data.order.shippingAddress.province].filter(Boolean).join(', ')}</p>
          <p className="mt-2 text-xs text-muted">Thông tin giao hàng được lưu cùng đơn, có thể khác tài khoản hiện tại.</p></section>
      </div>
      <section className="account-card max-w-none"><h2 className="text-xl font-bold">Sản phẩm hoàn trả — toàn bộ đơn</h2>
        <div className="mt-4 overflow-x-auto"><table className="w-full min-w-[640px] text-left text-sm">
          <thead className="bg-panel text-muted"><tr><th className="p-3">Sản phẩm / SKU</th><th className="p-3">Size / Màu</th><th className="p-3">Số lượng</th><th className="p-3">Đơn giá</th><th className="p-3 text-right">Thành tiền</th></tr></thead>
          <tbody className="divide-y divide-line">{data.order.items.map(item => <tr key={item.id}>
            <td className="p-3"><strong>{item.productName}</strong><p className="text-muted">{item.sku}</p></td>
            <td className="p-3">{item.size || '—'} / {item.color || '—'}</td><td className="p-3">{item.quantity}</td>
            <td className="p-3">{returnMoney.format(item.unitPrice)}</td><td className="p-3 text-right font-semibold">{returnMoney.format(item.subtotal)}</td>
          </tr>)}</tbody></table></div>
        <dl className="order-totals ml-auto mt-5 max-w-md">
          <div><dt>Tạm tính</dt><dd>{returnMoney.format(data.order.subtotal)}</dd></div>
          <div><dt>Giảm giá {data.order.couponCode && `(${data.order.couponCode})`}</dt><dd>− {returnMoney.format(data.order.discountAmount)}</dd></div>
          <div><dt>Phí giao hàng</dt><dd>{returnMoney.format(data.order.shippingFee)}</dd></div>
          <div className="total"><dt>Tổng giá trị đơn</dt><dd>{returnMoney.format(data.order.totalAmount)}</dd></div>
        </dl>
        <p className="mt-4 text-sm text-muted">{statusLabel(data.order.status)} · {paymentMethodLabel(data.order.paymentMethod)} · {paymentStatusLabel(data.order.paymentStatus)}</p>
        <p className="mt-2 text-xs text-muted">Tổng giá trị đơn không phải xác nhận số tiền đã hoàn.</p>
      </section>
      {data.request.status === 'REQUESTED' && !error && !loading && <div className="flex flex-wrap gap-3">
        <button type="button" disabled={busy} className="rounded-md bg-primary px-5 py-3 font-bold text-white hover:bg-primary-dark disabled:opacity-60"
          onClick={() => { setActionError(''); setAction('approve') }}>Chấp nhận hoàn hàng</button>
        <button type="button" disabled={busy} className="rounded-md border border-accent px-5 py-3 font-bold text-accent hover:bg-accent/5 disabled:opacity-60"
          onClick={() => { setActionError(''); setAction('reject') }}>Từ chối hoàn hàng</button>
      </div>}
    </div>}
    {action && <ReturnDecisionDialog key={action} action={action} busy={busy} error={actionError}
      onClose={() => { if (!submitting.current) setAction(null) }} onSubmit={note => void decide(note)} />}
  </section>
}
