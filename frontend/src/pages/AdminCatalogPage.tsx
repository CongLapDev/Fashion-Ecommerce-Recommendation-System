import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { adminCatalogApi } from '../api/catalog'
import { CatalogTabs } from '../components/catalog/CatalogTabs'
import { button, catalogError } from '../components/catalog/catalogForm'
import { ProductStatusBadge } from '../components/catalog/ProductStatusBadge'
import type { Page, Product } from '../types/catalog'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
export function AdminCatalogPage() {
  const navigate = useNavigate()
  const [data, setData] = useState<Page<Product> | null>(null), [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true), [error, setError] = useState(''), [busy, setBusy] = useState<string>()
  const [notice, setNotice] = useState('')
  const load = useCallback(async () => {
    setLoading(true); setError('')
    try { setData(await adminCatalogApi.products(page, 20)) }
    catch (cause) { setError(catalogError(cause)) }
    finally { setLoading(false) }
  }, [page])
  useEffect(() => { void load() }, [load])
  return <main className="mx-auto max-w-7xl space-y-6 p-5 sm:p-8">
    <header className="flex flex-wrap items-center justify-between gap-4"><div><h1 className="text-3xl font-bold">Sản phẩm</h1>
      <p className="mt-2 text-sm text-muted">{data?.totalElements ?? 0} sản phẩm · Quản lý nội dung, ảnh và biến thể</p></div>
      <Link className={button} to="/admin/catalog/products/new">+ Thêm sản phẩm</Link></header>
    <CatalogTabs />{notice && <p role="status" className="text-sm text-primary">{notice}</p>}
    <section className="overflow-x-auto rounded-lg border border-line bg-white" aria-label="Danh sách sản phẩm">
      {error && <p role="alert" className="p-4 text-sm text-accent">{error} <button onClick={() => void load()} className="underline">Thử lại</button></p>}
      {loading ? <p role="status" className="p-5">Đang tải sản phẩm…</p> : <table className="w-full min-w-[780px] text-left text-sm">
        <thead className="bg-panel text-muted"><tr>{['Ảnh', 'Tên & Slug', 'Danh mục', 'Trạng thái', 'Số biến thể', 'Giá gốc', 'Thao tác'].map(label => <th key={label} className="p-4">{label}</th>)}</tr></thead>
        <tbody className="divide-y divide-line">{data?.content.map(product => {
          const path = `/admin/catalog/products/${product.id}/edit`, image = product.images.find(item => item.primary) ?? product.images[0]
          return <tr key={product.id} onClick={event => { if (!(event.target as HTMLElement).closest('a,button')) navigate(path) }} className="cursor-pointer hover:bg-panel/50">
            <td className="p-4">{image ? <img src={image.imageUrl} alt="" className="h-16 w-12 rounded object-cover" loading="lazy" /> : <span className="text-xs text-muted">Chưa có ảnh</span>}</td>
            <td className="p-4"><Link to={path} className="font-semibold text-ink">{product.name}</Link><p className="mt-1 text-xs text-muted">{product.slug}</p>
              {!image && <p className="mt-1 text-xs text-accent">Chưa có ảnh</p>}{!product.variants.length && <p className="mt-1 text-xs text-accent">Chưa có biến thể</p>}</td>
            <td className="p-4">{product.category.name}</td><td className="p-4"><ProductStatusBadge status={product.status} /></td>
            <td className="p-4">{product.variants.length}</td><td className="whitespace-nowrap p-4 tabular-nums">{money.format(product.basePrice)}</td>
            <td className="p-4"><div className="flex gap-3"><Link to={path} className="text-primary underline">Sửa</Link>
              <button disabled={!!busy || product.status === 'DISCONTINUED'} className="text-accent underline disabled:opacity-50" onClick={async () => {
                if (!confirm(`Ngừng hẳn sản phẩm “${product.name}”?`)) return
                setBusy(product.id); setError('')
                try { await adminCatalogApi.deleteProduct(product.id); setNotice('Đã ngừng bán sản phẩm.'); await load() }
                catch (cause) { setError(catalogError(cause)) } finally { setBusy(undefined) }
              }}>Ngừng bán</button></div></td>
          </tr>
        })}</tbody>
      </table>}
      {!loading && data && !data.content.length && <p className="p-5 text-muted">Chưa có sản phẩm. Hãy tạo bản nháp đầu tiên.</p>}
    </section>
    {data && data.totalPages > 1 && <nav className="flex items-center justify-between gap-3" aria-label="Phân trang sản phẩm quản trị">
      <button className="rounded-md border border-line px-4 py-2 disabled:opacity-40" disabled={loading || page === 0} onClick={() => setPage(value => value - 1)}>Trang trước</button>
      <span>Trang {page + 1} / {data.totalPages}</span><button className="rounded-md border border-line px-4 py-2 disabled:opacity-40" disabled={loading || data.last} onClick={() => setPage(value => value + 1)}>Trang sau</button>
    </nav>}
  </main>
}
