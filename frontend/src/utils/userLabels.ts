import type { UserStatus } from '../types/adminUser'

export const userStatusLabels: Record<UserStatus, string> = { ACTIVE: 'Hoạt động', INACTIVE: 'Chưa kích hoạt', BANNED: 'Đã khóa' }
