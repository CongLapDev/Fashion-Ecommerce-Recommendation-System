import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api/client'
import { createReturnRequest, getReturnEligibility, getReturnRequest } from '../api/return'
import { useReturnResource } from '../hooks/useReturnResource'
import type { OrderDetail } from '../types/order'
import type { ReturnSummaryResponse } from '../types/return'
import { getErrorMessage } from '../utils/errors.js'
import { returnAcceptedMessage, returnDate, returnMoney } from '../utils/returnLabels'
import { ReturnDialog } from './ReturnDialog'
import { ReturnStatusBadge } from './ReturnStatusBadge'

export function CustomerReturnSection({ order }: { order: OrderDetail }) {
  const load = useCallback(async () => {
    const [eligibility, request] = await Promise.all([getReturnEligibility(order.id), getReturnRequest(order.id)])
    return { eligibility, request }
  }, [order.id])
  const resource = useReturnResource(load)
  const [created, setCreated] = useState<ReturnSummaryResponse | null>(null)
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const submitting = useRef(false)
  const active = useRef(true)
  useEffect(() => { active.current = true; return () => { active.current = false } }, [])
  // This component is keyed by account/order in OrderDetailPage.
  const request = created ?? resource.data?.request

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (submitting.current) return
    if (!reason.trim() || reason.length > 1000) { setError('Vui lòng nhập lý do hoàn hàng, tối đa 1000 ký tự.'); return }
    submitting.current = true
    setBusy(true); setError('')
    try {
      const result = await createReturnRequest(order.id, { reason })
      if (active.current) { setCreated(result); setOpen(false); setReason('') }
    } catch (cause) {
      if (active.current) {
        setError(getErrorMessage(cause))
        if (cause instanceof ApiError && cause.status === 409) { setOpen(false); await resource.refresh() }
      }
    } finally {
      submitting.current = false
      if (active.current) setBusy(false)
    }
  }

  return <section className="account-card mb-6 max-w-none" aria-labelledby="customer-return-title">
    <h2 id="customer-return-title" className="text-xl font-bold">Thông tin hoàn hàng</h2>
    {error && !open && <p className="notice error" role="alert">{error}</p>}
    {resource.loading && !request && <p className="mt-3 text-sm text-muted" role="status">Đang kiểm tra điều kiện hoàn hàng…</p>}
    {resource.error && !request && <div className="notice error" role="alert"><p>{resource.error}</p>
      <button type="button" className="mt-2 font-semibold underline" onClick={() => void resource.refresh()}>Thử lại</button></div>}
    {request ? <div className="mt-4 space-y-3">
      <ReturnStatusBadge status={request.status} />
      <p className="text-sm text-muted">Ngày gửi: {returnDate(request.requestedAt)}</p>
      <p className="whitespace-pre-wrap break-words"><strong>Lý do hoàn hàng:</strong> {request.reason}</p>
      {request.status !== 'REQUESTED' && <p className="text-sm text-muted">
        {request.status === 'APPROVED' ? 'Ngày chấp nhận' : 'Ngày từ chối'}: {returnDate(request.decidedAt)}</p>}
      {request.adminNote && <p className="whitespace-pre-wrap break-words"><strong>
        {request.status === 'REJECTED' ? 'Lý do từ chối:' : 'Ghi chú của Admin:'}</strong> {request.adminNote}</p>}
      {request.status === 'APPROVED' && <p className="notice" role="status">{returnAcceptedMessage} Việc chuyển tiền do cửa hàng xử lý bên ngoài hệ thống.</p>}
      {request.status === 'REQUESTED' && <p className="text-sm text-muted">Cửa hàng sẽ liên hệ để kiểm tra và hướng dẫn hoàn trả toàn bộ đơn.</p>}
    </div> : resource.data && <div className="mt-3">
      {resource.data.eligibility.eligible ? <>
        <p className="text-sm text-muted">Có thể gửi yêu cầu đến {returnDate(resource.data.eligibility.deadline)} (giờ Việt Nam).</p>
        <button type="button" className="mt-4 rounded-md border border-primary px-5 py-3 font-semibold text-primary hover:bg-primary-soft"
          onClick={() => { setError(''); setOpen(true) }}>Yêu cầu hoàn hàng</button>
      </> : <p className="text-sm text-muted">{getErrorMessage({ code: resource.data.eligibility.reason ?? 'RETURN_NOT_ELIGIBLE' })}</p>}
    </div>}
    {open && <ReturnDialog title="Yêu cầu hoàn hàng" busy={busy} onClose={() => { if (!submitting.current) setOpen(false) }}>
      <form onSubmit={submit}>
        <p className="mt-3 text-sm">Đơn <strong>{order.orderNumber}</strong> · {returnMoney.format(order.totalAmount)}</p>
        <p className="mt-3 text-sm leading-6 text-muted">Hệ thống sẽ hoàn trả toàn bộ sản phẩm trong đơn sau khi liên hệ và kiểm tra.</p>
        <label className="field"><span>Lý do hoàn hàng (bắt buộc)</span>
          <textarea required maxLength={1000} rows={4} value={reason} disabled={busy}
            onChange={event => setReason(event.target.value)} aria-describedby="return-reason-count" /></label>
        <p id="return-reason-count" className="text-right text-xs text-muted">{reason.length}/1000 ký tự</p>
        {error && <p className="notice error" role="alert">{error}</p>}
        <div className="mt-5 flex flex-wrap justify-end gap-3">
          <button type="button" disabled={busy} className="rounded-md border border-line px-5 py-3 disabled:opacity-60" onClick={() => setOpen(false)}>Đóng</button>
          <button type="submit" disabled={busy || !reason.trim()} className="rounded-md bg-primary px-5 py-3 font-bold text-white hover:bg-primary-dark disabled:opacity-60">
            {busy ? 'Đang gửi…' : 'Gửi yêu cầu'}</button>
        </div>
      </form>
    </ReturnDialog>}
  </section>
}
