import type { DraftPhoto } from '../../hooks/useProductCreation'
import type { ProductImage } from '../../types/catalog'
import { secondary } from './catalogForm'

export function DraftImagesEditor({ photos, saved, busy, error, onFiles, onPrimary, onRemove }: {
  photos: DraftPhoto[]; saved: Map<string, ProductImage>; busy: boolean; error: string
  onFiles: (files: File[]) => void; onPrimary: (key: string) => void; onRemove: (key: string) => void
}) {
  return <section id="images" className="scroll-mt-40 space-y-4 rounded-lg border border-line bg-white p-5 sm:p-6">
    <h2 className="text-xl font-bold">Hình ảnh</h2><p className="text-sm text-muted">Chọn ảnh để xem trước và gán cho màu. Ảnh được tải lên khi lưu sản phẩm, tối đa 8 MB mỗi ảnh.</p>
    <label className="inline-flex cursor-pointer items-center gap-3 text-sm font-semibold"><span className={secondary}>Chọn ảnh sản phẩm</span>
      <input aria-label="Chọn ảnh sản phẩm" type="file" accept="image/*" multiple className="sr-only" disabled={busy} onChange={event => { onFiles(Array.from(event.target.files ?? [])); event.target.value = '' }} /></label>
    {!photos.length && <p className="text-sm text-muted">Chưa chọn ảnh.</p>}
    <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">{photos.map(photo => <div key={photo.key} className="overflow-hidden rounded-md border border-line">
      <div className="relative"><img src={photo.previewUrl} alt={photo.file.name} className="aspect-[3/4] w-full object-cover" />{photo.primary && <span className="absolute left-2 top-2 rounded-sm bg-primary px-2 py-1 text-xs text-white">Ảnh chính</span>}</div>
      <div className="space-y-2 p-3 text-xs"><p className="break-all">{photo.file.name}</p>
        <p className="text-muted">{saved.has(photo.key) ? 'Đã tải lên' : 'Sẽ tải khi lưu'}</p>
        {!photo.primary && <button type="button" disabled={busy} className="block text-primary underline" onClick={() => onPrimary(photo.key)}>Đặt làm ảnh chính</button>}
        {!saved.has(photo.key) && <button type="button" disabled={busy} className="block text-accent underline" onClick={() => onRemove(photo.key)}>Bỏ ảnh</button>}
      </div>
    </div>)}</div>
    {error && <p role="alert" className="text-sm text-accent">{error}</p>}
  </section>
}
