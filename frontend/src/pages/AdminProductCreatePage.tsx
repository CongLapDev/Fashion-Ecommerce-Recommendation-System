import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { adminCatalogApi } from '../api/catalog'
import { button, catalogError, catalogErrorField, secondary } from '../components/catalog/catalogForm'
import { ProductFields } from '../components/catalog/ProductFields'
import { ProductStatusBadge } from '../components/catalog/ProductStatusBadge'
import { emptyProduct, productPayload, validateProduct } from '../components/catalog/productFormModel'
import { useCatalogReferences } from '../hooks/useCatalogReferences'
import { useUnsavedCatalogChanges } from '../hooks/useUnsavedCatalogChanges'

export function AdminProductCreatePage() {
  const navigate = useNavigate(), references = useCatalogReferences()
  const [value, setValue] = useState(emptyProduct), [busy, setBusy] = useState(false), [saved, setSaved] = useState(false)
  const [error, setError] = useState(''), [errors, setErrors] = useState<Record<string, string>>({})
  useUnsavedCatalogChanges(!saved && !busy && JSON.stringify(value) !== JSON.stringify(emptyProduct))
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setError('')
    const errors = validateProduct(value); setErrors(errors)
    if (Object.keys(errors).length) return
    setBusy(true)
    try {
      const product = await adminCatalogApi.saveProduct({ ...productPayload(value), status: 'DRAFT' })
      setSaved(true)
      navigate(`/admin/catalog/products/${product.id}/edit#images`, { state: { created: true } })
    } catch (cause) {
      const field = catalogErrorField(cause)
      if (field) setErrors({ [field]: catalogError(cause) }); else setError(catalogError(cause))
    } finally { setBusy(false) }
  }
  return <main className="mx-auto max-w-5xl space-y-6 p-5 sm:p-8">
    <Link className="text-sm text-primary underline" to="/admin/catalog">← Quay lại danh sách</Link>
    <header><h1 className="text-3xl font-bold">Thêm sản phẩm mới</h1><p className="mt-2 text-sm text-muted">Lưu bản nháp trước, sau đó bổ sung ảnh và biến thể để mở bán.</p></header>
    <form onSubmit={submit} className="space-y-6 rounded-lg border border-line bg-white p-5 sm:p-7">
      <div className="flex items-center gap-3 text-sm">Trạng thái <ProductStatusBadge status="DRAFT" /></div>
      {references.error && <p role="alert" className="text-sm text-accent">{references.error} <button type="button" className="underline" onClick={() => void references.reload().catch(() => {})}>Thử lại</button></p>}
      <ProductFields value={value} onChange={setValue} {...references} errors={errors} disabled={busy || references.loading} />
      {error && <p role="alert" className="text-sm text-accent">{error}</p>}
      <footer className="flex flex-wrap justify-end gap-3 border-t border-line pt-5"><Link className={secondary} to="/admin/catalog">Hủy</Link>
        <button className={button} disabled={busy || references.loading || !!references.error}>{busy ? 'Đang lưu…' : 'Lưu và tiếp tục →'}</button></footer>
    </form>
  </main>
}
