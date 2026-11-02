import { useEffect, useLayoutEffect, useRef, useState, type KeyboardEvent } from 'react'
import { createPortal } from 'react-dom'
import { useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../../auth/auth-context'
import { useAdminSearch } from '../../hooks/useAdminSearch'
import type { AdminSearchItem, AdminSearchKind } from '../../types/adminSearch'
import { AdminIcon } from './AdminIcon'

const labels: Record<AdminSearchKind, string> = { products: 'Sản phẩm', orders: 'Đơn hàng', users: 'Người dùng' }
const kinds: AdminSearchKind[] = ['products', 'orders', 'users']

function ResultImage({ item }: { item: AdminSearchItem }) {
  const [failed, setFailed] = useState(false)
  return <span className={`admin-search-image${item.kind === 'users' ? ' avatar' : ''}`} aria-hidden="true">
    {item.image && !failed ? <img src={item.image} alt="" onError={() => setFailed(true)} />
      : <AdminIcon name={item.kind === 'products' ? 'product' : item.kind === 'orders' ? 'orders' : 'users'} />}
  </span>
}

export function AdminSearch() {
  const [open, setOpen] = useState(false), [query, setQuery] = useState(''), [active, setActive] = useState<string | null>(null)
  const trigger = useRef<HTMLButtonElement>(null), dialog = useRef<HTMLDialogElement>(null), input = useRef<HTMLInputElement>(null)
  const { groups, items, loading, retry } = useAdminSearch(query, open)
  const navigate = useNavigate(), location = useLocation(), auth = useAuth()
  const selected = items.findIndex(item => item.key === active)
  function show(seed = '') { setQuery(seed); setActive(null); setOpen(true) }
  useLayoutEffect(() => { setOpen(false) }, [location.key, auth.userId, auth.authenticated])
  useEffect(() => {
    function shortcut(event: globalThis.KeyboardEvent) {
      if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 'k' || event.altKey) return
      const other = document.querySelector('[aria-modal="true"]')
      if (other && other !== dialog.current) return
      event.preventDefault()
      if (open) input.current?.focus()
      else { setQuery(''); setActive(null); setOpen(true) }
    }
    document.addEventListener('keydown', shortcut)
    return () => document.removeEventListener('keydown', shortcut)
  }, [open])
  useEffect(() => {
    if (!open || !dialog.current) return
    const modal = dialog.current, opener = document.activeElement as HTMLElement | null, fallback = trigger.current
    const overflow = document.body.style.overflow
    modal.showModal(); document.body.style.overflow = 'hidden'; input.current?.focus()
    return () => { modal.close(); document.body.style.overflow = overflow; (opener?.isConnected && opener !== document.body ? opener : fallback)?.focus() }
  }, [open])
  useEffect(() => { if (selected >= 0) document.getElementById(`admin-search-${items[selected]?.key}`)?.scrollIntoView?.({ block: 'nearest' }) }, [selected, items])
  function choose(item: AdminSearchItem) { setOpen(false); navigate(item.href) }
  function keys(event: KeyboardEvent<HTMLInputElement>) {
    if (event.nativeEvent.isComposing) return
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      if (items.length) setActive(items[event.key === 'ArrowDown' ? (selected + 1) % items.length : (selected <= 0 ? items.length - 1 : selected - 1)].key)
    } else if (event.key === 'Enter' && selected >= 0) { event.preventDefault(); choose(items[selected]) }
  }
  const noResults = query.trim() && !loading && !items.length && kinds.every(kind => !groups[kind].error)
  return <>
    <button type="button" ref={trigger} className="admin-search-slot admin-search-trigger" aria-label="Tìm kiếm quản trị" aria-haspopup="dialog" aria-keyshortcuts="Control+k Meta+k"
      onClick={() => show()} onKeyDown={event => { if (event.key.length === 1 && !event.ctrlKey && !event.metaKey && !event.altKey && event.key !== ' ') { event.preventDefault(); show(event.key) } }}>
      <AdminIcon name="search" /><span>Tìm sản phẩm, đơn hàng, người dùng…</span><kbd>Ctrl K</kbd>
    </button>
    {open && createPortal(<dialog ref={dialog} className="admin-search-dialog" aria-labelledby="admin-search-title" aria-modal="true"
      onCancel={event => { event.preventDefault(); setOpen(false) }} onClick={event => { if (event.target === event.currentTarget) setOpen(false) }}
      onKeyDown={event => { if (event.key === 'Escape') { event.preventDefault(); setOpen(false) } }}>
      <header className="admin-search-heading"><div><h2 id="admin-search-title">Tìm kiếm quản trị</h2><p>Sản phẩm, đơn hàng và người dùng</p></div>
        <button type="button" className="admin-icon-button" aria-label="Đóng tìm kiếm" onClick={() => setOpen(false)}><AdminIcon name="close" /></button></header>
      <div className="admin-search-field"><AdminIcon name="search" /><input ref={input} type="text" role="combobox" aria-label="Từ khóa tìm kiếm quản trị"
        aria-autocomplete="list" aria-expanded="true" aria-controls="admin-search-results" aria-activedescendant={selected >= 0 ? `admin-search-${items[selected].key}` : undefined}
        placeholder="Tên sản phẩm, SKU, mã đơn, email…" maxLength={100} value={query} onChange={event => { setQuery(event.target.value); setActive(null) }} onKeyDown={keys} autoComplete="off" /></div>
      <p className="admin-search-help" role="status">{!!query.trim() && loading && <span className="admin-search-spinner" aria-hidden="true" />}{!query.trim() ? 'Nhập từ khóa để bắt đầu tìm kiếm.' : loading ? 'Đang tìm kiếm…' : noResults ? 'Không tìm thấy sản phẩm, đơn hàng hoặc người dùng nào' : `${items.length} kết quả. Dùng phím ↑ ↓ và Enter để chọn.`}</p>
      {kinds.filter(kind => groups[kind].error).map(kind => <div key={kind} className="admin-search-error" role="alert"><p>{labels[kind]}: {groups[kind].error}</p><button type="button" onClick={() => retry(kind)}>Thử lại {labels[kind].toLowerCase()}</button></div>)}
      <div id="admin-search-results" className="admin-search-results" role="listbox" aria-label="Kết quả tìm kiếm">
        {!!query.trim() && kinds.map(kind => <div key={kind} role="group" aria-labelledby={`admin-search-label-${kind}`}>
          <h3 id={`admin-search-label-${kind}`}>{labels[kind]}</h3>
          {!groups[kind].loading && !groups[kind].error && !groups[kind].items.length && <p className="admin-search-empty">Không có kết quả trong nhóm này.</p>}
          {groups[kind].items.map(item => {
            const index = items.indexOf(item)
            return <button type="button" role="option" key={item.key} id={`admin-search-${item.key}`} aria-selected={selected === index} tabIndex={-1}
              className="admin-search-result" onMouseEnter={() => setActive(item.key)} onClick={() => choose(item)}>
              <ResultImage key={`${item.key}-${item.image}`} item={item} /><span className="admin-search-result-copy"><strong>{item.title}</strong><span>{item.detail}</span><small>{item.meta}</small></span>
            </button>
          })}
        </div>)}
      </div>
      <footer className="admin-search-footer">Esc để đóng · Tối đa 5 kết quả mỗi nhóm</footer>
    </dialog>, document.body)}
  </>
}
