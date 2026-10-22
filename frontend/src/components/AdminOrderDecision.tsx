import { useState, type FormEvent } from 'react'
import type { OrderStatus, OrderSummary } from '../types/order'
import { ReturnDialog } from './ReturnDialog'
import { actionLabels, orderMoney } from '../utils/adminOrders'

export function AdminOrderDecision({ order, next, initialNote, busy, error, onClose, onConfirm }: {
  order: OrderSummary; next: OrderStatus; initialNote: string; busy: boolean; error: string
  onClose: () => void; onConfirm: (note: string) => void
}) {
  const [note, setNote] = useState(initialNote), [checked, setChecked] = useState(false)
  const cancel = next === 'CANCELLED'
  function submit(event: FormEvent) { event.preventDefault(); if (!busy && (cancel ? !!note.trim() : checked)) onConfirm(note.trim()) }
  return <ReturnDialog title={cancel ? 'Hủy đơn hàng' : 'Xác nhận đã giao hàng'} busy={busy} onClose={onClose}>
    <form onSubmit={submit}><p className="mt-4 text-sm"><strong>{order.orderNumber}</strong> · {orderMoney(order.totalAmount)}</p>
      <p className="mt-3 text-sm leading-6 text-muted">{cancel ? `Hủy đơn sẽ giải phóng hàng đang giữ và hoàn lượt dùng mã ưu đãi.${order.paymentStatus === 'PAID' ? ' Đơn đã thanh toán cần được hoàn tiền thủ công; hệ thống không tự chuyển tiền.' : ''}` : `Chỉ xác nhận khi khách đã nhận hàng.${order.paymentMethod === 'COD' ? ` Đồng thời xác nhận đã thu đủ ${orderMoney(order.totalAmount)} tiền COD.` : ''} Hệ thống sẽ tiêu thụ tồn kho đang giữ.`}</p>
      <label className="field"><span>{cancel ? 'Lý do hủy (bắt buộc)' : 'Ghi chú cập nhật (khách có thể xem)'}</span><textarea value={note} onChange={event => setNote(event.target.value)} maxLength={1000} rows={3} required={cancel} disabled={busy} /></label>
      {!cancel && <label className="mt-3 flex items-start gap-3 text-sm"><input type="checkbox" className="mt-1" checked={checked} disabled={busy} onChange={event => setChecked(event.target.checked)} /><span>{order.paymentMethod === 'COD' ? 'Khách đã nhận hàng và đã thanh toán đủ tiền COD.' : 'Khách đã nhận đủ hàng.'}</span></label>}
      {error && <p className="notice error" role="alert">{error}</p>}
      <div className="mt-5 flex justify-end gap-3"><button type="button" disabled={busy} onClick={onClose} className="rounded-md border border-line px-4 py-3 text-sm">Quay lại</button><button type="submit" disabled={busy || (cancel ? !note.trim() : !checked)} className={`rounded-md px-4 py-3 text-sm font-bold text-white disabled:opacity-50 ${cancel ? 'bg-accent' : 'bg-primary'}`}>{busy ? 'Đang cập nhật…' : actionLabels[next]}</button></div>
    </form>
  </ReturnDialog>
}
