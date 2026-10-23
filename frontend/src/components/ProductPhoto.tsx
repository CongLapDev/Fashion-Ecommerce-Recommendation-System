import { useState } from 'react'
import { productImageSource } from '../utils/productImageSource'

export function ProductPhoto({ source, alt, zoomed = false, eager = false, gallery = false, onUnavailable }: {
  source: string; alt: string; zoomed?: boolean; eager?: boolean; gallery?: boolean; onUnavailable?: () => void
}) {
  const preferred = productImageSource(source)
  const [failed, setFailed] = useState(false), [unavailable, setUnavailable] = useState(false)
  const [dimensions, setDimensions] = useState<{ width: number; height: number }>()
  const lowQuality = !!dimensions && dimensions.width < 600
  if (unavailable) return <span className="p-4 text-sm text-muted">Không tải được ảnh này.</span>
  return <>
    <img src={failed ? source : preferred} alt={alt} loading={eager ? 'eager' : 'lazy'}
      className={gallery ? 'block aspect-[2/3] w-full object-cover transition-transform duration-500 group-hover:scale-105' : zoomed && !lowQuality ? 'mx-auto block h-auto max-w-none shrink-0' : 'block h-full w-full object-contain'}
      style={gallery ? undefined : zoomed && !lowQuality ? { width: dimensions?.width, maxWidth: 'none' } : lowQuality ? { maxWidth: dimensions.width, maxHeight: dimensions.height } : undefined}
      onLoad={event => setDimensions({ width: event.currentTarget.naturalWidth, height: event.currentTarget.naturalHeight })}
      onError={() => {
        if (!failed && preferred !== source) { setFailed(true); setDimensions(undefined) }
        else { setUnavailable(true); onUnavailable?.() }
      }} />
    {lowQuality && <span className="pointer-events-none absolute bottom-3 left-3 right-3 rounded bg-white/95 px-3 py-2 text-center text-xs text-muted">Ảnh màu này có độ phân giải thấp; phóng to có thể không rõ chi tiết.</span>}
  </>
}
