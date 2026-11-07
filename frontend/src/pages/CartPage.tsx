import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useCart } from '../cart/cart-context'
import { useAuth } from '../auth/auth-context'
import { StoreLayout } from '../components/StoreLayout'
import { DeliveryScamWarningBanner } from '../components/DeliveryScamWarningBanner'
import { CartSuggestionSections } from '../components/CartSuggestionSections'
import { QuantitySelector } from '../components/QuantitySelector'
import { RecentlyViewedSection } from '../components/RecentlyViewedSection'
import { getErrorMessage } from '../utils/errors.js'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
type Line = { id: string; name: string; slug?: string | null; color?: string | null; size?: string | null; sku?: string | null
  image?: string | null; price: number; quantity: number; max: number; available?: boolean }

export function CartPage() {
  const auth = useAuth()
  const cart = useCart()
  const [actionError, setActionError] = useState('')
  const lines: Line[] = auth.authenticated
    ? cart.cart?.items.map(item => ({ id: item.id, name: item.productName, slug: item.productSlug, color: item.color,
      size: item.size, sku: item.sku, image: item.imageUrl, price: item.unitPrice, quantity: item.quantity,
      max: Math.min(10, item.availableQuantity), available: item.available })) ?? []
    : cart.guestCart.items.map(item => ({ id: item.variantId, name: item.productName, slug: item.productSlug, color: item.color,
      size: item.size, sku: item.sku, image: item.thumbnailUrl, price: item.price, quantity: item.quantity, max: 10 }))
  const error = actionError || cart.error
  const checkoutBlocked = !lines.length || cart.loading || cart.pending || !!error || lines.some(line => line.available === false)

  async function update(id: string, quantity: number) {
    setActionError('')
    try { await cart.update(id, quantity) } catch (cause) { setActionError(getErrorMessage(cause)) }
  }
  async function remove(id: string) {
    setActionError('')
    try { await cart.remove(id) } catch (cause) { setActionError(getErrorMessage(cause)) }
  }
  return <StoreLayout><main className="mx-auto min-h-[60vh] max-w-6xl px-4 py-8 sm:px-5 sm:py-12">
    <DeliveryScamWarningBanner />
    <header className="mb-8 flex flex-wrap items-end justify-between gap-3 border-b border-line pb-5 sm:mb-10">
      <h1 className="text-3xl font-bold sm:text-4xl">Giỏ hàng</h1><p className="text-sm text-muted"><strong className="text-ink">{cart.totalQuantity}</strong> sản phẩm</p>
    </header>
    {error && <div className="notice error" role="alert">{error}<button type="button" className="ml-3 underline" onClick={() => { setActionError(''); void cart.reload() }}>Tải lại giỏ hàng</button></div>}
    {cart.loading && <p role="status" className="text-sm text-muted">Đang tải giỏ hàng…</p>}
    {!cart.loading && <section className="grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_320px]" aria-label="Sản phẩm và tạm tính">
      <div className="min-w-0 space-y-4">
        {!lines.length && <EmptyCart />}
        {lines.map(line => <CartLine key={line.id} line={line} pending={cart.pending} update={update} remove={remove} />)}
      </div>
      <aside className="min-w-0 border border-line bg-panel p-6" aria-label="Tóm tắt giỏ hàng">
        <h2 className="text-sm font-semibold text-muted">{auth.authenticated ? 'Tạm tính' : 'Tạm tính tham khảo'}</h2>
        <p className="mt-3 text-3xl font-bold text-ink">{money.format(cart.subtotal)}</p>
        {auth.authenticated ? checkoutBlocked
          ? <button type="button" className="primary mt-5" disabled>Thanh toán</button>
          : <Link className="primary link-button mt-5" to="/checkout">Thanh toán</Link>
          : <><p className="mt-3 text-sm text-muted">Đăng nhập để mua hàng.</p><button type="button" className="primary mt-5" disabled={checkoutBlocked}
            onClick={() => auth.requireAuth({ intent: 'checkout', returnTo: '/checkout' })}>Đăng nhập để thanh toán</button></>}
      </aside>
    </section>}
    <RecentlyViewedSection />
    <CartSuggestionSections />
    <div className="mt-10 border-t border-line pt-8 sm:mt-14"><Link className="commerce-secondary-button inline-flex items-center justify-center no-underline" to="/products">Tiếp tục mua sắm</Link></div>
  </main></StoreLayout>
}

function CartLine({ line, pending, update, remove }: { line: Line; pending: boolean
  update: (id: string, quantity: number) => Promise<void>; remove: (id: string) => Promise<void>
}) {
  return <article className="grid grid-cols-[72px_minmax(0,1fr)] gap-4 border-b border-line bg-white p-4 sm:grid-cols-[96px_minmax(0,1fr)_auto] sm:gap-5 sm:p-5">
    {line.image ? <img src={line.image} alt={line.name} className="aspect-[3/4] w-full object-cover" /> : <div className="aspect-[3/4] bg-panel" aria-hidden="true" />}
    <div className="min-w-0">{line.slug ? <Link to={`/products/${line.slug}`} className="break-words font-semibold text-ink">{line.name}</Link> : <h2 className="break-words font-semibold">{line.name}</h2>}
      <p className="mt-2 text-sm text-muted">{[line.color, line.size].filter(Boolean).join(' / ') || line.sku}</p>
      <p className="mt-2 text-sm text-ink">{money.format(line.price)}</p>
      {line.available === false && <p className="mt-2 text-sm text-accent">Sản phẩm hiện không khả dụng với số lượng này. Vui lòng chỉnh số lượng hoặc xóa món.</p>}
    </div>
    <div className="col-span-2 flex flex-wrap items-center justify-between gap-3 sm:col-span-1 sm:grid sm:justify-items-end">
      <strong className="text-ink">{money.format(line.price * line.quantity)}</strong>
      <QuantitySelector value={line.quantity} onChange={value => void update(line.id, value)} disabled={pending || line.max < 1} max={line.max} />
      <button type="button" className="text-button" disabled={pending} onClick={() => void remove(line.id)}>Xóa</button>
    </div>
  </article>
}

function EmptyCart() {
  return <div className="border border-dashed border-line px-5 py-14 text-center"><span className="empty-cart-illustration" aria-hidden="true" />
    <h2 className="mt-5 text-xl font-bold">Giỏ hàng đang chờ bạn</h2><p className="mt-2 text-sm text-muted">Khám phá sản phẩm và thêm món bạn thích vào đây.</p>
  </div>
}
