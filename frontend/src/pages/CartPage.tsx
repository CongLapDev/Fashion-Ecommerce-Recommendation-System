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

export function CartPage() {
  const auth = useAuth()
  const [cart, setCart] = useState<Cart | null>(null)
  const [guestCart, setGuestCart] = useState<GuestCart>(() => readGuestCart())
  const [loading, setLoading] = useState(auth.authenticated)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState('')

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
      await load()
      notifyCartChanged()
    } catch (cause) { setError(getErrorMessage(cause)) }
    finally { setBusyId('') }
  }

  function updateGuest(variantId: string, quantity: number) {
    updateGuestCartItem(variantId, quantity)
    setGuestCart(readGuestCart())
  }

  function removeGuest(variantId: string) {
    removeGuestCartItem(variantId)
    setGuestCart(readGuestCart())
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
                <p className="mt-1 max-w-2xl text-sm leading-6 text-muted">Sản phẩm đang được lưu trên thiết bị này. Đăng nhập để đồng bộ và cập nhật giá, tình trạng cùng tồn kho.</p>
              </div>
              {guestCart.items.length > 0 && (
                <Link className="inline-flex min-h-11 w-full items-center justify-center bg-primary px-5 py-2.5 text-sm font-bold text-white no-underline transition-colors hover:bg-primary-dark focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary sm:w-auto" to="/login">
                  Đăng nhập &amp; đồng bộ
                </Link>
              )}
            </div>
            {guestCart.items.length === 0 && <EmptyCart />}
            {guestCart.items.map(item => (
              <article key={item.variantId} className="grid grid-cols-[72px_minmax(0,1fr)] gap-4 border-b border-line bg-white p-4 sm:grid-cols-[96px_minmax(0,1fr)_auto] sm:items-center sm:gap-5 sm:p-5">
                {item.thumbnailUrl ? <img className="aspect-[3/4] w-full object-cover" src={item.thumbnailUrl} alt={item.productName} /> : <div className="aspect-[3/4] w-full bg-panel" aria-hidden="true" />}
                <div className="min-w-0 flex-1">
                  <h2 className="break-words font-bold leading-snug">{item.productName}</h2>
                  <p className="mt-1 text-sm font-semibold text-primary">{money.format(item.price)}</p>
                  <p className="mt-1 text-xs text-muted">Thành tiền: {money.format(item.price * item.quantity)}</p>
                  <p className="mt-2 text-xs text-muted">Đã thêm {new Date(item.addedAt).toLocaleString('vi-VN')}</p>
                </div>
                <div className="col-span-2 flex items-center justify-between gap-4 sm:col-span-1 sm:grid sm:justify-items-end sm:gap-3">
                  <QuantityControl quantity={item.quantity} max={MAX_QUANTITY_PER_VARIANT}
                    onChange={value => updateGuest(item.variantId, value)} />
                  <button className="text-button" onClick={() => removeGuest(item.variantId)}>Xóa</button>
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
                  <article key={item.id} className="grid grid-cols-[72px_minmax(0,1fr)] gap-4 border-b border-line bg-white p-4 sm:grid-cols-[96px_minmax(0,1fr)_auto] sm:items-center sm:gap-5 sm:p-5">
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
              <button className="primary" disabled={cart.items.length === 0 || cart.items.some(item => !item.available)}>Thanh toán ở Phase 8</button>
            </aside>
          </section>
        )}
      </main>
    </StoreLayout>
  )
}

function QuantityControl({ quantity, max, disabled, onChange }: { quantity: number; max: number; disabled?: boolean; onChange: (value: number) => void }) {
  return <div className="flex items-center border border-line bg-white">
    <button className="h-10 w-10 border-0 bg-transparent disabled:cursor-not-allowed disabled:opacity-40" disabled={disabled || quantity <= 1} onClick={() => onChange(quantity - 1)} aria-label="Giảm số lượng">−</button>
    <span className="min-w-8 text-center text-sm font-bold tabular-nums">{quantity}</span>
    <button className="h-10 w-10 border-0 bg-transparent disabled:cursor-not-allowed disabled:opacity-40" disabled={disabled || quantity >= max} onClick={() => onChange(quantity + 1)} aria-label="Tăng số lượng">+</button>
  </div>
}

function EmptyCart() {
  return <div className="border border-dashed border-line py-16 text-center"><p className="muted">Giỏ hàng của bạn đang trống.</p><Link className="mt-3 inline-block font-semibold text-primary" to="/">Khám phá sản phẩm</Link></div>
}
