import { useEffect, useState, type FormEvent } from 'react'
import { api } from '../api/client'
import { AccountShell } from '../components/AccountShell'
import { Field, Notice } from '../components/Fields'
import { getErrorMessage } from '../utils/errors.js'
import { useAuth } from '../auth/auth-context'

type Profile = {
  email: string
  username: string
  fullName: string
  phone?: string | null
  avatarUrl?: string | null
  emailVerified: boolean
}

export function ProfilePage() {
  const { roles } = useAuth()
  const isAdmin = roles.includes('ROLE_ADMIN')
  const [profile, setProfile] = useState<Profile | null>(null)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [avatarFailed, setAvatarFailed] = useState(false)

  useEffect(() => {
    api<Profile>('/v1/users/me').then(setProfile).catch((reason) => setError(getErrorMessage(reason)))
  }, [])

  useEffect(() => {
    setAvatarFailed(false)
  }, [profile?.avatarUrl])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setMessage('')
    setError('')
    const data = new FormData(event.currentTarget)

    try {
      setProfile(
        await api('/v1/users/me', {
          method: 'PUT',
          body: JSON.stringify(Object.fromEntries(data)),
        }),
      )
      setMessage('Đã lưu hồ sơ.')
    } catch (reason) {
      setError(getErrorMessage(reason))
    }
  }

  return (
    <AccountShell title="Hồ sơ cá nhân">
      {profile && (
        <form className="account-card" onSubmit={submit}>
          <div className="identity">
            <div className="avatar">
              {profile.avatarUrl && !avatarFailed ? (
                <img
                  src={profile.avatarUrl}
                  alt={`Ảnh đại diện của ${profile.fullName}`}
                  referrerPolicy="no-referrer"
                  onError={() => setAvatarFailed(true)}
                />
              ) : (
                profile.fullName.slice(0, 1).toUpperCase()
              )}
            </div>
            <div>
              <strong>
                {profile.fullName}
                {isAdmin && <span className="badge">Quản trị viên</span>}
              </strong>
              <span>
                {profile.email} · {profile.emailVerified ? 'Đã xác minh' : 'Chưa xác minh'}
              </span>
            </div>
          </div>
          <Field label="Họ và tên" name="fullName" defaultValue={profile.fullName} required />
          <Field label="Số điện thoại" name="phone" defaultValue={profile.phone ?? ''} />
          <Field
            label="URL ảnh đại diện"
            name="avatarUrl"
            type="url"
            defaultValue={profile.avatarUrl ?? ''}
          />
          {message && <Notice>{message}</Notice>}
          {error && <Notice error>{error}</Notice>}
          <button className="primary">Lưu thay đổi</button>
        </form>
      )}
      {!profile && error && <Notice error>{error}</Notice>}
    </AccountShell>
  )
}
