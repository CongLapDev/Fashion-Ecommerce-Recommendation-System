import { useEffect, useRef, type ReactNode } from 'react'

export function ReturnDialog({ title, busy, onClose, children }: {
  title: string; busy: boolean; onClose: () => void; children: ReactNode
}) {
  const ref = useRef<HTMLDivElement>(null)
  const close = useRef(onClose)
  const isBusy = useRef(busy)
  useEffect(() => { close.current = onClose; isBusy.current = busy }, [onClose, busy])
  useEffect(() => {
    const previous = document.activeElement as HTMLElement | null
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    ref.current?.querySelector<HTMLElement>('textarea, button')?.focus()
    function keydown(event: KeyboardEvent) {
      if (event.key === 'Escape') { event.preventDefault(); if (!isBusy.current) close.current(); return }
      if (event.key !== 'Tab') return
      const items = ref.current?.querySelectorAll<HTMLElement>('button:not(:disabled), input:not(:disabled), select:not(:disabled), textarea:not(:disabled), [href], [tabindex="0"]')
      if (!items?.length) { event.preventDefault(); ref.current?.focus(); return }
      const first = items[0], last = items[items.length - 1]
      if (event.shiftKey && (document.activeElement === first || document.activeElement === ref.current)) { event.preventDefault(); last.focus() }
      else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus() }
    }
    document.addEventListener('keydown', keydown)
    return () => {
      document.body.style.overflow = previousOverflow
      document.removeEventListener('keydown', keydown)
      if (previous?.isConnected) previous.focus()
    }
  }, [])
  return <div className="fixed inset-0 z-50 flex items-center justify-center bg-ink/60 p-4" role="presentation">
    <div ref={ref} role="dialog" aria-modal="true" aria-labelledby="return-dialog-title" aria-busy={busy}
      tabIndex={-1} className="max-h-[90dvh] w-full max-w-lg overflow-y-auto rounded-lg border border-line bg-canvas p-6 text-ink shadow-xl">
      <h2 id="return-dialog-title" className="text-2xl font-bold">{title}</h2>
      {children}
    </div>
  </div>
}
