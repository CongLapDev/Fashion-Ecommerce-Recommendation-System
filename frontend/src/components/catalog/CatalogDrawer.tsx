import { useEffect, useRef, type ReactNode } from 'react'

export function CatalogDrawer({ title, busy, onClose, children }: { title: string; busy: boolean; onClose: () => void; children: ReactNode }) {
  const panel = useRef<HTMLDivElement>(null)
  const controls = useRef({ busy, onClose })
  useEffect(() => { controls.current = { busy, onClose } }, [busy, onClose])
  useEffect(() => {
    const previous = document.activeElement as HTMLElement | null, overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'; panel.current?.focus()
    function keydown(event: KeyboardEvent) {
      if (event.key === 'Escape') { event.preventDefault(); if (!controls.current.busy) controls.current.onClose() }
      if (event.key !== 'Tab') return
      const nodes = panel.current?.querySelectorAll<HTMLElement>('button:not(:disabled), input:not(:disabled), textarea:not(:disabled), select:not(:disabled), a[href]')
      if (!nodes?.length) { event.preventDefault(); return }
      const first = nodes[0], last = nodes[nodes.length - 1]
      if (event.shiftKey && (document.activeElement === first || document.activeElement === panel.current)) { event.preventDefault(); last.focus() }
      else if (!event.shiftKey && (document.activeElement === last || document.activeElement === panel.current)) { event.preventDefault(); first.focus() }
    }
    document.addEventListener('keydown', keydown)
    return () => { document.body.style.overflow = overflow; document.removeEventListener('keydown', keydown); if (previous?.isConnected) previous.focus() }
  }, [])
  return <div className="fixed inset-0 z-50 flex justify-end bg-ink/40" onMouseDown={event => { if (event.target === event.currentTarget && !busy) onClose() }}>
    <div ref={panel} role="dialog" aria-modal="true" aria-labelledby="catalog-drawer-title" tabIndex={-1}
      className="catalog-drawer h-dvh w-full max-w-lg overflow-y-auto border-l border-line bg-canvas p-5 shadow-xl sm:p-7">
      <header className="mb-5 flex items-center justify-between gap-3"><h3 id="catalog-drawer-title" className="text-xl font-bold">{title}</h3>
        <button type="button" disabled={busy} onClick={onClose} className="rounded-md border border-line px-3 py-2">Đóng</button></header>{children}
    </div>
  </div>
}
