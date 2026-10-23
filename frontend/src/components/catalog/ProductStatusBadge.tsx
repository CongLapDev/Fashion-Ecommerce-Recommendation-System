import type { Product } from '../../types/catalog'

const labels = { DRAFT: 'Nháp', ACTIVE: 'Đang bán', INACTIVE: 'Tạm ngừng', DISCONTINUED: 'Ngừng hẳn' }
export function ProductStatusBadge({ status }: { status: Product['status'] }) {
  return <span className={`inline-block whitespace-nowrap rounded-sm px-2 py-1 text-xs font-semibold ${status === 'ACTIVE' ? 'bg-primary-soft text-primary' : 'bg-panel text-muted'}`}>{labels[status]}</span>
}
