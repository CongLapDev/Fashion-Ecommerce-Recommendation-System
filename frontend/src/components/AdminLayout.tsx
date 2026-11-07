import { Suspense, useState, type ReactNode } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/auth-context'
import { BrandLogo } from './BrandLogo'
import { useAdminNotifications } from '../hooks/useAdminNotifications'
import type { AdminNotificationType } from '../types/adminNotification'
import { useAdminDrawer } from '../hooks/useAdminDrawer'
import { getErrorMessage } from '../utils/errors.js'
import { AdminIcon, type AdminIconName } from './admin/AdminIcon'
import { AdminProfile } from './admin/AdminProfile'
import { AdminNotificationBell } from './admin/AdminNotificationBell'
import { AdminSearch } from './admin/AdminSearch'

const groups: { label: string; links: { to: string; label: string; icon: AdminIconName; notificationType?: AdminNotificationType }[] }[] = [
  { label: 'Điều hành', links: [
    { to: '/admin', label: 'Tổng quan', icon: 'dashboard' },
    { to: '/admin/recommendations', label: 'Hiệu quả gợi ý', icon: 'chart' },
    { to: '/admin/users', label: 'Người dùng', icon: 'users' },
  ] },
  { label: 'Danh mục', links: [
    { to: '/admin/inventory', label: 'Tồn kho', icon: 'inventory', notificationType: 'LOW_STOCK_ALERT' },
    { to: '/admin/catalog', label: 'Sản phẩm', icon: 'product' },
  ] },
  { label: 'Thương mại', links: [
    { to: '/admin/orders', label: 'Đơn hàng', icon: 'orders', notificationType: 'ORDER_NEEDS_ACTION' },
    { to: '/admin/returns', label: 'Yêu cầu hoàn hàng', icon: 'returns', notificationType: 'RETURN_REQUESTED' },
    { to: '/admin/coupons', label: 'Mã giảm giá', icon: 'coupon' },
    { to: '/admin/reviews', label: 'Đánh giá', icon: 'reviews', notificationType: 'REVIEW_PENDING' },
  ] },
]

/** A persistent route layout shares one notification stream across the bell and sidebar. */
export function AdminLayout({ children }: { children?: ReactNode }) {
  const auth = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const notifications = useAdminNotifications()
  const drawer = useAdminDrawer()
  const [loggingOut, setLoggingOut] = useState(false)
  const [logoutError, setLogoutError] = useState('')

  async function logout() {
    if (loggingOut) return
    setLoggingOut(true); setLogoutError('')
    try {
      await auth.logout()
      drawer.close()
      navigate('/login', { replace: true })
    } catch (cause) {
      setLogoutError(getErrorMessage(cause))
    } finally { setLoggingOut(false) }
  }

  return <div className="admin-layout">
    <a href="#admin-content" className="admin-skip-link">Đến nội dung chính</a>
    {!drawer.desktop && drawer.open && <button type="button" tabIndex={-1} className="admin-backdrop" aria-label="Đóng menu quản trị" onClick={drawer.close} />}
    <aside id="admin-sidebar" ref={drawer.sidebar} className={`admin-sidebar${drawer.open ? ' is-open' : ''}`}
      role={!drawer.desktop && drawer.open ? 'dialog' : undefined}
      aria-modal={!drawer.desktop && drawer.open ? true : undefined}
      aria-hidden={!drawer.desktop && !drawer.open ? true : undefined}
      aria-label="Menu quản trị" tabIndex={-1}>
      <div className="admin-brand-row">
        <Link className="admin-wordmark" to="/admin" onClick={drawer.close}><BrandLogo subtitle="Quản trị hệ thống" /></Link>
        <button type="button" className="admin-icon-button admin-sidebar-close" aria-label="Đóng menu" onClick={drawer.close}><AdminIcon name="close" /></button>
      </div>
      <nav className="admin-navigation" aria-label="Quản trị">
        {groups.map((group, index) => <div key={group.label} className="admin-nav-group" role="group" aria-labelledby={`admin-nav-group-${index}`}>
          <p id={`admin-nav-group-${index}`} className="admin-nav-label">{group.label}</p>
          {group.links.map(link => <NavLink key={link.to} to={link.to} end={link.to === '/admin'} onClick={drawer.close}
            className={({ isActive }) => `admin-nav-link${isActive ? ' active' : ''}`}>
            <AdminIcon name={link.icon} /><span>{link.label}</span>
            {link.notificationType && notifications.unreadByType[link.notificationType] > 0 && <span
              key={notifications.unreadByType[link.notificationType]}
              className={`admin-menu-badge admin-menu-badge-${link.icon}`}
              aria-label={`${notifications.unreadByType[link.notificationType]} thông báo chưa đọc`}>
              {notifications.unreadByType[link.notificationType] > 99 ? '99+' : notifications.unreadByType[link.notificationType]}
            </span>}
          </NavLink>)}
        </div>)}
      </nav>
      <footer className="admin-sidebar-footer">
        <Link to="/" className="admin-footer-link" onClick={drawer.close}><AdminIcon name="store" />Xem cửa hàng</Link>
        <button type="button" className="admin-footer-link" disabled={loggingOut} onClick={() => void logout()}>
          <AdminIcon name="logout" />{loggingOut ? 'Đang đăng xuất…' : 'Đăng xuất'}
        </button>
        {logoutError && <p role="alert" className="text-xs text-white">{logoutError}</p>}
      </footer>
    </aside>

    <div ref={drawer.workspace} className="admin-workspace">
      <header className="admin-topbar">
        <button type="button" ref={drawer.trigger} className="admin-icon-button admin-menu-trigger" aria-label="Mở menu quản trị"
          aria-controls="admin-sidebar" aria-expanded={drawer.open} onClick={() => drawer.setOpen(true)}><AdminIcon name="menu" /></button>
        <AdminSearch />
        <div className="admin-topbar-actions">
          <AdminNotificationBell data={notifications} />
          <AdminProfile />
        </div>
      </header>
      <div id="admin-content" tabIndex={-1} className="admin-main">
        <Suspense key={location.pathname} fallback={<div role="status" className="mx-auto max-w-7xl p-6 sm:p-8">
          <p className="flex items-center gap-3 text-sm text-muted"><span aria-hidden="true" className="h-4 w-4 animate-spin rounded-full border-2 border-line border-t-primary motion-reduce:animate-none" />Đang tải trang quản trị…</p>
        </div>}>{children ?? <Outlet />}</Suspense>
      </div>
    </div>
  </div>
}
