import type { ReturnStatus } from '../types/return'
import { returnLabels } from '../utils/returnLabels'

export function ReturnStatusBadge({ status }: { status: ReturnStatus }) {
  const color = status === 'APPROVED' ? 'border-primary/30 bg-primary-soft text-primary'
    : status === 'REJECTED' ? 'border-accent/30 bg-accent/5 text-accent' : 'border-line bg-panel text-ink'
  return <span className={`inline-flex rounded-full border px-3 py-1 text-xs font-semibold ${color}`}>{returnLabels[status]}</span>
}
