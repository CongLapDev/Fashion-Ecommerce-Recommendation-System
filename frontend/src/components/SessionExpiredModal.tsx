import { useEffect, useRef } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'

interface SessionExpiredModalProps {
  open: boolean
  onClose: () => void
}

export function SessionExpiredModal({ open, onClose }: SessionExpiredModalProps) {
  const navigate = useNavigate()
  const location = useLocation()
  const primaryButtonRef = useRef<HTMLButtonElement>(null)
  const dialogRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const prevActive = document.activeElement as HTMLElement | null
    primaryButtonRef.current?.focus()

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault()
        onClose()
        navigate('/')
        return
      }

      if (event.key === 'Tab' && dialogRef.current) {
        const focusable = dialogRef.current.querySelectorAll<HTMLElement>(
          'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])'
        )
        if (focusable.length === 0) return
        const first = focusable[0]
        const last = focusable[focusable.length - 1]

        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault()
          last.focus()
        } else if (!event.shiftKey && document.activeElement === last) {
          event.preventDefault()
          first.focus()
        }
      }
    }

    window.addEventListener('keydown', handleKeyDown)
    return () => {
      window.removeEventListener('keydown', handleKeyDown)
      prevActive?.focus?.()
    }
  }, [open, onClose, navigate])

  if (!open) return null

  function handleLoginAgain() {
    onClose()
    const returnTo = `${location.pathname}${location.search}${location.hash}`
    navigate('/login', {
      state: {
        from: location,
        returnTo,
        message: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
      },
    })
  }

  function handleGoHome() {
    onClose()
    navigate('/')
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs"
      role="presentation"
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby="session-expired-title"
        aria-describedby="session-expired-desc"
        className="w-full max-w-md bg-canvas border border-line rounded-lg p-6 shadow-2xl space-y-4"
      >
        <div className="flex items-start gap-3">
          <div className="size-10 rounded-full bg-accent/10 text-accent flex items-center justify-center shrink-0">
            <svg
              className="size-5"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
          </div>
          <div>
            <h2 id="session-expired-title" className="text-xl font-bold text-ink">
              Phiên đăng nhập đã hết hạn
            </h2>
            <p id="session-expired-desc" className="mt-1 text-sm text-muted leading-relaxed">
              Vui lòng đăng nhập lại để tiếp tục.
            </p>
          </div>
        </div>

        <div className="pt-2 flex flex-col-reverse sm:flex-row sm:justify-end gap-2.5">
          <button
            type="button"
            onClick={handleGoHome}
            className="w-full sm:w-auto px-4 py-2.5 text-xs font-bold uppercase tracking-wider text-muted hover:text-ink border border-line bg-white rounded transition-colors"
          >
            Về trang chủ
          </button>
          <button
            ref={primaryButtonRef}
            type="button"
            onClick={handleLoginAgain}
            className="w-full sm:w-auto px-5 py-2.5 text-xs font-bold uppercase tracking-wider text-white bg-primary hover:bg-primary-dark rounded transition-colors"
          >
            Đăng nhập lại
          </button>
        </div>
      </div>
    </div>
  )
}
