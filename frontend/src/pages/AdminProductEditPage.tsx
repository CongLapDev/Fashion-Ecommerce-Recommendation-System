import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useLocation, useParams } from 'react-router-dom'
import { adminCatalogApi } from '../api/catalog'
import type { Product } from '../types/catalog'
import { button, catalogError, catalogErrorField, input } from '../components/catalog/catalogForm'
import { ProductFields } from '../components/catalog/ProductFields'
import { ProductImagesEditor } from '../components/catalog/ProductImagesEditor'
import { ProductVariantsEditor } from '../components/catalog/ProductVariantsEditor'
import type { ColorChoice } from '../components/catalog/ColorImageManager'
import { ProductStatusBadge } from '../components/catalog/ProductStatusBadge'
import { productFormValue, productPayload, validateProduct, type ProductFormValue } from '../components/catalog/productFormModel'
import { useCatalogReferences } from '../hooks/useCatalogReferences'
import { useUnsavedCatalogChanges } from '../hooks/useUnsavedCatalogChanges'

const sections = [['basic', 'Thông tin cơ bản'], ['images', 'Hình ảnh'], ['variants', 'Biến thể'], ['publishing', 'Xuất bản']]
export function AdminProductEditPage() {
  const { id = '' } = useParams(), location = useLocation(), references = useCatalogReferences()
  const [product, setProduct] = useState<Product | null>(null), [value, setValue] = useState<ProductFormValue | null>(null)
  const [baseline, setBaseline] = useState(''), [loading, setLoading] = useState(true), [loadError, setLoadError] = useState('')
  const [busy, setBusy] = useState(false), [assetBusy, setAssetBusy] = useState(false)
  const [pendingColors, setPendingColors] = useState<ColorChoice[]>([])
  const [error, setError] = useState(''), [errors, setErrors] = useState<Record<string, string>>({})
  const [notice, setNotice] = useState(location.state?.savedAll ? 'Đã lưu sản phẩm, hình ảnh và biến thể.' : location.state?.created ? 'Đã tạo bản nháp. Hãy bổ sung ảnh và biến thể trước khi mở bán.' : '')
  const currentId = useRef(id); currentId.current = id
  const load = useCallback(async () => {
    setLoading(true); setLoadError('')
    try {
      const product = await adminCatalogApi.product(id)
      if (currentId.current !== id) return
      setProduct(product); setValue(productFormValue(product)); setBaseline(JSON.stringify(productFormValue(product)))
      if (product.status !== 'DRAFT' && !location.state?.savedAll) setNotice('')
    } catch (cause) { if (currentId.current === id) setLoadError(catalogError(cause)) }
    finally { if (currentId.current === id) setLoading(false) }
  }, [id, location.state?.savedAll])
  useEffect(() => { void load() }, [load])
  useEffect(() => {
    if (!loading && location.hash) document.getElementById(location.hash.slice(1))?.scrollIntoView?.({ block: 'start' })
  }, [loading, location.hash])
  const reloadAssets = useCallback(async () => {
    const fresh = await adminCatalogApi.product(id)
    if (currentId.current === id) setProduct(previous => previous ? { ...previous, images: fresh.images, variants: fresh.variants } : fresh)
  }, [id])
  const dirty = !!value && JSON.stringify(value) !== baseline
  useUnsavedCatalogChanges((dirty || !!pendingColors.length) && !busy)
  const imagesReady = !!product?.images.length && product.images.some(image => image.primary)
  const variantsReady = !!product?.variants.some(variant => variant.active)
  const ready = imagesReady && variantsReady
  const publishingBlocked = value?.status === 'ACTIVE' && product?.status !== 'ACTIVE' && !ready
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!value || !product) return
    setError(''); const errors = validateProduct(value); setErrors(errors)
    if (Object.keys(errors).length) { document.getElementById('basic')?.scrollIntoView?.(); return }
    if (publishingBlocked) { setError('Cần tối thiểu 1 ảnh chính và 1 biến thể đang kích hoạt để mở bán.'); return }
    setBusy(true)
    try {
      const saved = await adminCatalogApi.saveProduct(productPayload(value), id)
      setProduct(saved); setValue(productFormValue(saved)); setBaseline(JSON.stringify(productFormValue(saved)))
      setNotice('Đã lưu thay đổi sản phẩm.')
    } catch (cause) {
      const field = catalogErrorField(cause)
      if (field) { setErrors({ [field]: catalogError(cause) }); document.getElementById('basic')?.scrollIntoView?.() }
      else setError(catalogError(cause))
    } finally { setBusy(false) }
  }
  if (loading) return <p role="status" className="p-8">Đang tải sản phẩm…</p>
  if (loadError || !product || !value) return <main className="space-y-4 p-8"><Link className="text-primary underline" to="/admin/catalog">← Quay lại danh sách</Link>
    <p role="alert" className="text-sm text-accent">{loadError || 'Không tìm thấy sản phẩm.'}</p><button className={button} onClick={() => void load()}>Thử lại</button></main>
  return <main className="mx-auto max-w-7xl px-5 pb-10 sm:px-8">
    <header style={{ top: 'var(--admin-topbar-height, 49px)' }} className="sticky z-20 -mx-5 mb-6 border-b border-line bg-canvas px-5 py-4 sm:-mx-8 sm:px-8">
      <Link to="/admin/catalog" className="text-sm text-primary underline">← Quay lại danh sách</Link>
      <div className="mt-3 flex flex-wrap items-center justify-between gap-3"><div className="min-w-0"><h1 className="break-words text-2xl font-bold">{product.name}</h1>
        <div className="mt-2 flex items-center gap-3"><ProductStatusBadge status={product.status} />{dirty && <span className="text-xs text-accent">Có thay đổi chưa lưu</span>}</div></div>
        <button form="catalog-product-edit" className={button} disabled={busy || assetBusy || references.loading || !!references.error || !!publishingBlocked}>{busy ? 'Đang lưu…' : 'Lưu thay đổi'}</button></div>
      {notice && <p role="status" className="mt-3 text-sm text-primary">{notice}</p>}
      {error && <p role="alert" className="mt-3 text-sm text-accent">{error}</p>}
    </header>
    <div className="grid min-w-0 gap-6 lg:grid-cols-[160px_minmax(0,1fr)]">
      <nav aria-label="Các phần sản phẩm" className="flex gap-2 overflow-x-auto lg:sticky lg:top-40 lg:self-start lg:flex-col">
        {sections.map(([key, label]) => <a className="whitespace-nowrap rounded-md border border-line bg-white px-3 py-2 text-sm font-semibold text-primary hover:bg-primary-soft" href={`#${key}`} key={key}
          onClick={event => {
            if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return
            event.preventDefault(); window.history.replaceState(window.history.state, '', `#${key}`)
            document.getElementById(key)?.scrollIntoView?.({ block: 'start' })
          }}>{label}</a>)}
      </nav>
      <div className="min-w-0 space-y-6">
        <section id="basic" className="scroll-mt-40 space-y-4 rounded-lg border border-line bg-white p-5 sm:p-6"><h2 className="text-xl font-bold">Thông tin cơ bản</h2>
          {references.error && <p role="alert" className="text-sm text-accent">{references.error} <button className="underline" onClick={() => void references.reload().catch(() => {})}>Thử lại</button></p>}
          <form id="catalog-product-edit" onSubmit={submit}><ProductFields value={value} onChange={setValue} {...references} errors={errors} disabled={busy || assetBusy || references.loading} /></form>
        </section>
        <fieldset disabled={busy || assetBusy} className="min-w-0 space-y-6">
          <ProductImagesEditor key={`${id}-images`} product={product} reload={reloadAssets} onBusy={setAssetBusy} pendingColorImages={pendingColors.map(color => color.imageUrl)} />
          <ProductVariantsEditor key={`${id}-variants`} product={product} reload={reloadAssets} onBusy={setAssetBusy} onPendingColorsChange={setPendingColors} />
        </fieldset>
        <section id="publishing" className="scroll-mt-40 space-y-4 rounded-lg border border-line bg-white p-5 sm:p-6"><h2 className="text-xl font-bold">Xuất bản</h2>
          <ul className="space-y-2 text-sm"><li>{imagesReady ? '✓' : '○'} Có ít nhất 1 ảnh và đã chọn ảnh chính.</li><li>{variantsReady ? '✓' : '○'} Có ít nhất 1 biến thể đang kích hoạt.</li></ul>
          {!ready && <p className="text-sm text-muted" id="publishing-reason">Cần tối thiểu 1 ảnh chính và 1 biến thể đang kích hoạt để mở bán.</p>}
          {product.status === 'ACTIVE' && !ready && <p role="status" className="rounded-md border border-earth/30 bg-earth/10 p-3 text-sm text-earth">Sản phẩm đang bán nhưng thiếu ảnh chính hoặc biến thể kích hoạt. Hãy bổ sung để khách có thể mua hàng. Bạn vẫn có thể lưu thông tin cơ bản.</p>}
          <label className="grid gap-2 text-sm font-semibold">Trạng thái sản phẩm<select className={input} value={value.status} disabled={busy || assetBusy} aria-describedby={!ready ? 'publishing-reason' : undefined}
            onChange={e => setValue({ ...value, status: e.target.value as Product['status'] })}>
            <option value="DRAFT">Nháp</option><option value="ACTIVE" disabled={!ready && product.status !== 'ACTIVE'} title={!ready ? 'Cần tối thiểu 1 ảnh chính và 1 biến thể đang kích hoạt để mở bán' : undefined}>Đang bán</option>
            <option value="INACTIVE">Tạm ngừng</option><option value="DISCONTINUED">Ngừng hẳn</option>
          </select></label>
          <p className="text-xs text-muted">Chọn trạng thái rồi nhấn “Lưu thay đổi” để áp dụng.</p>
        </section>
      </div>
    </div>
  </main>
}
