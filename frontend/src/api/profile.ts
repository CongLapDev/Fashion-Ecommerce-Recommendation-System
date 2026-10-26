import { api } from './client'

export type MyProfile = {
  email: string
  username?: string | null
  fullName?: string | null
  avatarUrl?: string | null
}

export const getMyProfile = () => api<MyProfile>('/v1/users/me')
