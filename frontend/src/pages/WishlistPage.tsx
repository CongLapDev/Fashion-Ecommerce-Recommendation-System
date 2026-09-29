import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { wishlistApi } from '../api/commerce'
import { StoreLayout } from '../components/StoreLayout'
import type { Wishlist } from '../types/commerce'
import { getErrorMessage } from '../utils/errors.js'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })

export function WishlistPage() {
  const [wishlist, setWishlist] = useState<Wishlist | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try { setWishlist(await wishlistApi.get()) }
    catch (cause) { setError(getErrorMessage(cause)) }
    finally { setLoading(false) }
  }, [])

  useEffect(() => { void load() }, [load])

  async function remove(productId: string) {
    setBusyId(productId)
    setError('')
    try { await wishlistApi.remove(productId); await load() }
    catch (cause) { setError(getErrorMessage(cause)) }
    finally { setBusyId('') }
  }

  return <StoreLayout><main className="mx-auto min-h-[60vh] max-w-6xl px-5 py-12">
    <div className="mb-10 border-b border-line pb-5"><p className="eyebrow">Đã lưu cho bạn</p><h1 className="text-4xl font-bold">Danh sách yêu thích</h1></div>
    {loading && <p className="muted" role="status">Đang tải danh sách…</p>}
    {error && <div className="notice error" role="alert">{error}</div>}
    {!loading && wishlist?.items.length === 0 && <div className="border border-dashed border-line py-16 text-center"><p className="muted">Bạn chưa lưu sản phẩm nào.</p><Link className="mt-3 inline-block font-semibold text-primary" to="/">Khám phá sản phẩm</Link></div>}
    <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
      {wishlist?.items.map(item => <article key={item.id} className="border border-line bg-white">
        {item.imageUrl ? <img className="aspect-[4/5] w-full object-cover" src={item.imageUrl} alt="" /> : <div className="aspect-[4/5] bg-panel" />}
        <div className="p-5"><h2 className="text-lg font-bold">{item.productName}</h2>{item.minPrice !== null && <p className="mt-2 font-semibold text-primary">Từ {money.format(item.minPrice)}</p>}
          <div className="mt-5 flex items-center justify-between gap-4">{item.slug ? <Link className="font-semibold text-primary" to={`/products/${item.slug}`}>Xem sản phẩm</Link> : <span className="muted">Không còn bán</span>}<button disabled={busyId === item.productId} className="text-button" onClick={() => void remove(item.productId)}>Xóa</button></div>
        </div>
      </article>)}
    </div>
  </main></StoreLayout>
}
