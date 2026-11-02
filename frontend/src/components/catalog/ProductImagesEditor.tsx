import { useEffect, useState, type FormEvent } from 'react'
import { adminCatalogApi } from '../../api/catalog'
import type { Product, ProductImage } from '../../types/catalog'
import { button, catalogError, input, secondary } from './catalogForm'

function ImageCard({ image, busy, onUpdate, onDelete }: {
  image: ProductImage; busy: boolean; onUpdate: (order: number, primary: boolean) => void; onDelete: () => void
}) {
  const [order, setOrder] = useState(String(image.sortOrder))
  useEffect(() => { setOrder(String(image.sortOrder)) }, [image.sortOrder])
  return <div className="overflow-hidden rounded-md border border-line bg-white">
    <div className="relative"><img src={image.imageUrl} alt="Ảnh sản phẩm" loading="lazy" className="aspect-[3/4] w-full object-cover" />
      {image.primary && <span className="absolute left-2 top-2 rounded-sm bg-primary px-2 py-1 text-xs font-semibold text-white">Ảnh chính</span>}</div>
    <div className="grid gap-3 p-3 text-sm">
      {!image.primary && <button type="button" disabled={busy} className="text-left font-semibold text-primary underline" onClick={() => onUpdate(image.sortOrder, true)}>Đặt làm ảnh chính</button>}
      <form onSubmit={e => { e.preventDefault(); onUpdate(Number(order), image.primary) }} className="grid gap-2">
        <label className="grid gap-1">Thứ tự hiển thị<input className={input} type="number" min="0" step="1" required value={order} disabled={busy} onChange={e => setOrder(e.target.value)} /></label>
        <button disabled={busy || Number(order) === image.sortOrder} className={`${secondary} text-xs`}>Lưu thứ tự</button>
      </form>
      <button type="button" disabled={busy} className="text-left text-accent underline" onClick={onDelete}>Xóa ảnh</button>
    </div>
  </div>
}

export function ProductImagesEditor({ product, reload, onBusy, pendingColorImages = [] }: { product: Product; reload: () => Promise<void>; onBusy: (busy: boolean) => void; pendingColorImages?: string[] }) {
  const [file, setFile] = useState<File | null>(null), [preview, setPreview] = useState('')
  const [busy, setBusy] = useState(false), [error, setError] = useState(''), [notice, setNotice] = useState('')
  useEffect(() => {
    if (!file) { setPreview(''); return }
    const url = URL.createObjectURL(file); setPreview(url)
    return () => URL.revokeObjectURL(url)
  }, [file])
  async function run(action: () => Promise<unknown>, message: string) {
    setBusy(true); onBusy(true); setError(''); setNotice('')
    try { await action(); await reload(); setNotice(message) }
    catch (cause) { setError(catalogError(cause)) }
    finally { setBusy(false); onBusy(false) }
  }
  async function upload(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!file) { setError('Vui lòng chọn ảnh để tải lên.'); return }
    if (!file.type.startsWith('image/')) { setError('Vui lòng chọn tệp ảnh hợp lệ.'); return }
    if (file.size > 8 * 1024 * 1024) { setError('Ảnh sản phẩm không được vượt quá 8 MB.'); return }
    const form = event.currentTarget
    await run(async () => {
      await adminCatalogApi.uploadImage(product.id, file, Math.max(-1, ...product.images.map(image => image.sortOrder)) + 1, !product.images.some(image => image.primary))
      setFile(null); form.reset()
    }, 'Đã tải ảnh sản phẩm.')
  }
  return <section id="images" className="scroll-mt-28 space-y-4 rounded-lg border border-line bg-white p-5 sm:p-6">
    <h2 className="text-xl font-bold">Hình ảnh</h2><p className="text-sm text-muted">Ảnh JPG, PNG hoặc định dạng ảnh hợp lệ, tối đa 8 MB. Ảnh đầu tiên được đặt làm ảnh chính.</p>
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">{[...product.images].sort((a, b) => a.sortOrder - b.sortOrder).map(image =>
      <ImageCard key={image.id} image={image} busy={busy} onUpdate={(order, primary) => void run(() => adminCatalogApi.updateImage(product.id, image.id, order, primary), 'Đã cập nhật ảnh.')}
        onDelete={() => {
          if (pendingColorImages.includes(image.imageUrl)) { setError('Ảnh đang được dùng cho màu chưa có biến thể. Hãy đổi ảnh hoặc bỏ màu trước khi xóa.'); return }
          if (product.variants.some(variant => variant.imageUrl === image.imageUrl)) { setError('Ảnh đang được dùng làm đại diện biến thể. Hãy đổi hoặc bỏ ảnh đại diện của màu trước khi xóa.'); return }
          if (confirm('Xóa ảnh sản phẩm này?')) void run(() => adminCatalogApi.deleteImage(product.id, image.id), 'Đã xóa ảnh.')
        }} />)}</div>
    {!product.images.length && <p className="text-sm text-muted">Chưa có ảnh sản phẩm.</p>}
    <form onSubmit={upload} className="space-y-3 border-t border-line pt-4">
      <label className="flex cursor-pointer flex-wrap items-center gap-3 text-sm font-semibold"><span className={secondary}>Chọn ảnh</span>
        <input className="sr-only" aria-label="Chọn ảnh" type="file" accept="image/*" disabled={busy} onChange={e => { setFile(e.target.files?.[0] ?? null); setError('') }} />
        <span className="break-all font-normal text-muted">{file?.name ?? 'Chưa chọn tệp ảnh'}</span></label>
      {preview && <img src={preview} alt="Ảnh xem trước khi tải" className="h-40 w-32 rounded-md object-cover" />}
      <button className={button} disabled={busy || !file}>{busy ? 'Đang xử lý ảnh…' : 'Tải lên'}</button>
      {error && <p role="alert" className="text-sm text-accent">{error}</p>}{notice && <p role="status" className="text-sm text-primary">{notice}</p>}
    </form>
  </section>
}
