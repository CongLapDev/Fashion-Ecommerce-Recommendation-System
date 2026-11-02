import { useEffect, useRef, useState } from 'react'
import { getMyProfile, type MyProfile } from '../api/profile'
import { useAuth } from '../auth/auth-context'

type ProfileState = { identity: string; profile?: MyProfile; error: boolean }

export function useAdminProfile() {
  const { userId, ready, authenticated, roles } = useAuth()
  const enabled = ready && authenticated && roles.includes('ROLE_ADMIN') && !!userId
  const [state, setState] = useState<ProfileState>()
  const [attempt, setAttempt] = useState(0)
  const request = useRef<{ identity: string; attempt: number; promise: Promise<MyProfile> }>()

  useEffect(() => {
    if (!enabled || !userId) return
    let disposed = false
    if (request.current?.identity !== userId || request.current.attempt !== attempt) {
      request.current = { identity: userId, attempt, promise: getMyProfile() }
    }
    request.current.promise.then(
      profile => { if (!disposed) setState({ identity: userId, profile, error: false }) },
      () => { if (!disposed) setState({ identity: userId, error: true }) },
    )
    return () => { disposed = true }
  }, [enabled, userId, attempt])

  const current = enabled && state?.identity === userId ? state : undefined
  return { profile: current?.profile, error: current?.error ?? false, retry: () => setAttempt(value => value + 1) }
}
