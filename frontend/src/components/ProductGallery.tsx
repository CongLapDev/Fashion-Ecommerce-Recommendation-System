import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import type { ProductImage } from '../types/catalog'
import { ProductPhoto } from './ProductPhoto'

function PhotoViewer({ images, startIndex, productName, onClose }: { images: ProductImage[]; startIndex: number; productName: string; onClose: () => void }) {
  const [current, setCurrent] = useState(startIndex), [zoomed, setZoomed] = useState(false)
  const dialog = useRef<HTMLDivElement>(null), close = useRef<HTMLButtonElement>(null)
  const scroll = useRef<HTMLDivElement>(null)
  function navigate(index: number) { setCurrent(index); setZoomed(false); scroll.current?.scrollTo?.(0, 0) }
  useLayoutEffect(() => {
    const pane = scroll.current
    if (zoomed && pane) pane.scrollTo?.({ left: Math.max(0, (pane.scrollWidth - pane.clientWidth) / 2), top: 0 })
  }, [zoomed])
  useEffect(() => {
    const previousFocus = document.activeElement as HTMLElement | null
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'; close.current?.focus()
    return () => { document.body.style.overflow = overflow; previousFocus?.focus() }
  }, [])
  return createPortal(<div ref={dialog} role="dialog" aria-modal="true" aria-label={`Ảnh sản phẩm ${productName}`} className="fixed inset-0 z-[100] flex flex-col bg-black/95 text-white"
    onKeyDown={event => {
      if (event.key === 'Escape') { event.stopPropagation(); onClose() }
      if (event.key === 'ArrowRight') navigate(Math.min(current + 1, images.length - 1))
      if (event.key === 'ArrowLeft') navigate(Math.max(current - 1, 0))
      if (event.key === 'Tab') {
        const controls = dialog.current?.querySelectorAll<HTMLButtonElement>('button:not(:disabled)')
        if (!controls?.length) return
        const first = controls[0], last = controls[controls.length - 1]
        if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus() }
        else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus() }
      }
    }}>
    <header className="flex shrink-0 flex-wrap items-center justify-between gap-3 border-b border-white/20 p-4">
      <p className="min-w-0 text-sm">{productName} · {current + 1}/{images.length}</p>
      <div className="flex gap-3"><button type="button" aria-pressed={zoomed} className="min-h-11 rounded border border-white/40 px-3 text-sm" onClick={() => { setZoomed(value => !value); scroll.current?.scrollTo?.(0, 0) }}>{zoomed ? 'Vừa màn hình' : 'Phóng to 1:1'}</button>
        <button ref={close} type="button" onClick={onClose} aria-label="Đóng ảnh phóng to" className="min-h-11 rounded border border-white/40 px-4">Đóng ✕</button></div>
    </header>
    <div ref={scroll} className={`relative min-h-0 flex-1 overflow-auto p-4 ${zoomed ? '' : 'flex items-center justify-center'}`} onClick={event => { if (event.target === event.currentTarget) onClose() }}>
      <ProductPhoto key={images[current].imageUrl} source={images[current].imageUrl} alt={`${productName} — ảnh phóng to ${current + 1}`} eager zoomed={zoomed} />
    </div>
    <footer className="flex shrink-0 items-center justify-center gap-4 border-t border-white/20 p-3">
      <button type="button" className="min-h-11 rounded border border-white/40 px-4 disabled:opacity-40" disabled={current === 0} onClick={() => navigate(current - 1)} aria-label="Ảnh trước">← Trước</button>
      <span className="text-xs text-white/75">Vuốt để xem chi tiết khi phóng to</span>
      <button type="button" className="min-h-11 rounded border border-white/40 px-4 disabled:opacity-40" disabled={current === images.length - 1} onClick={() => navigate(current + 1)} aria-label="Ảnh tiếp theo">Sau →</button>
    </footer>
  </div>, document.body)
}

export function ProductGallery({ images: sourceImages, productName, selectedImageUrl, selectedColor }: { images: ProductImage[]; productName: string; selectedImageUrl?: string; selectedColor?: string }) {
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null)
  const [failedImage, setFailedImage] = useState<string>()
  const selected = selectedImageUrl && selectedImageUrl !== failedImage ? selectedImageUrl : undefined
  const images = selected ? [{ id: 'selected-color', imageUrl: selected, sortOrder: -1, primary: false }, ...sourceImages.filter(image => image.imageUrl !== selected)] : sourceImages
  if (!images.length) return <div className="flex aspect-[2/3] items-center justify-center bg-panel text-sm text-muted">Chưa có ảnh sản phẩm</div>
  return <section aria-label={selectedColor ? `Hình ảnh sản phẩm màu ${selectedColor}` : 'Hình ảnh sản phẩm'}>
    <div className="grid grid-cols-2 gap-[3px]">{images.map((image, index) => <button type="button" key={image.imageUrl} className={`group relative overflow-hidden bg-panel ${index % 3 === 0 ? 'col-span-2' : 'col-span-1'}`} aria-label={`Xem ảnh ${index + 1}`} onClick={() => setLightboxIndex(index)}>
      <ProductPhoto key={image.imageUrl} source={image.imageUrl} alt={`${productName} — ảnh ${index + 1}`} eager={index === 0} gallery onUnavailable={() => { if (image.imageUrl === selected) setFailedImage(selected) }} />
      <span className="pointer-events-none absolute inset-0 flex items-center justify-center bg-black/0 transition-colors duration-300 group-hover:bg-black/10"><span className="rounded bg-black/50 px-3 py-1.5 text-xs font-semibold uppercase tracking-widest text-white opacity-0 transition-opacity group-hover:opacity-100">Phóng to</span></span>
    </button>)}</div>
    {lightboxIndex !== null && images[lightboxIndex] && <PhotoViewer key={images.map(image => image.imageUrl).join('|')} images={images} startIndex={lightboxIndex} productName={productName} onClose={() => setLightboxIndex(null)} />}
  </section>
}
