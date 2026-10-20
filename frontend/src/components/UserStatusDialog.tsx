import { useState, type FormEvent } from 'react'
import { ReturnDialog } from './ReturnDialog'

export function UserStatusDialog({ banned, busy, error, onClose, onSubmit }: {
  banned: boolean; busy: boolean; error: string; onClose: () => void; onSubmit: (reason: string) => void
}) {
  const [reason, setReason] = useState('')
  function submit(event: FormEvent) { event.preventDefault(); if (!busy && reason.trim()) onSubmit(reason.trim()) }
  return <ReturnDialog title={banned ? 'Mở khóa tài khoản' : 'Khóa tài khoản'} busy={busy} onClose={onClose}>
    <form onSubmit={submit}>
      <p className="mt-4 text-sm text-muted">{banned ? 'Phục hồi trạng thái trước khi khóa, giữ nguyên tình trạng xác minh email. Các phiên cũ không được khôi phục.' : 'Người dùng sẽ mất quyền truy cập ngay khi quyết định được lưu. Toàn bộ refresh token sẽ bị thu hồi.'}</p>
      <label className="field"><span>Lý do (bắt buộc)</span><textarea required rows={4} maxLength={1000} value={reason} disabled={busy} onChange={event => setReason(event.target.value)} /></label>
      {error && <p role="alert" className="notice error">{error}</p>}
      <div className="mt-5 flex justify-end gap-3">
        <button type="button" className="rounded-md border border-line px-4 py-2 disabled:opacity-50" disabled={busy} onClick={onClose}>Đóng</button>
        <button type="submit" className="rounded-md bg-primary px-4 py-2 font-bold text-white disabled:opacity-50" disabled={busy || !reason.trim()}>{busy ? 'Đang lưu…' : 'Xác nhận'}</button>
      </div>
    </form>
  </ReturnDialog>
}
