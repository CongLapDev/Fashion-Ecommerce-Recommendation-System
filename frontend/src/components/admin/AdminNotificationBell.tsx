import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import type { AdminNotifications } from '../../hooks/useAdminNotifications'
import type { AdminNotification } from '../../types/adminNotification'
import { notificationTarget, notificationTime } from '../../utils/adminNotifications'
import { AdminIcon, type AdminIconName } from './AdminIcon'

const icons: Record<AdminNotification['type'], AdminIconName> = {
  ORDER_NEEDS_ACTION: 'orders', RETURN_REQUESTED: 'returns', REVIEW_PENDING: 'reviews', LOW_STOCK_ALERT: 'inventory',
}

export function AdminNotificationBell({ data }: { data: AdminNotifications }) {
  const [open, setOpen] = useState(false)
  const root = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const navigate = useNavigate()
  const location = useLocation()
  useEffect(() => { setOpen(false) }, [location.key])
  useEffect(() => {
    if (!open) return
    function outside(event: PointerEvent | FocusEvent) { if (!root.current?.contains(event.target as Node)) setOpen(false) }
    function escape(event: KeyboardEvent) {
      if (event.key === 'Escape') { setOpen(false); trigger.current?.focus() }
    }
    document.addEventListener('pointerdown', outside)
    document.addEventListener('focusin', outside)
    document.addEventListener('keydown', escape)
    return () => {
      document.removeEventListener('pointerdown', outside)
      document.removeEventListener('focusin', outside)
      document.removeEventListener('keydown', escape)
    }
  }, [open])

  async function visit(notification: AdminNotification) {
    if (!await data.markRead(notification.id)) return
    const target = notificationTarget(notification)
    setOpen(false)
    if (target) navigate(target)
  }

  return <div ref={root} className="admin-notifications">
    <button type="button" ref={trigger} className="admin-icon-button admin-notification-trigger"
      aria-label={data.unreadCount === null ? 'Thông báo, chưa tải số chưa đọc' : `Thông báo, ${data.unreadCount} chưa đọc`}
      aria-expanded={open} aria-controls="admin-notification-panel" onClick={() => setOpen(value => !value)}>
      <AdminIcon name="bell" />
      {!!data.unreadCount && <span className="admin-notification-badge" aria-hidden="true">{data.unreadCount > 99 ? '99+' : data.unreadCount}</span>}
    </button>
    {open && <section id="admin-notification-panel" className="admin-notification-panel" aria-label="Thông báo quản trị">
      <header className="admin-notification-header"><div><h2>Thông báo</h2><p>{data.unreadCount === null ? 'Đang tải số chưa đọc…' : `${data.unreadCount} chưa đọc`}</p></div>
        <button type="button" disabled={data.busy || !data.unreadCount} onClick={() => void data.markAllRead()}>Đánh dấu tất cả đã đọc</button></header>
      <div className="admin-notification-filters" role="group" aria-label="Lọc thông báo">
        <button type="button" aria-pressed={!data.unreadOnly} onClick={() => data.filter(false)}>Tất cả</button>
        <button type="button" aria-pressed={data.unreadOnly} onClick={() => data.filter(true)}>Chưa đọc</button>
      </div>
      {data.connection !== 'connected' && <p className="admin-notification-status" role="status">{data.connection === 'forbidden'
        ? 'Không có quyền nhận thông báo.' : data.connection === 'offline' ? 'Mất kết nối mạng. Sẽ tự kết nối lại.'
          : data.connection === 'reconnecting' ? 'Đang kết nối lại thông báo…' : 'Đang kết nối thông báo…'}</p>}
      {(data.error || data.actionError) && <div className="admin-notification-error" role="alert"><p>{data.error || data.actionError}</p>
        <button type="button" disabled={data.loading} onClick={() => void data.refresh()}>Thử lại</button></div>}
      <div className="admin-notification-list" aria-busy={data.loading}>
        {data.loading && !data.items.length ? <p className="admin-notification-empty" role="status">Đang tải thông báo…</p>
          : !data.items.length && !data.error ? <p className="admin-notification-empty">Không có thông báo mới</p>
            : data.items.map(item => <button type="button" key={item.id} className={`admin-notification-item${item.isRead ? '' : ' unread'}`}
              disabled={data.busy} onClick={() => void visit(item)}>
              <span className="admin-notification-type"><AdminIcon name={icons[item.type] ?? 'bell'} /></span>
              <span className="admin-notification-copy"><span className="admin-notification-title">{item.title}</span>
                {item.content && <span className="admin-notification-content">{item.content}</span>}
                <time dateTime={item.createdAt} title={new Date(item.createdAt).toLocaleString('vi-VN')}>{notificationTime(item.createdAt)}</time></span>
              {!item.isRead && <span className="admin-unread-dot" aria-label="Chưa đọc" />}
            </button>)}
      </div>
      {data.hasMore && <button type="button" className="admin-notification-more" disabled={data.loading} onClick={data.loadMore}>{data.loading ? 'Đang tải…' : 'Tải thêm'}</button>}
    </section>}
  </div>
}
