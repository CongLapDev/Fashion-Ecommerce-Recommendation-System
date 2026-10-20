import type { UserStatus } from '../types/adminUser'

import { userStatusLabels } from '../utils/userLabels'
export function UserStatusBadge({ status }: { status: UserStatus }) {
  return <span className={`inline-flex rounded-full px-3 py-1 text-xs font-semibold ${status === 'ACTIVE' ? 'bg-primary-soft text-primary' : status === 'BANNED' ? 'bg-accent/10 text-accent' : 'bg-panel text-muted'}`}>{userStatusLabels[status]}</span>
}
