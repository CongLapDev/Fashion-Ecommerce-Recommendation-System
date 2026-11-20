import { useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from 'react'
import { createPortal } from 'react-dom'

export function RecommendationMetricsHelp({ title, children }: { title: string; children: ReactNode }) {
  const [open, setOpen] = useState(false)
  const [position, setPosition] = useState({ top: 0, left: 0 })
  const button = useRef<HTMLButtonElement>(null)
  const panel = useRef<HTMLDivElement>(null)
  const id = useId()

  useLayoutEffect(() => {
    if (!open) return
    function place() {
      if (!button.current || !panel.current) return
      const rect = button.current.getBoundingClientRect()
      const box = panel.current.getBoundingClientRect()
      const left = Math.max(16, Math.min(rect.left, window.innerWidth - box.width - 16))
      const below = rect.bottom + 8
      const top = below + box.height <= window.innerHeight - 16 ? below : Math.max(16, rect.top - box.height - 8)
      setPosition({ top, left })
    }
    place()
    window.addEventListener('resize', place)
    window.addEventListener('scroll', place, true)
    return () => {
      window.removeEventListener('resize', place)
      window.removeEventListener('scroll', place, true)
    }
  }, [open])

  useEffect(() => {
    if (!open) return
    function outside(event: Event) {
      if (event.target instanceof Node && !button.current?.contains(event.target) && !panel.current?.contains(event.target)) setOpen(false)
    }
    function escape(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault()
        setOpen(false)
        button.current?.focus()
      }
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

  return <>
    <button ref={button} type="button" aria-label={`Giải thích: ${title}`} aria-expanded={open} aria-controls={open ? id : undefined}
      className="inline-flex size-8 shrink-0 items-center justify-center rounded-full text-muted hover:bg-panel hover:text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
      onClick={() => setOpen(value => !value)}>
      <span aria-hidden="true" className="inline-flex size-4 items-center justify-center rounded-full border border-current text-[11px] font-bold leading-none">?</span>
    </button>
    {open && createPortal(<div ref={panel} id={id} role="region" aria-label={`Giải thích: ${title}`}
      className="fixed z-50 max-h-[calc(100dvh-2rem)] w-[min(24rem,calc(100vw-2rem))] overflow-y-auto rounded-lg border border-line bg-white p-4 text-sm leading-6 text-ink shadow-lg"
      style={position}>
      <div className="mb-2 flex items-center justify-between gap-3"><p className="font-semibold">{title}</p>
        <button type="button" aria-label="Đóng giải thích" className="inline-flex size-8 shrink-0 items-center justify-center rounded-full text-xl text-muted hover:bg-panel focus-visible:outline-2 focus-visible:outline-primary"
          onClick={() => { setOpen(false); button.current?.focus() }}>×</button>
      </div>
      <div className="space-y-3 text-muted">{children}</div>
    </div>, document.body)}
  </>
}
