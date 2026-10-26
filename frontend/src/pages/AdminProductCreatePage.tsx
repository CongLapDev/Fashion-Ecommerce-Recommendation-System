import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import type { Product, Variant } from '../types/catalog'
import { button, secondary } from '../components/catalog/catalogForm'
import { ProductFields } from '../components/catalog/ProductFields'
import { DraftImagesEditor } from '../components/catalog/DraftImagesEditor'
import { ProductVariantsEditor } from '../components/catalog/ProductVariantsEditor'
import type { ColorChoice } from '../components/catalog/ColorImageManager'
import { emptyProduct, validateProduct } from '../components/catalog/productFormModel'
import { normalizeAttribute, suggestVariantSku } from '../components/catalog/variantHelpers'
import { useCatalogReferences } from '../hooks/useCatalogReferences'
import { useProductCreation, type DraftPhoto, type DraftVariant } from '../hooks/useProductCreation'
import { useUnsavedCatalogChanges } from '../hooks/useUnsavedCatalogChanges'

export function AdminProductCreatePage() {
  const navigate = useNavigate(), references = useCatalogReferences(), creation = useProductCreation()
  const [value, setValue] = useState(emptyProduct), [photos, setPhotos] = useState<DraftPhoto[]>([]), [variants, setVariants] = useState<DraftVariant[]>([])
  const [errors, setErrors] = useState<Record<string, string>>({}), [imageError, setImageError] = useState(''), [stagingBusy, setStagingBusy] = useState(false)
  const [draftId] = useState(() => crypto.randomUUID())
  const [pendingColors, setPendingColors] = useState<ColorChoice[]>([])
  const photoRef = useRef(photos); photoRef.current = photos
  useEffect(() => () => { photoRef.current.forEach(photo => URL.revokeObjectURL(photo.previewUrl)) }, [])
  const dirty = !creation.completed && (!!pendingColors.length || !!photos.length || !!variants.length || JSON.stringify(value) !== JSON.stringify(emptyProduct) || !!creation.savedProduct)
  useUnsavedCatalogChanges(dirty)
  useEffect(() => {
    if (creation.completed) navigate(`/admin/catalog/products/${creation.completed.id}/edit`, { state: { savedAll: true } })
  }, [creation.completed, navigate])
  const id = creation.savedProduct?.id ?? draftId
  const preview: Product = { id, ...value, basePrice: Number(value.basePrice) || 0, gender: value.gender || undefined,
    category: references.categories.find(item => item.id === value.categoryId) ?? { id: '', name: '', slug: '', sortOrder: 0, active: true },
    brand: references.brands.find(item => item.id === value.brandId) ?? { id: '', name: '', slug: '', active: true },
    tags: [], createdAt: '', avgRating: 0, reviewCount: 0, totalSold: 0,
    images: photos.map((photo, index) => ({ id: photo.key, imageUrl: photo.previewUrl, sortOrder: index, primary: photo.primary })),
    variants: variants.map(draft => ({ ...draft.value, id: draft.key,
      size: draft.value.size ?? undefined, color: draft.value.color ?? undefined, colorHex: draft.value.colorHex ?? undefined,
      imageUrl: draft.value.imageUrl ?? undefined, originalPrice: draft.value.originalPrice ?? undefined,
      sku: creation.savedVariants.get(draft.key)?.variant.sku ?? (draft.automaticSku ? suggestVariantSku(value.name, id, draft.value.color ?? '', draft.value.size ?? '') : draft.value.sku) })) }
  function addFiles(files: File[]) {
    setImageError('')
    const valid = files.filter(file => file.type.startsWith('image/') && file.size > 0 && file.size <= 8 * 1024 * 1024)
    if (valid.length !== files.length) setImageError('Một số tệp không phải ảnh hợp lệ hoặc vượt quá 8 MB; các tệp đó chưa được thêm.')
    const additions = valid.map(file => ({ key: crypto.randomUUID(), file, previewUrl: URL.createObjectURL(file), primary: false }))
    setPhotos(current => [...current, ...additions.map((photo, index) => ({ ...photo, primary: current.length === 0 && index === 0 }))])
  }
  function removePhoto(key: string) {
    const photo = photos.find(photo => photo.key === key)
    if (!photo) return
    if (pendingColors.some(color => color.imageUrl === photo.previewUrl)) { setImageError('Ảnh đang được gán cho màu chưa có biến thể. Hãy đổi ảnh hoặc bỏ màu trước khi bỏ ảnh.'); return }
    if (variants.some(variant => variant.value.imageUrl === photo.previewUrl)) { setImageError('Ảnh đang được gán cho biến thể. Hãy bỏ các biến thể đang dùng ảnh trước khi bỏ ảnh.'); return }
    URL.revokeObjectURL(photo.previewUrl)
    setImageError('')
    setPhotos(current => { const rest = current.filter(photo => photo.key !== key); return rest.some(photo => photo.primary) ? rest : rest.map((photo, index) => ({ ...photo, primary: index === 0 })) })
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const errors = validateProduct(value)
    if (variants.some(variant => !variant.value.sku.trim())) errors.variants = 'Vui lòng nhập SKU cho mọi biến thể trong danh sách.'
    const skus = preview.variants.map(variant => variant.sku.trim().toUpperCase())
    if (new Set(skus).size !== skus.length) errors.variants = 'Danh sách có mã SKU trùng nhau. Hãy sửa mã trước khi lưu.'
    const target = (event.nativeEvent as SubmitEvent).submitter?.getAttribute('data-status') === 'ACTIVE' ? 'ACTIVE' : 'DRAFT'
    if (target === 'ACTIVE' && (!photos.some(photo => photo.primary) || !variants.some(variant => variant.value.active))) errors.publishing = 'Cần ảnh chính và ít nhất một biến thể kích hoạt để mở bán.'
    setErrors(errors)
    if (Object.keys(errors).length) return
    void creation.save(value, photos, variants, target)
  }
  const blocked = creation.busy || stagingBusy || references.loading || !!references.error
  const ready = photos.some(photo => photo.primary) && variants.some(variant => variant.value.active)
  return <main className="mx-auto max-w-6xl space-y-6 p-5 sm:p-8">
    <header style={{ top: 'var(--admin-topbar-height, 49px)' }} className="sticky z-20 -mx-5 space-y-3 border-b border-line bg-canvas px-5 py-4 sm:-mx-8 sm:px-8">
      <Link className="text-sm text-primary underline" to="/admin/catalog">← Quay lại danh sách</Link>
      <h1 className="text-3xl font-bold">Thêm sản phẩm mới</h1><p className="text-sm text-muted">Nhập thông tin, chọn ảnh và chuẩn bị biến thể ngay trên trang này; lưu một lần khi đã sẵn sàng.</p>
      <div className="flex flex-wrap gap-3"><button form="catalog-product-create" data-status="DRAFT" className={secondary} disabled={blocked}>Lưu bản nháp</button>
        <button form="catalog-product-create" data-status="ACTIVE" className={button} disabled={blocked || !ready}>Lưu và mở bán</button></div>
      {creation.busy && <p role="status" className="text-sm text-primary">{creation.step}</p>}
      {creation.savedProduct && !creation.completed && <p className="text-sm text-muted">Đã có bản nháp trên hệ thống. Các phần đã lưu được giữ lại khi thử lại. <Link className="text-primary underline" to={`/admin/catalog/products/${id}/edit`}>Mở bản nháp</Link></p>}
    </header>
    <section id="basic" className="space-y-4 rounded-lg border border-line bg-white p-5 sm:p-6"><h2 className="text-xl font-bold">Thông tin cơ bản</h2>
      {references.error && <p role="alert" className="text-sm text-accent">{references.error} <button type="button" className="underline" onClick={() => void references.reload().catch(() => {})}>Thử lại</button></p>}
      <form id="catalog-product-create" onSubmit={submit}><ProductFields value={value} onChange={setValue} {...references} errors={{ ...errors, ...creation.errors }} disabled={blocked} /></form>
      {creation.errors.basic && <p role="alert" className="text-sm text-accent">{creation.errors.basic}</p>}
    </section>
    <DraftImagesEditor photos={photos} saved={creation.savedImages} busy={creation.busy} error={imageError || creation.errors.images || ''} onFiles={addFiles}
      onPrimary={key => setPhotos(current => current.map(photo => ({ ...photo, primary: photo.key === key })))} onRemove={removePhoto} />
    <fieldset className="min-w-0" disabled={creation.busy}>
      <ProductVariantsEditor product={preview} reload={async () => {}} onBusy={setStagingBusy} stagedIds={new Set(creation.savedVariants.keys())} onPendingColorsChange={setPendingColors} hideFallbackColor
        onStage={async (payload, automaticSku) => {
          const key = crypto.randomUUID()
          setVariants(current => [...current, { key, value: payload, automaticSku }])
          return { ...payload, id: key, color: payload.color ?? undefined, colorHex: payload.colorHex ?? undefined, size: payload.size ?? undefined, originalPrice: payload.originalPrice ?? undefined, imageUrl: payload.imageUrl ?? undefined } satisfies Variant
        }}
        onStageToggle={async variant => { setVariants(current => current.map(draft => draft.key === variant.id ? { ...draft, value: { ...draft.value, active: !draft.value.active } } : draft)) }}
        onStageRemove={variant => setVariants(current => current.filter(draft => draft.key !== variant.id))}
        onStageColorImage={async (color, url) => { setVariants(current => current.map(draft => normalizeAttribute(draft.value.color) === normalizeAttribute(color) ? { ...draft, value: { ...draft.value, imageUrl: url || null } } : draft)) }}
        onStageSku={(variant, sku) => setVariants(current => current.map(draft => draft.key === variant.id ? { ...draft, automaticSku: false, value: { ...draft.value, sku } } : draft))} />
      <p className="mt-2 text-xs text-muted">Các biến thể trong danh sách sẽ được lưu khi nhấn nút lưu sản phẩm. Mã gợi ý dùng ID sản phẩm thật khi lưu; mã tự sửa được giữ nguyên.</p>
      {(errors.variants || creation.errors.variants) && <p role="alert" className="mt-2 text-sm text-accent">{errors.variants || creation.errors.variants}</p>}
    </fieldset>
    <section id="publishing" className="space-y-3 rounded-lg border border-line bg-white p-5 sm:p-6"><h2 className="text-xl font-bold">Xuất bản</h2>
      <p className="text-sm">{photos.some(photo => photo.primary) ? '✓' : '○'} Có ảnh chính</p><p className="text-sm">{variants.some(variant => variant.value.active) ? '✓' : '○'} Có biến thể kích hoạt</p>
      <p className="text-xs text-muted">Sản phẩm luôn được tạo ở trạng thái nháp; chỉ mở bán sau khi ảnh và biến thể đã lưu thành công. Nếu một bước lỗi, các phần đã lưu vẫn được giữ lại.</p>
      {(errors.publishing || creation.errors.publishing) && <p role="alert" className="text-sm text-accent">{errors.publishing || creation.errors.publishing}</p>}
    </section>
  </main>
}
