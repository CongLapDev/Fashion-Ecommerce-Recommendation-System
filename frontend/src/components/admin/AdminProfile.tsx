import { useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useAdminProfile } from '../../hooks/useAdminProfile'
import { AdminIcon } from './AdminIcon'

function Avatar({ url, initial }: { url?: string | null; initial: string }) {
  const [failed, setFailed] = useState(false)
  return <span className="admin-avatar" aria-hidden="true">
    {url && !failed ? <img src={url} alt="" onError={() => setFailed(true)} /> : initial}
  </span>
}

export function AdminProfile() {
  const { profile, error, retry } = useAdminProfile()
  const name = profile?.fullName?.trim() || profile?.username?.trim() || profile?.email || 'Tài khoản quản trị'
  const initial = profile ? Array.from(name)[0].toLocaleUpperCase('vi') : 'A'
  const [open, setOpen] = useState(false)
  const root = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const location = useLocation()

  useEffect(() => { setOpen(false) }, [location.key])
  useEffect(() => {
    if (!open) return
    function outside(event: PointerEvent) {
      if (!root.current?.contains(event.target as Node)) setOpen(false)
    }
    function escape(event: KeyboardEvent) {
      if (event.key === 'Escape') { setOpen(false); trigger.current?.focus() }
    }
    function focusOutside(event: FocusEvent) {
      if (!root.current?.contains(event.target as Node)) setOpen(false)
    }
    document.addEventListener('pointerdown', outside)
    document.addEventListener('keydown', escape)
    document.addEventListener('focusin', focusOutside)
    return () => {
      document.removeEventListener('pointerdown', outside)
      document.removeEventListener('keydown', escape)
      document.removeEventListener('focusin', focusOutside)
    }
  }, [open])

  return <div ref={root} className="admin-profile">
    <button type="button" ref={trigger} className="admin-profile-trigger" aria-label={`Tài khoản: ${name}`}
      aria-expanded={open} aria-controls="admin-profile-panel" onClick={() => setOpen(value => !value)}>
      <Avatar key={profile?.avatarUrl ?? ''} url={profile?.avatarUrl} initial={initial} />
      <span className="admin-profile-copy"><span className="admin-profile-name">{name}</span><span className="admin-role">Quản trị viên</span></span>
      <AdminIcon name="chevron" />
    </button>
    {open && <div id="admin-profile-panel" className="admin-profile-panel" aria-label="Thông tin tài khoản quản trị">
      <p className="admin-profile-name">{name}</p>
      {profile?.email && <p className="admin-profile-email">{profile.email}</p>}
      <span className="admin-role">Quản trị viên</span>
      {error && <p role="status" className="mt-3 text-sm text-muted">Chưa tải được hồ sơ. <button type="button" className="text-primary underline" onClick={retry}>Thử lại hồ sơ</button></p>}
      <Link to="/account/profile" className="admin-profile-link" onClick={() => setOpen(false)}><AdminIcon name="profile" />Hồ sơ cá nhân</Link>
    </div>}
  </div>
}
