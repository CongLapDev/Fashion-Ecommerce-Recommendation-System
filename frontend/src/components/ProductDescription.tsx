import { useId, useState } from 'react'

export function ProductDescription({ description }: { description: string }) {
  const [expanded, setExpanded] = useState(false)
  const id = useId()
  const text = description.trim()
  if (!text) return null
  const firstParagraph = text.split(/\r?\n\s*\r?\n/)[0].replace(/\s+/g, ' ').trim()
  const preview = firstParagraph.length > 280
    ? `${firstParagraph.slice(0, 280).replace(/\s+\S*$/, '')}…`
    : firstParagraph
  const hasMore = text.replace(/\s+/g, ' ') !== preview

  return <div>
    <p id={id} className="whitespace-pre-line break-words leading-relaxed text-muted">
      {expanded ? text : preview}
    </p>
    {hasMore && <button type="button" aria-expanded={expanded} aria-controls={id}
      onClick={() => setExpanded(value => !value)}
      className="mt-3 rounded-sm text-sm font-semibold text-primary underline underline-offset-4 hover:text-primary-dark">
      {expanded ? 'Thu gọn' : 'Xem thêm'}
    </button>}
  </div>
}
