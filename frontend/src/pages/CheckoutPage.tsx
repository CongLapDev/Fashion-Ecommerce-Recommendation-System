import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { cartApi } from '../api/commerce'
import { orderApi } from '../api/order'
import { couponApi } from '../api/promotion'
import { StoreLayout } from '../components/StoreLayout'
import type { Cart } from '../types/commerce'
import type { PaymentMethod, SavedAddress, ShippingMethod } from '../types/order'
import { getErrorMessage } from '../utils/errors.js'
import { notifyCartChanged } from '../utils/guestCart'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })

export function CheckoutPage() {
  const navigate = useNavigate()
  const [cart, setCart] = useState<Cart | null>(null)
  const [addresses, setAddresses] = useState<SavedAddress[]>([])
  const [addressId, setAddressId] = useState('')
  const [shippingMethod, setShippingMethod] = useState<ShippingMethod>('STANDARD')
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('COD')
  const [couponCode, setCouponCode] = useState('')
  const [discount, setDiscount] = useState(0)
  const [notes, setNotes] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    void Promise.all([cartApi.get(), orderApi.addresses()]).then(([nextCart, nextAddresses]) => {
      setCart(nextCart)
      setAddresses(nextAddresses)
      setAddressId(nextAddresses.find(address => address.defaultAddress)?.id ?? nextAddresses[0]?.id ?? '')
    }).catch(cause => setError(getErrorMessage(cause)))
  }, [])

  const shippingFee = useMemo(() => {
    if (!cart) return 0
    if (shippingMethod === 'EXPRESS') return 50_000
    return cart.subtotal >= 500_000 ? 0 : 30_000
  }, [cart, shippingMethod])
  const total = Math.max(0, (cart?.subtotal ?? 0) - discount + shippingFee)

  async function applyCoupon() {
    if (!cart || !couponCode.trim()) { setDiscount(0); return }
    setError('')
    try {
      const result = await couponApi.validate({
        code: couponCode.trim(),
        items: cart.items.map(item => ({ variantId: item.variantId, quantity: item.quantity })),
      })
      setDiscount(result.discountAmount)
      setCouponCode(result.code)
    } catch (cause) { setDiscount(0); setError(getErrorMessage(cause)) }
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!addressId) { setError('Vui lòng thêm và chọn địa chỉ giao hàng.'); return }
    setBusy(true)
    setError('')
    try {
      const order = await orderApi.checkout({
        addressId, shippingMethod, paymentMethod,
        couponCode: couponCode.trim() || undefined,
        notes: notes.trim() || undefined,
      })
      notifyCartChanged()
      if (order.paymentMethod === 'ZALOPAY' && order.paymentUrl) {
        window.location.assign(order.paymentUrl)
        return
      }
      navigate(`/account/orders/${order.id}`, { replace: true })
    } catch (cause) { setError(getErrorMessage(cause)); setBusy(false) }
  }

  return <StoreLayout>
    <main className="mx-auto max-w-6xl px-4 py-10">
      <p className="eyebrow">Hoàn tất đơn hàng</p>
      <h1 className="mb-8 text-4xl font-bold">Thanh toán</h1>
      {error && <div className="notice error" role="alert">{error}</div>}
      {!cart && <p role="status">Đang tải thông tin thanh toán…</p>}
      {cart && cart.items.length === 0 && <div className="account-card"><p>Giỏ hàng đang trống.</p><Link to="/cart">Quay lại giỏ hàng</Link></div>}
      {cart && cart.items.length > 0 && <form className="checkout-layout" onSubmit={submit}>
        <div className="space-y-6">
          <section className="account-card max-w-none">
            <h2 className="text-2xl font-bold">Địa chỉ giao hàng</h2>
            {addresses.length === 0 && <p className="mt-3 text-sm text-muted">Bạn chưa có địa chỉ. <Link to="/account/addresses">Thêm địa chỉ</Link></p>}
            <div className="mt-4 grid gap-3">
              {addresses.map(address => <label className="choice-card" key={address.id}>
                <input type="radio" name="address" value={address.id} checked={addressId === address.id} onChange={() => setAddressId(address.id)} />
                <span><strong>{address.fullName}</strong> · {address.phone}<br/><small>{address.street}, {address.ward && `${address.ward}, `}{address.district}, {address.province}</small></span>
              </label>)}
            </div>
          </section>
          <section className="account-card max-w-none">
            <h2 className="text-2xl font-bold">Giao hàng và thanh toán</h2>
            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              <Choice label="Tiêu chuẩn" detail={cart.subtotal >= 500_000 ? 'Miễn phí' : '30.000 ₫'} checked={shippingMethod === 'STANDARD'} onChange={() => setShippingMethod('STANDARD')} name="shipping" />
              <Choice label="Nhanh" detail="50.000 ₫" checked={shippingMethod === 'EXPRESS'} onChange={() => setShippingMethod('EXPRESS')} name="shipping" />
              <Choice label="COD" detail="Thanh toán khi nhận hàng" checked={paymentMethod === 'COD'} onChange={() => setPaymentMethod('COD')} name="payment" />
              <Choice label="ZaloPay" detail="Chuyển sang cổng sandbox" checked={paymentMethod === 'ZALOPAY'} onChange={() => setPaymentMethod('ZALOPAY')} name="payment" />
            </div>
            <label className="field"><span>Ghi chú</span><textarea maxLength={1000} value={notes} onChange={event => setNotes(event.target.value)} /></label>
          </section>
        </div>
        <aside className="account-card h-fit max-w-none">
          <h2 className="text-2xl font-bold">Đơn hàng</h2>
          <div className="mt-4 divide-y divide-line">{cart.items.map(item => <div className="flex gap-3 py-3" key={item.id}>
            {item.imageUrl && <img className="h-20 w-16 object-cover" src={item.imageUrl} alt="" />}
            <div className="min-w-0 flex-1"><strong>{item.productName}</strong><p className="text-sm text-muted">{item.quantity} × {money.format(item.unitPrice)}</p></div>
            <strong>{money.format(item.lineTotal)}</strong>
          </div>)}</div>
          <div className="mt-4 flex gap-2"><input className="min-w-0 flex-1 rounded-md border border-line px-3" maxLength={50} placeholder="Mã giảm giá" value={couponCode} onChange={event => setCouponCode(event.target.value)} /><button type="button" className="border border-primary px-3 text-primary" onClick={() => void applyCoupon()}>Áp dụng</button></div>
          <dl className="order-totals"><div><dt>Tạm tính</dt><dd>{money.format(cart.subtotal)}</dd></div><div><dt>Giảm giá</dt><dd>− {money.format(discount)}</dd></div><div><dt>Phí giao hàng</dt><dd>{money.format(shippingFee)}</dd></div><div className="total"><dt>Tổng cộng</dt><dd>{money.format(total)}</dd></div></dl>
          <button className="primary" disabled={busy || !addressId}>{busy ? 'Đang đặt hàng…' : paymentMethod === 'ZALOPAY' ? 'Thanh toán với ZaloPay' : 'Đặt hàng COD'}</button>
        </aside>
      </form>}
    </main>
  </StoreLayout>
}

function Choice({ label, detail, checked, onChange, name }: { label: string; detail: string; checked: boolean; onChange: () => void; name: string }) {
  return <label className="choice-card"><input type="radio" name={name} checked={checked} onChange={onChange} /><span><strong>{label}</strong><br/><small>{detail}</small></span></label>
}
