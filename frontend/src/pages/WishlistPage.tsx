import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import { catalogApi } from '../api/catalog'
import { wishlistApi } from '../api/commerce'
import { StoreLayout } from '../components/StoreLayout'
import type { Wishlist } from '../types/commerce'
import { getErrorMessage } from '../utils/errors.js'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
type ProductStatus = 'active' | 'inactive' | 'unknown'

export function WishlistPage() {
  const [wishlist, setWishlist] = useState<Wishlist | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState('')
  const [productStatuses, setProductStatuses] = useState<Record<string, ProductStatus>>({})

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const nextWishlist = await wishlistApi.get()
      setWishlist(nextWishlist)
      const checks = await Promise.all(nextWishlist.items.map(async item => {
        if (!item.slug) return [item.productId, 'inactive', null] as const
        try {
          await catalogApi.detail(item.slug)
          return [item.productId, 'active', null] as const
        } catch (cause) {
          if (cause instanceof ApiError && cause.code === 'CATALOG_PRODUCT_NOT_FOUND') {
            return [item.productId, 'inactive', null] as const
          }
          return [item.productId, 'unknown', cause] as const
        }
      }))
      setProductStatuses(Object.fromEntries(checks.map(([productId, status]) => [productId, status])))
      const checkError = checks.find(([, , cause]) => cause !== null)?.[2]
      if (checkError) setError(getErrorMessage(checkError))
    }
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
      {wishlist?.items.map(item => {
        const status = productStatuses[item.productId] ?? 'unknown'
        const productPath = item.slug ? `/products/${item.slug}` : ''
        const image = item.imageUrl
          ? <img className="aspect-[4/5] w-full object-cover" src={item.imageUrl} alt={item.productName} />
          : <div className="aspect-[4/5] bg-panel" />
        return <article key={item.id} className="border border-line bg-white">
        {status === 'active' ? <Link to={productPath} aria-label={`Xem ${item.productName}`}>{image}</Link> : image}
        <div className="p-5">{status === 'active'
          ? <h2 className="text-lg font-bold"><Link className="text-ink no-underline hover:text-primary" to={productPath}>{item.productName}</Link></h2>
          : <h2 className="text-lg font-bold">{item.productName}</h2>}
          {item.minPrice !== null && <p className="mt-2 font-semibold text-primary">Từ {money.format(item.minPrice)}</p>}
          <div className="mt-5 flex items-center justify-between gap-4">{status === 'active'
            ? <Link className="bg-primary px-4 py-2.5 text-sm font-bold uppercase tracking-wide text-white no-underline transition-colors hover:bg-primary-dark" to={productPath}>Chọn biến thể</Link>
            : <button type="button" disabled className="cursor-not-allowed border border-line bg-panel px-4 py-2.5 text-sm font-bold uppercase tracking-wide text-muted">{status === 'inactive' ? 'Ngừng kinh doanh' : 'Không thể kiểm tra'}</button>}
            <button disabled={busyId === item.productId} className="text-button" onClick={() => void remove(item.productId)}>Xóa</button></div>
        </div>
      </article>})}
    </div>
  </main></StoreLayout>
}
