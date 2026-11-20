import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api, type TokenPair } from '../api/client'
import { cartApi } from '../api/commerce'
import { sanitizeReturnTo, useAuth } from '../auth/auth-context'
import { AuthShell } from '../components/AuthShell'
import { Field, Notice } from '../components/Fields'
import { getErrorMessage } from '../utils/errors.js'
import { clearGuestCart, notifyCartChanged, readGuestCart, toCartMergePayload } from '../utils/guestCart'

declare global { interface Window { google?: { accounts: { id: { initialize: (o: object) => void; renderButton: (e: HTMLElement, o: object) => void } } } } }
export function LoginPage() {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [mergePending, setMergePending] = useState(false)
  const [skippedCount, setSkippedCount] = useState(0)
  const googleRef = useRef<HTMLDivElement>(null)
  const flowInProgress = useRef(false)
  const auth = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const rawReturnTo = location.state?.returnTo ?? (location.state?.from?.pathname
    ? `${location.state.from.pathname}${location.state.from.search ?? ''}${location.state.from.hash ?? ''}` : null)
  const redirectTo = sanitizeReturnTo(rawReturnTo)
  const sourceMessage = location.state?.message

  useEffect(() => {
    if (auth.ready && auth.authenticated && !flowInProgress.current && !mergePending && !skippedCount) {
      navigate(redirectTo, { replace: true })
    }
  }, [auth.ready, auth.authenticated, mergePending, skippedCount, navigate, redirectTo])

  const mergeAndContinue = useCallback(async () => {
    try {
      const cart = readGuestCart()
      if (cart.items.length) {
        const result = await cartApi.merge(toCartMergePayload(cart))
        clearGuestCart()
        if (result.skippedItems?.length) {
          setSkippedCount(result.skippedItems.length)
          setMergePending(false)
          notifyCartChanged()
          return
        }
      }
      notifyCartChanged()
      setMergePending(false)
      navigate(redirectTo, { replace: true })
    } catch (cause) {
      setMergePending(true)
      throw cause
    }
  }, [navigate, redirectTo])

  const authenticate = useCallback(async (endpoint: string, payload: object) => {
    if (flowInProgress.current || auth.authenticated) return
    flowInProgress.current = true
    setBusy(true)
    setError('')
    try {
      const pair = await api<TokenPair>(endpoint, { method: 'POST', body: JSON.stringify(payload) })
      auth.accept(pair)
      await mergeAndContinue()
    } catch (cause) {
      setError(getErrorMessage(cause))
    } finally {
      flowInProgress.current = false
      setBusy(false)
    }
  }, [auth, mergeAndContinue])

  async function retryMerge() {
    if (flowInProgress.current) return
    flowInProgress.current = true
    setBusy(true)
    setError('')
    try { await mergeAndContinue() }
    catch (cause) { setError(getErrorMessage(cause)) }
    finally { flowInProgress.current = false; setBusy(false) }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    await authenticate('/v1/auth/login', { email: data.get('email'), password: data.get('password') })
  }

  useEffect(() => {
    const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID
    if (!clientId) return
    const render = () => {
      if (!window.google || !googleRef.current) return
      window.google.accounts.id.initialize({
        client_id: clientId,
        callback: ({ credential }: { credential: string }) => void authenticate('/v1/auth/google', { credential }),
      })
      window.google.accounts.id.renderButton(googleRef.current, { theme: 'outline', size: 'large', width: 360 })
    }
    const script = document.createElement('script')
    script.src = 'https://accounts.google.com/gsi/client'
    script.async = true
    script.onload = render
    document.head.appendChild(script)
    return () => script.remove()
  }, [authenticate])

  return <AuthShell campaign eyebrow="Chào mừng trở lại" title="Đăng nhập"
    footer={<p>Chưa có tài khoản? <Link to="/register">Tạo tài khoản</Link></p>}>
    <form onSubmit={submit}>
      {sourceMessage && !auth.authenticated && <Notice>{sourceMessage}</Notice>}
      <Field label="Email" name="email" type="email" autoComplete="email" required disabled={busy || auth.authenticated} />
      <Field label="Mật khẩu" name="password" type="password" autoComplete="current-password" required disabled={busy || auth.authenticated} />
      <div className="form-row"><Link to="/resend-verification">Gửi lại xác minh</Link><Link to="/forgot-password">Quên mật khẩu?</Link></div>
      {mergePending && <Notice>Đăng nhập thành công. Giỏ hàng chưa đồng bộ; bạn có thể thử lại hoặc tiếp tục xem sản phẩm. Giỏ hàng khách vẫn được giữ trên thiết bị.</Notice>}
      {error && <Notice error>{error}</Notice>}
      {skippedCount > 0 ? <>
        <Notice>{skippedCount} biến thể không thể chuyển vào giỏ vì không còn bán hoặc hết hàng. Các món hợp lệ đã được đồng bộ.</Notice>
        <button type="button" className="primary" onClick={() => navigate('/cart', { replace: true })}>Kiểm tra giỏ hàng</button>
        <button type="button" className="text-button" onClick={() => navigate(redirectTo, { replace: true })}>Tiếp tục</button>
      </> : mergePending ? <>
        <button type="button" className="primary" disabled={busy} onClick={() => void retryMerge()}>
          {busy ? 'Đang đồng bộ…' : 'Thử đồng bộ giỏ hàng lại'}
        </button>
        <button type="button" className="primary" disabled={busy} onClick={() => navigate('/', { replace: true })}>Tiếp tục xem sản phẩm</button>
      </> : <>
        <button className="primary" disabled={busy || auth.authenticated}>{busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
        <div className="divider"><span>hoặc</span></div>
        <div ref={googleRef} className="google-slot" />
      </>}
    </form>
  </AuthShell>
}
