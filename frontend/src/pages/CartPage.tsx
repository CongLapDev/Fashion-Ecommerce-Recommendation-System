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
      <main className="mx-auto min-h-[60vh] max-w-6xl px-5 py-12">
        <div className="mb-10 flex items-end justify-between gap-4 border-b border-line pb-5">
          <div><p className="eyebrow">Đơn hàng của bạn</p><h1 className="text-4xl font-bold">Giỏ hàng</h1></div>
          <Link to="/" className="text-sm font-semibold text-primary">Tiếp tục mua sắm</Link>
        </div>

        {loading && <p className="muted" role="status">Đang tải giỏ hàng…</p>}
        {error && <div className="notice error" role="alert">{error}</div>}

        {!auth.authenticated && (
          <section className="space-y-4">
            <div className="notice">Giỏ hàng Guest được lưu trên trình duyệt. Đăng nhập để đồng bộ, kiểm tra tồn kho và xem đầy đủ thông tin sản phẩm.</div>
            {guestCart.items.length === 0 && <EmptyCart />}
            {guestCart.items.map(item => (
              <article key={item.variantId} className="flex flex-wrap items-center gap-5 border-b border-line bg-white p-5">
                <div className="min-w-0 flex-1">
                  <p className="text-xs uppercase tracking-widest text-muted">Variant</p>
                  <p className="break-all font-mono text-sm">{item.variantId}</p>
                  <p className="mt-2 text-xs text-muted">Đã thêm {new Date(item.addedAt).toLocaleString('vi-VN')}</p>
                </div>
                <QuantityControl quantity={item.quantity} max={MAX_QUANTITY_PER_VARIANT}
                  onChange={value => updateGuest(item.variantId, value)} />
                <button className="text-button" onClick={() => removeGuest(item.variantId)}>Xóa</button>
              </article>
            ))}
            {guestCart.items.length > 0 && <Link className="primary link-button ml-auto max-w-xs" to="/login">Đăng nhập để đồng bộ</Link>}
          </section>
        )}

        {auth.authenticated && !loading && cart && (
          <section className="grid gap-8 lg:grid-cols-[1fr_320px]">
            <div className="space-y-4">
              {cart.items.length === 0 && <EmptyCart />}
              {cart.items.map(item => {
                const max = Math.min(MAX_QUANTITY_PER_VARIANT, item.availableQuantity)
                return (
                  <article key={item.id} className="grid gap-5 border-b border-line bg-white p-5 sm:grid-cols-[96px_1fr_auto] sm:items-center">
                    {item.imageUrl ? <img className="aspect-[3/4] w-24 object-cover" src={item.imageUrl} alt="" /> : <div className="aspect-[3/4] w-24 bg-panel" />}
                    <div>
                      {item.productSlug ? <Link className="font-bold text-ink" to={`/products/${item.productSlug}`}>{item.productName}</Link> : <strong>{item.productName}</strong>}
                      <p className="mt-1 text-sm text-muted">{[item.color, item.size].filter(Boolean).join(' / ') || item.sku || '—'}</p>
                      <p className="mt-2 text-sm">Khả dụng: <strong>{item.availableQuantity}</strong></p>
                      {!item.available && <p className="mt-1 text-sm text-red-700">Số lượng hiện tại vượt tồn khả dụng.</p>}
                    </div>
                    <div className="grid justify-items-end gap-3">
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
    <button className="h-9 w-9 border-0 bg-transparent" disabled={disabled || quantity <= 1} onClick={() => onChange(quantity - 1)} aria-label="Giảm số lượng">−</button>
    <span className="min-w-9 text-center text-sm font-bold">{quantity}</span>
    <button className="h-9 w-9 border-0 bg-transparent" disabled={disabled || quantity >= max} onClick={() => onChange(quantity + 1)} aria-label="Tăng số lượng">+</button>
  </div>
}

function EmptyCart() {
  return <div className="border border-dashed border-line py-16 text-center"><p className="muted">Giỏ hàng của bạn đang trống.</p><Link className="mt-3 inline-block font-semibold text-primary" to="/">Khám phá sản phẩm</Link></div>
}
