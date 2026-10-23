import { useRef, useState } from 'react'
import { adminCatalogApi } from '../api/catalog'
import type { Product, ProductImage, Variant } from '../types/catalog'
import { catalogError, catalogErrorField } from '../components/catalog/catalogForm'
import { productPayload, type ProductFormValue } from '../components/catalog/productFormModel'
import { variantPayload, type VariantInput } from '../components/catalog/variantImageHelpers'
import { suggestVariantSku } from '../components/catalog/variantHelpers'

export type DraftPhoto = { key: string; file: File; previewUrl: string; primary: boolean }
export type DraftVariant = { key: string; value: VariantInput; automaticSku: boolean }
type SavedVariant = { variant: Variant; payload: VariantInput }

/** Checkpoint every acknowledged API result; retries use existing IDs rather than recreate assets. */
export function useProductCreation() {
  const productId = useRef<string>()
  const imageReceipts = useRef(new Map<string, ProductImage>())
  const variantReceipts = useRef(new Map<string, SavedVariant>())
  const running = useRef(false)
  const [savedProduct, setSavedProduct] = useState<Product | null>(null)
  const [savedImages, setSavedImages] = useState(new Map<string, ProductImage>())
  const [savedVariants, setSavedVariants] = useState(new Map<string, SavedVariant>())
  const [busy, setBusy] = useState(false), [step, setStep] = useState('')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [completed, setCompleted] = useState<Product | null>(null)
  function recordImage(key: string, image: ProductImage) {
    if (image.primary) for (const [otherKey, other] of imageReceipts.current) imageReceipts.current.set(otherKey, { ...other, primary: false })
    imageReceipts.current.set(key, image); setSavedImages(new Map(imageReceipts.current))
  }

  async function save(value: ProductFormValue, photos: DraftPhoto[], variants: DraftVariant[], status: 'DRAFT' | 'ACTIVE') {
    if (running.current) return
    running.current = true; setBusy(true); setErrors({})
    let section = 'basic'
    try {
      setStep('Đang lưu thông tin sản phẩm…')
      const product = await adminCatalogApi.saveProduct({ ...productPayload(value), status: 'DRAFT' }, productId.current)
      productId.current = product.id; setSavedProduct(product)
      section = 'images'
      for (let index = 0; index < photos.length; index++) {
        const photo = photos[index]
        if (imageReceipts.current.has(photo.key)) continue
        setStep(`Đang tải ảnh ${index + 1}/${photos.length}: ${photo.file.name}`)
        const image = await adminCatalogApi.uploadImage(product.id, photo.file, index, photo.primary)
        recordImage(photo.key, image)
      }
      const primary = photos.find(photo => photo.primary)
      if (primary) {
        const image = imageReceipts.current.get(primary.key)!
        if (!image.primary) {
          const updated = await adminCatalogApi.updateImage(product.id, image.id, image.sortOrder, true)
          recordImage(primary.key, updated)
        }
      }
      section = 'variants'
      const remote = await adminCatalogApi.product(product.id)
      for (let index = 0; index < variants.length; index++) {
        const draft = variants[index], previous = variantReceipts.current.get(draft.key)
        const photo = photos.find(photo => photo.previewUrl === draft.value.imageUrl)
        const imageUrl = photo ? imageReceipts.current.get(photo.key)!.imageUrl : draft.value.imageUrl
        if (imageUrl?.startsWith('blob:')) throw new Error('Unresolved local image')
        const payload: VariantInput = { ...draft.value, imageUrl,
          sku: previous?.variant.sku ?? (draft.automaticSku ? suggestVariantSku(value.name, product.id, draft.value.color ?? '', draft.value.size ?? '') : draft.value.sku) }
        if (previous && JSON.stringify(previous.payload) === JSON.stringify(payload)) continue
        // A committed SKU may have lost its HTTP response; reconcile only an exact payload on this product.
        const found = !previous && remote.variants.find(variant => variant.sku.toUpperCase() === payload.sku.toUpperCase())
        if (found && Object.entries(payload).every(([key, value]) => variantPayload(found)[key as keyof VariantInput] === value)) {
          variantReceipts.current.set(draft.key, { variant: found, payload }); setSavedVariants(new Map(variantReceipts.current)); continue
        }
        setStep(`Đang lưu biến thể ${index + 1}/${variants.length}: ${payload.sku}`)
        const saved = await adminCatalogApi.saveVariant(product.id, payload, previous?.variant.id)
        variantReceipts.current.set(draft.key, { variant: saved, payload }); setSavedVariants(new Map(variantReceipts.current))
      }
      section = 'publishing'; setStep(status === 'ACTIVE' ? 'Đang kiểm tra và mở bán…' : 'Đang hoàn tất bản nháp…')
      const fresh = await adminCatalogApi.product(product.id)
      if (status === 'ACTIVE' && (!fresh.images.some(image => image.primary) || !fresh.variants.some(variant => variant.active))) {
        setErrors({ publishing: 'Chưa đủ ảnh chính và biến thể kích hoạt để mở bán. Sản phẩm vẫn được giữ ở bản nháp.' }); return
      }
      const finished = status === 'ACTIVE' ? await adminCatalogApi.saveProduct({ ...productPayload(value), status: 'ACTIVE' }, product.id) : fresh
      setCompleted(finished)
    } catch (cause) {
      const field = section === 'basic' ? catalogErrorField(cause) : undefined
      setErrors({ [field ?? section]: `${catalogError(cause)}${productId.current ? ' Phần đã lưu được giữ lại. Nhấn lưu để thử lại bước chưa hoàn tất.' : ''}` })
    } finally { running.current = false; setBusy(false) }
  }
  return { save, savedProduct, savedImages, savedVariants, completed, busy, step, errors }
}
