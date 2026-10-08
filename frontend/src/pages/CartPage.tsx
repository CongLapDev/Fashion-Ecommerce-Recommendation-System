import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { cartApi } from '../api/commerce'
import { useAuth } from '../auth/auth-context'
import { StoreLayout } from '../components/StoreLayout'
import type { Cart, GuestCart } from '../types/commerce'
import { getErrorMessage } from '../utils/errors.js'
import {
  MAX_QUANTITY_PER_VARIANT,
  notifyCartChanged,
  readGuestCart,
  removeGuestCartItem,
  updateGuestCartItem,
} from '../utils/guestCart'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const REMOVE_ANIMATION_MS = 220

export function CartPage() {
  const auth = useAuth()
  const [cart, setCart] = useState<Cart | null>(null)
  const [guestCart, setGuestCart] = useState<GuestCart>(() => readGuestCart())
  const [loading, setLoading] = useState(auth.authenticated)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState('')
  const [removingId, setRemovingId] = useState('')

  const load = useCallback(async () => {
    if (!auth.authenticated) {
      setGuestCart(readGuestCart())
      return
    }
    setLoading(true)
    setError('')
    try { setCart(await cartApi.get()) }
    catch (cause) { setError(getErrorMessage(cause)) }
    finally { setLoading(false) }
  }, [auth.authenticated])

  useEffect(() => { void load() }, [load])

  async function update(itemId: string, quantity: number) {
    setBusyId(itemId)
    setError('')
    try {
      setCart(await cartApi.update(itemId, quantity))
      notifyCartChanged()
    } catch (cause) { setError(getErrorMessage(cause)) }
    finally { setBusyId('') }
  }

  async function remove(itemId: string) {
    setBusyId(itemId)
    setError('')
    try {
      await cartApi.remove(itemId)
      setRemovingId(itemId)
      await new Promise(resolve => window.setTimeout(resolve, REMOVE_ANIMATION_MS))
      await load()
      notifyCartChanged()
    } catch (cause) { setError(getErrorMessage(cause)) }
    finally { setBusyId(''); setRemovingId('') }
  }

  function updateGuest(variantId: string, quantity: number) {
    updateGuestCartItem(variantId, quantity)
    setGuestCart(readGuestCart())
  }

  async function removeGuest(variantId: string) {
    setBusyId(variantId)
    setRemovingId(variantId)
    await new Promise(resolve => window.setTimeout(resolve, REMOVE_ANIMATION_MS))
    removeGuestCartItem(variantId)
    setGuestCart(readGuestCart())
    setRemovingId('')
    setBusyId('')
  }

  return (
    <StoreLayout>
      <main className="mx-auto min-h-[60vh] max-w-6xl px-4 py-8 sm:px-5 sm:py-12">
        <div className="mb-8 flex flex-col items-start gap-3 border-b border-line pb-5 sm:mb-10 sm:flex-row sm:items-end sm:justify-between sm:gap-4">
          <div><p className="eyebrow">Đơn hàng của bạn</p><h1 className="text-4xl font-bold">Giỏ hàng</h1></div>
          <Link to="/" className="text-sm font-semibold text-primary underline-offset-4 hover:underline">Tiếp tục mua sắm</Link>
        </div>

        {loading && <p className="muted" role="status">Đang tải giỏ hàng…</p>}
        {error && <div className="notice error" role="alert">{error}</div>}

        {!auth.authenticated && (
          <section className="space-y-5">
            <div className="grid gap-4 border-l-4 border-primary bg-primary-soft p-4 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-center sm:px-5">
              <div className="min-w-0">
                <h2 className="font-bold text-ink">Giỏ hàng tạm</h2>
                <p className="mt-1 max-w-2xl text-sm leading-6 text-muted">Đăng nhập để mua hàng</p>
              </div>
              {guestCart.items.length > 0 && (
                <button
                  type="button"
                  onClick={() => auth.requireAuth({ intent: 'checkout', returnTo: '/checkout' })}
                  className="inline-flex min-h-11 w-full items-center justify-center bg-primary px-5 py-2.5 text-sm font-bold text-white transition-colors hover:bg-primary-dark focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary sm:w-auto"
                >
                  Đăng nhập để thanh toán
                </button>
              )}
            </div>
            {guestCart.items.length === 0 && <EmptyCart />}
            {guestCart.items.map(item => (
              <article key={item.variantId} className={`cart-item grid grid-cols-[72px_minmax(0,1fr)] gap-4 border-b border-line bg-white p-4 sm:grid-cols-[96px_minmax(0,1fr)_auto] sm:items-center sm:gap-5 sm:p-5 ${removingId === item.variantId ? 'cart-item--removing' : ''}`}>
                {item.thumbnailUrl ? <img className="aspect-[3/4] w-full object-cover" src={item.thumbnailUrl} alt={item.productName} /> : <div className="aspect-[3/4] w-full bg-panel" aria-hidden="true" />}
                <div className="min-w-0 flex-1">
                  <h2 className="break-words font-bold leading-snug">{item.productName}</h2>
                  <p className="mt-1 text-sm font-semibold text-primary">{money.format(item.price)}</p>
                  <p className="mt-1 text-xs text-muted">Thành tiền: {money.format(item.price * item.quantity)}</p>
                  <p className="mt-2 text-xs text-muted">Đã thêm {new Date(item.addedAt).toLocaleString('vi-VN')}</p>
                </div>
                <div className="col-span-2 flex items-center justify-between gap-4 sm:col-span-1 sm:grid sm:justify-items-end sm:gap-3">
                  <QuantityControl quantity={item.quantity} max={MAX_QUANTITY_PER_VARIANT}
                    disabled={busyId === item.variantId}
                    onChange={value => updateGuest(item.variantId, value)} />
                  <button disabled={busyId === item.variantId} className="text-button" onClick={() => void removeGuest(item.variantId)}>Xóa</button>
                </div>
              </article>
            ))}
          </section>
        )}

        {auth.authenticated && !loading && cart && (
          <section className="grid gap-8 lg:grid-cols-[1fr_320px]">
            <div className="space-y-4">
              {cart.items.length === 0 && <EmptyCart />}
              {cart.items.map(item => {
                const max = Math.min(MAX_QUANTITY_PER_VARIANT, item.availableQuantity)
                return (
                  <article key={item.id} className={`cart-item grid grid-cols-[72px_minmax(0,1fr)] gap-4 border-b border-line bg-white p-4 sm:grid-cols-[96px_minmax(0,1fr)_auto] sm:items-center sm:gap-5 sm:p-5 ${removingId === item.id ? 'cart-item--removing' : ''}`}>
                    {item.imageUrl ? <img className="aspect-[3/4] w-full object-cover" src={item.imageUrl} alt={item.productName} /> : <div className="aspect-[3/4] w-full bg-panel" aria-hidden="true" />}
                    <div className="min-w-0">
                      {item.productSlug ? <Link className="font-bold text-ink" to={`/products/${item.productSlug}`}>{item.productName}</Link> : <strong>{item.productName}</strong>}
                      <p className="mt-1 text-sm text-muted">{[item.color, item.size].filter(Boolean).join(' / ') || item.sku || '—'}</p>
                      <p className="mt-2 text-sm">Khả dụng: <strong>{item.availableQuantity}</strong></p>
                      {!item.available && <p className="mt-1 text-sm text-red-700">Số lượng hiện tại vượt tồn khả dụng.</p>}
                    </div>
                    <div className="col-span-2 flex items-center justify-between gap-4 sm:col-span-1 sm:grid sm:justify-items-end sm:gap-3">
                      <strong>{money.format(item.lineTotal)}</strong>
                      <QuantityControl quantity={item.quantity} max={max} disabled={busyId === item.id || max < 1}
                        onChange={value => void update(item.id, value)} />
                      <button disabled={busyId === item.id} className="text-button" onClick={() => void remove(item.id)}>Xóa</button>
                    </div>
                  </article>
                )
              })}
            </div>
            <aside className="h-fit border border-line bg-panel p-6">
              <p className="text-xs font-bold uppercase tracking-widest text-muted">Tạm tính</p>
              <p className="mt-3 text-3xl font-bold">{money.format(cart.subtotal)}</p>
              <p className="mt-3 text-sm text-muted">Tồn kho sẽ được kiểm tra lại khi checkout. Cart không giữ hàng.</p>
              <Link className={`primary link-button ${cart.items.some(item => !item.available) ? 'pointer-events-none opacity-60' : ''}`} aria-disabled={cart.items.some(item => !item.available)} to="/checkout">Thanh toán</Link>
            </aside>
          </section>
        )}
      </main>
    </StoreLayout>
  )
}

function QuantityControl({ quantity, max, disabled, onChange }: { quantity: number; max: number; disabled?: boolean; onChange: (value: number) => void }) {
  const atLimit = max < 1 || quantity >= max
  const limitMessage = max < 1 ? 'Sản phẩm hiện đã hết hàng.' : max >= MAX_QUANTITY_PER_VARIANT ? `Tối đa ${MAX_QUANTITY_PER_VARIANT} sản phẩm.` : `Chỉ còn ${max} sản phẩm khả dụng.`
  return <div className={`quantity-control-wrap ${atLimit ? 'quantity-control-wrap--limit' : ''}`}>
    <div className="quantity-control">
      <button disabled={disabled || quantity <= 1} onClick={() => onChange(quantity - 1)} aria-label="Giảm số lượng">−</button>
      <span key={quantity} className="quantity-value">{quantity}</span>
      <button disabled={disabled || quantity >= max} onClick={() => onChange(quantity + 1)} aria-label="Tăng số lượng">+</button>
    </div>
    {atLimit && <small className="quantity-limit" role="status">{limitMessage}</small>}
  </div>
}

function EmptyCart() {
  return <div className="empty-cart border border-dashed border-line px-5 py-14 text-center">
    <span className="empty-cart-illustration" aria-hidden="true" />
    <h2 className="mt-5 text-xl font-bold">Giỏ hàng đang chờ bạn</h2>
    <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-muted">Khám phá sản phẩm và thêm món bạn thích vào đây.</p>
    <Link className="mt-5 inline-flex min-h-11 items-center bg-primary px-5 py-2.5 text-sm font-bold text-white no-underline" to="/">Tiếp tục mua sắm</Link>
  </div>
}
