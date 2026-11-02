import { useCallback, useEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router-dom'

const desktopQuery = '(min-width: 1024px)'

export function useAdminDrawer() {
  const [desktop, setDesktop] = useState(() => window.matchMedia?.(desktopQuery).matches ?? true)
  const [open, setOpen] = useState(false)
  const sidebar = useRef<HTMLElement>(null)
  const workspace = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const location = useLocation()
  const close = useCallback(() => setOpen(false), [])

  useEffect(() => {
    const media = window.matchMedia?.(desktopQuery)
    if (!media) return
    function changed(event: MediaQueryListEvent) { setDesktop(event.matches); setOpen(false) }
    media.addEventListener('change', changed)
    return () => media.removeEventListener('change', changed)
  }, [])

  useEffect(() => { close() }, [location.key, close])

  useEffect(() => {
    if (sidebar.current) sidebar.current.inert = !desktop && !open
  }, [desktop, open])

  useEffect(() => {
    if (!open || desktop) return
    const panel = sidebar.current
    const background = workspace.current
    const opener = trigger.current
    if (!panel || !background) return
    const overflow = document.body.style.overflow
    const previousInert = background.inert
    document.body.style.overflow = 'hidden'
    background.inert = true
    const focusable = () => [...panel.querySelectorAll<HTMLElement>('a[href], button:not(:disabled), [tabindex="0"]')]
    ;(focusable()[0] ?? panel).focus()

    function keydown(event: KeyboardEvent) {
      if (event.key === 'Escape') { event.preventDefault(); close(); return }
      if (event.key !== 'Tab') return
      const items = focusable(), first = items[0], last = items[items.length - 1]
      if (!first) { event.preventDefault(); panel!.focus(); return }
      if (event.shiftKey && (document.activeElement === first || document.activeElement === panel)) {
        event.preventDefault(); last.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault(); first.focus()
      }
    }
    document.addEventListener('keydown', keydown)
    return () => {
      document.removeEventListener('keydown', keydown)
      document.body.style.overflow = overflow
      background.inert = previousInert
      opener?.focus()
    }
  }, [open, desktop, close])

  return { desktop, open, setOpen, close, sidebar, workspace, trigger }
}
