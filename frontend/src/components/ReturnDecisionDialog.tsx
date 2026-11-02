import { useState, type FormEvent } from 'react'
import { ReturnDialog } from './ReturnDialog'

export function ReturnDecisionDialog({ action, busy, error, onClose, onSubmit }: {
  action: 'approve' | 'reject'; busy: boolean; error: string
  onClose: () => void; onSubmit: (note: string) => void
}) {
  const [note, setNote] = useState('')
  const approve = action === 'approve'
  function submit(event: FormEvent) {
    event.preventDefault()
    if (busy || (!approve && !note.trim()) || note.length > 1000) return
    onSubmit(note.trim())
  }
  return <ReturnDialog title={approve ? 'Chấp nhận hoàn hàng' : 'Từ chối hoàn hàng'} busy={busy} onClose={onClose}>
    <form onSubmit={submit}>
      <p className="mt-4 text-sm leading-6 text-muted">{approve
        ? 'Xác nhận đã nhận đủ hàng và kiểm tra đạt điều kiện nhập lại kho. Tồn kho và lượt sử dụng mã ưu đãi sẽ được hoàn lại.'
        : 'Lý do từ chối sẽ hiển thị cho khách hàng. Đơn hàng, tồn kho và lượt sử dụng ưu đãi sẽ được giữ nguyên.'}</p>
      {approve && <p className="mt-3 text-sm font-semibold">Chấp nhận hoàn hàng không xác nhận việc chuyển tiền.</p>}
      <label className="field"><span>{approve ? 'Ghi chú xử lý (khách hàng có thể xem, không bắt buộc)' : 'Lý do từ chối (bắt buộc)'}</span>
        <textarea rows={4} required={!approve} maxLength={1000} value={note} disabled={busy}
          onChange={event => setNote(event.target.value)} /></label>
      <p className="text-right text-xs text-muted">{note.length}/1000 ký tự</p>
      {error && <p className="notice error" role="alert">{error}</p>}
      <div className="mt-5 flex flex-wrap justify-end gap-3">
        <button type="button" disabled={busy} className="rounded-md border border-line px-5 py-3 disabled:opacity-60" onClick={onClose}>Đóng</button>
        <button type="submit" disabled={busy || (!approve && !note.trim())}
          className={`rounded-md px-5 py-3 font-bold text-white disabled:opacity-60 ${approve ? 'bg-primary hover:bg-primary-dark' : 'bg-accent hover:bg-burgundy'}`}>
          {busy ? 'Đang xử lý…' : approve ? 'Xác nhận chấp nhận hoàn' : 'Xác nhận từ chối'}</button>
      </div>
    </form>
  </ReturnDialog>
}
