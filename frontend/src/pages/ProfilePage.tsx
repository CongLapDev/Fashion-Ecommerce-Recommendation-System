import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from 'react'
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

const MAX_AVATAR_SIZE = 5 * 1024 * 1024 // 5 MB
const ALLOWED_MIME_TYPES = ['image/jpeg', 'image/png', 'image/webp']

export function ProfilePage() {
  const { roles } = useAuth()
  const isAdmin = roles.includes('ROLE_ADMIN')
  const [profile, setProfile] = useState<Profile | null>(null)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [avatarFailed, setAvatarFailed] = useState(false)

  // Avatar file upload states
  const fileInputRef = useRef<HTMLInputElement>(null)
  const [selectedFile, setSelectedFile] = useState<File | null>(null)
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)
  const [isUploadingAvatar, setIsUploadingAvatar] = useState(false)
  const [isDeletingAvatar, setIsDeletingAvatar] = useState(false)
  const [avatarError, setAvatarError] = useState('')
  const [avatarSuccess, setAvatarSuccess] = useState('')

  useEffect(() => {
    api<Profile>('/v1/users/me')
      .then(setProfile)
      .catch((reason) => setError(getErrorMessage(reason)))
  }, [])

  useEffect(() => {
    setAvatarFailed(false)
  }, [profile?.avatarUrl])

  // Clean up object URL when component unmounts or selected file changes
  useEffect(() => {
    return () => {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl)
      }
    }
  }, [previewUrl])

  function handleFileSelect(event: ChangeEvent<HTMLInputElement>) {
    setAvatarError('')
    setAvatarSuccess('')
    const file = event.target.files?.[0]
    if (!file) return

    if (!ALLOWED_MIME_TYPES.includes(file.type)) {
      setAvatarError('Chỉ chấp nhận file ảnh định dạng JPEG, PNG hoặc WebP.')
      event.target.value = ''
      return
    }

    if (file.size > MAX_AVATAR_SIZE) {
      setAvatarError('Dung lượng ảnh không được vượt quá 5 MB.')
      event.target.value = ''
      return
    }

    if (previewUrl) {
      URL.revokeObjectURL(previewUrl)
    }

    setSelectedFile(file)
    setPreviewUrl(URL.createObjectURL(file))
  }

  function cancelAvatarChange() {
    setSelectedFile(null)
    if (previewUrl) {
      URL.revokeObjectURL(previewUrl)
      setPreviewUrl(null)
    }
    setAvatarError('')
    if (fileInputRef.current) {
      fileInputRef.current.value = ''
    }
  }

  async function uploadAvatar() {
    if (!selectedFile) return
    setIsUploadingAvatar(true)
    setAvatarError('')
    setAvatarSuccess('')

    try {
      const formData = new FormData()
      formData.append('file', selectedFile)

      const updated = await api<Profile>('/v1/users/me/avatar', {
        method: 'POST',
        body: formData,
      })

      setProfile(updated)
      setSelectedFile(null)
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl)
        setPreviewUrl(null)
      }
      if (fileInputRef.current) {
        fileInputRef.current.value = ''
      }
      setAvatarSuccess('Cập nhật ảnh đại diện thành công.')
    } catch (reason) {
      setAvatarError(getErrorMessage(reason))
    } finally {
      setIsUploadingAvatar(false)
    }
  }

  async function deleteAvatar() {
    setIsDeletingAvatar(true)
    setAvatarError('')
    setAvatarSuccess('')

    try {
      const updated = await api<Profile>('/v1/users/me/avatar', {
        method: 'DELETE',
      })
      setProfile(updated)
      cancelAvatarChange()
      setAvatarSuccess('Đã xóa ảnh đại diện.')
    } catch (reason) {
      setAvatarError(getErrorMessage(reason))
    } finally {
      setIsDeletingAvatar(false)
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setMessage('')
    setError('')
    const data = new FormData(event.currentTarget)

    try {
      setProfile(
        await api<Profile>('/v1/users/me', {
          method: 'PUT',
          body: JSON.stringify(Object.fromEntries(data)),
        }),
      )
      setMessage('Đã lưu thông tin hồ sơ.')
    } catch (reason) {
      setError(getErrorMessage(reason))
    }
  }

  const currentDisplayAvatar = previewUrl || (profile?.avatarUrl && !avatarFailed ? profile.avatarUrl : null)

  return (
    <AccountShell title="Hồ sơ cá nhân">
      {profile && (
        <div className="account-card space-y-6">
          {/* Identity & Avatar Management */}
          <div className="flex flex-col gap-6 sm:flex-row sm:items-start border-b border-line pb-6">
            <div className="relative shrink-0">
              <div className="avatar h-24 w-24 rounded-full overflow-hidden border-2 border-line bg-panel flex items-center justify-center text-2xl font-bold text-ink shadow-sm">
                {currentDisplayAvatar ? (
                  <img
                    src={currentDisplayAvatar}
                    alt={`Ảnh đại diện của ${profile.fullName}`}
                    className="h-full w-full object-cover"
                    referrerPolicy="no-referrer"
                    onError={() => setAvatarFailed(true)}
                  />
                ) : (
                  (profile.fullName || 'U').slice(0, 1).toUpperCase()
                )}
              </div>
            </div>

            <div className="flex-1 space-y-3">
              <div>
                <strong className="text-lg font-bold text-ink block">
                  {profile.fullName}
                  {isAdmin && <span className="badge ml-2 text-xs">Quản trị viên</span>}
                </strong>
                <span className="text-sm text-muted">
                  {profile.email} · {profile.emailVerified ? 'Đã xác minh' : 'Chưa xác minh'}
                </span>
              </div>

              {/* Avatar actions */}
              <div className="flex flex-wrap items-center gap-3 pt-1">
                <input
                  ref={fileInputRef}
                  type="file"
                  id="avatar-file-input"
                  accept="image/jpeg,image/png,image/webp"
                  className="hidden"
                  onChange={handleFileSelect}
                  disabled={isUploadingAvatar || isDeletingAvatar}
                />

                {!selectedFile && (
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    disabled={isUploadingAvatar || isDeletingAvatar}
                    className="border border-line bg-white px-3.5 py-1.5 text-xs font-semibold text-ink transition-colors hover:bg-canvas disabled:opacity-50"
                  >
                    Thay đổi ảnh
                  </button>
                )}

                {selectedFile && (
                  <>
                    <button
                      type="button"
                      onClick={uploadAvatar}
                      disabled={isUploadingAvatar}
                      className="bg-primary px-3.5 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-primary-dark disabled:opacity-50"
                    >
                      {isUploadingAvatar ? 'Đang tải lên...' : 'Lưu ảnh đại diện'}
                    </button>
                    <button
                      type="button"
                      onClick={cancelAvatarChange}
                      disabled={isUploadingAvatar}
                      className="border border-line bg-white px-3 py-1.5 text-xs font-semibold text-muted hover:text-ink disabled:opacity-50"
                    >
                      Hủy
                    </button>
                  </>
                )}

                {profile.avatarUrl && !selectedFile && (
                  <button
                    type="button"
                    onClick={deleteAvatar}
                    disabled={isDeletingAvatar || isUploadingAvatar}
                    className="text-xs font-medium text-accent hover:underline disabled:opacity-50"
                  >
                    {isDeletingAvatar ? 'Đang xóa...' : 'Xóa ảnh đại diện'}
                  </button>
                )}
              </div>

              {avatarSuccess && <Notice>{avatarSuccess}</Notice>}
              {avatarError && <Notice error>{avatarError}</Notice>}
            </div>
          </div>

          {/* Profile fields form */}
          <form onSubmit={submit} className="space-y-4">
            <Field label="Họ và tên" name="fullName" defaultValue={profile.fullName} required />
            <Field label="Số điện thoại" name="phone" defaultValue={profile.phone ?? ''} />

            {message && <Notice>{message}</Notice>}
            {error && <Notice error>{error}</Notice>}
            <button className="primary" type="submit">Lưu thay đổi</button>
          </form>
        </div>
      )}
      {!profile && error && <Notice error>{error}</Notice>}
    </AccountShell>
  )
}
