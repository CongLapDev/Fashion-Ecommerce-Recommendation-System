import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useCart, type CartSelection, type CartAddition } from '../cart/cart-context'
import type { Variant } from '../types/catalog'
import { getErrorMessage } from '../utils/errors.js'
import { CommerceDialog } from './CommerceDialog'
import { VariantSelector } from './VariantSelector'
import { QuantitySelector } from './QuantitySelector'
import { CartRecommendationRail } from './CartRecommendationRail'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })

export function CartDialogs() {
  const cart = useCart()
  if (cart.selection) return <ProductVariantDialog key={cart.selection.product.id} selection={cart.selection} />
  if (cart.addition) return <AddToCartDialog key={cart.addition.revision} addition={cart.addition} />
  return null
}

function ProductVariantDialog({ selection }: { selection: CartSelection }) {
  const cart = useCart()
  const [variant, setVariant] = useState<Variant>()
  const [colorImage, setColorImage] = useState<string>()
  const [quantity, setQuantity] = useState(1)
  const [error, setError] = useState('')
  const image = variant?.imageUrl ?? colorImage ?? selection.product.images[0]?.imageUrl
  async function submit() {
    if (!variant) { setError('Vui lòng chọn kích cỡ/màu sắc.'); return }
    try { await cart.add(selection.product, variant, quantity, selection.source, selection.trigger) }
    catch (cause) { setError(getErrorMessage(cause)) }
  }
  return <CommerceDialog titleId="variant-dialog-title" onClose={cart.dismissDialogs} trigger={selection.trigger}>
    <div className="commerce-dialog-body">
      <h2 id="variant-dialog-title" className="pr-8 text-2xl font-bold">Chọn màu sắc và kích cỡ</h2>
      <div className="mt-6 grid gap-6 sm:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
        {image ? <img src={image} alt={selection.product.name} className="mx-auto aspect-[3/4] max-h-80 w-full object-cover" /> : <div className="aspect-[3/4] bg-panel" />}
        <div className="space-y-5"><h3 className="text-lg font-semibold">{selection.product.name}</h3>
          <p className="font-semibold text-ink">{money.format(variant?.price ?? selection.product.basePrice)}</p>
          <VariantSelector variants={selection.product.variants} onVariantChange={setVariant} onColorImageChange={setColorImage} />
          <QuantitySelector value={quantity} onChange={setQuantity} disabled={cart.pending} />
          {!variant && <p className="text-sm text-muted">Vui lòng chọn kích cỡ/màu sắc.</p>}
          {error && <p role="alert" className="text-sm text-accent">{error}</p>}
        </div>
      </div>
    </div>
    <div className="commerce-dialog-footer"><button type="button" className="primary" disabled={!variant || cart.pending} onClick={() => void submit()}>{cart.pending ? 'Đang thêm…' : 'Thêm vào giỏ hàng'}</button></div>
  </CommerceDialog>
}

function AddToCartDialog({ addition }: { addition: CartAddition }) {
  const cart = useCart()
  const navigate = useNavigate()
  const { product, variant } = addition
  const image = variant.imageUrl ?? product.images.find(value => value.primary)?.imageUrl ?? product.images[0]?.imageUrl
  return <CommerceDialog titleId="cart-added-title" onClose={cart.dismissDialogs} trigger={addition.trigger}>
    <div className="commerce-dialog-body">
      <h2 id="cart-added-title" className="pr-8 text-xl font-bold sm:text-2xl">Đã thêm sản phẩm vào giỏ hàng</h2>
      <div className="mt-6 grid grid-cols-[80px_minmax(0,1fr)] gap-5 sm:grid-cols-[104px_minmax(0,1fr)]">
        {image ? <img src={image} alt={product.name} className="aspect-[3/4] w-full object-cover" /> : <div className="aspect-[3/4] bg-panel" />}
        <div><h3 className="font-semibold">{product.name}</h3><p className="mt-2 text-sm text-muted">{[variant.color, variant.size].filter(Boolean).join(' / ') || variant.sku}</p>
          <p className="mt-2 text-sm">Số lượng vừa thêm: <strong>{addition.quantityAdded}</strong></p><p className="mt-2 font-semibold text-ink">{money.format(variant.price)}</p>
          {addition.reachedLimit && <p className="mt-2 text-sm text-muted">Đã thêm {addition.quantityAdded} để đạt giới hạn 10 sản phẩm của biến thể này.</p>}
        </div>
      </div>
      <div className="mt-6 flex flex-wrap justify-between gap-3 border-t border-line pt-5 text-sm"><span>Giỏ hàng: <strong>{cart.totalQuantity}</strong> sản phẩm</span><span>Tạm tính: <strong>{money.format(cart.subtotal)}</strong></span></div>
      <CartRecommendationRail anchorVariantId={variant.id} mutationRevision={addition.revision} />
    </div>
    <div className="commerce-dialog-footer"><button type="button" className="primary" onClick={() => { cart.dismissDialogs(); navigate('/cart') }}>Xem giỏ hàng</button>
      <button type="button" className="commerce-secondary-button" onClick={cart.dismissDialogs}>Tiếp tục mua sắm</button></div>
  </CommerceDialog>
}
