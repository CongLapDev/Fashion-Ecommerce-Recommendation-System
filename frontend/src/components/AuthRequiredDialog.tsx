import { useEffect, useRef } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'

export interface AuthRequiredDialogProps {
  open: boolean
  title?: string
  message?: string
  returnTo?: string
  triggerElement?: HTMLElement | null
  onClose: () => void
}

export function AuthRequiredDialog({
  open,
  title = 'Bạn cần đăng nhập',
  message = 'Vui lòng đăng nhập để sử dụng tính năng này.',
  returnTo,
  triggerElement,
  onClose,
}: AuthRequiredDialogProps) {
  const navigate = useNavigate()
  const location = useLocation()
  const loginButtonRef = useRef<HTMLButtonElement>(null)
  const dialogRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const prevActive = triggerElement ?? (document.activeElement as HTMLElement | null)
    loginButtonRef.current?.focus()

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault()
        onClose()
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
  }, [open, onClose, triggerElement])

  if (!open) return null

  function handleLogin() {
    onClose()
    const targetUrl = returnTo ?? `${location.pathname}${location.search}${location.hash}`
    navigate('/login', {
      state: {
        from: location,
        returnTo: targetUrl,
        message,
      },
    })
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs"
      role="presentation"
      onClick={e => {
        if (e.target === e.currentTarget) onClose()
      }}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby="auth-required-title"
        aria-describedby="auth-required-desc"
        className="w-full max-w-md bg-canvas border border-line rounded-lg p-6 shadow-2xl space-y-4"
      >
        <div className="flex items-start gap-3">
          <div className="size-10 rounded-full bg-primary/10 text-primary flex items-center justify-center shrink-0">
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
              <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
              <path d="M7 11V7a5 5 0 0 1 10 0v4" />
            </svg>
          </div>
          <div>
            <h2 id="auth-required-title" className="text-xl font-bold text-ink">
              {title}
            </h2>
            <p id="auth-required-desc" className="mt-1 text-sm text-muted leading-relaxed">
              {message}
            </p>
          </div>
        </div>

        <div className="pt-2 flex flex-col-reverse sm:flex-row sm:justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            className="w-full sm:w-auto px-4 py-2.5 text-xs font-bold uppercase tracking-wider text-muted hover:text-ink border border-line bg-white rounded transition-colors"
          >
            Để sau
          </button>
          <button
            ref={loginButtonRef}
            type="button"
            onClick={handleLogin}
            className="w-full sm:w-auto px-5 py-2.5 text-xs font-bold uppercase tracking-wider text-white bg-primary hover:bg-primary-dark rounded transition-colors"
          >
            Đăng nhập
          </button>
        </div>
      </div>
    </div>
  )
}
